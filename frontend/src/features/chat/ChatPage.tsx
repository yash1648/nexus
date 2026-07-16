import { useState, useEffect, useRef, useCallback } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { api } from '../../lib/api';
import { Button } from '../../components/ui/Button';
import { toast } from '../../components/ui/Toaster';
import type { Conversation, Message, Citation } from '../../types';
import {
  Send, Plus, MessageSquare, Trash2, Loader2, Bot,
  PanelLeftClose, PanelLeft, ExternalLink, User
} from 'lucide-react';

const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api/v1';

function CitationCard({ citation }: { citation: Citation }) {
  const [open, setOpen] = useState(false);
  return (
    <div className="border border-border/40 rounded-lg text-sm bg-black/20">
      <button
        onClick={() => setOpen(!open)}
        aria-expanded={open}
        className="flex items-center gap-2 w-full px-3 py-2 text-left hover:bg-white/[0.04] transition-colors"
      >
              <ExternalLink className="w-3.5 h-3.5 text-accent flex-shrink-0" />
              <span className="font-medium truncate text-accent">{citation.document_name || 'Source'}</span>
              <span className="text-accent ml-auto text-xs">Source {citation.number}</span>
      </button>
      {open && (
          <div className="px-3 py-2 border-t border-border/30 text-accent text-xs leading-relaxed">
          {citation.quote}
        </div>
      )}
    </div>
  );
}

function MessageBubble({ message }: { message: Message }) {
  const isUser = message.role === 'user';
  return (
    <div className={`flex gap-3 ${isUser ? 'flex-row-reverse' : ''}`}>
      <div className={`flex-shrink-0 w-8 h-8 rounded-full flex items-center justify-center text-sm ${
        isUser ? 'bg-primary/20 text-primary' : 'bg-accent/20 text-accent'
      }`}>
        {isUser ? <User className="w-4 h-4" /> : <Bot className="w-4 h-4" />}
      </div>
      <div className={`max-w-[75%] space-y-2 ${isUser ? 'items-end' : 'items-start'}`}>
      <div className={`rounded-xl px-4 py-3 ${
        isUser
          ? 'bg-primary/15 text-foreground border border-primary/25'
          : 'glass'
      }`}>
          <div className="markdown-body max-w-none">
            <ReactMarkdown remarkPlugins={[remarkGfm]}>{message.content}</ReactMarkdown>
          </div>
        </div>
        {message.citations && message.citations.length > 0 && (
          <div className="space-y-1 pl-1">
            <p className="text-xs text-muted-foreground font-medium">Sources:</p>
            {message.citations.map((c, i) => (
              <CitationCard key={i} citation={c} />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function parseSse(raw: string): { event: string; data: string } | null {
  let event = 'message';
  const lines = raw.split('\n');
  let dataStart = -1;
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    if (line.startsWith('event:')) event = line.slice(6).trim();
    else if (line.startsWith('data:') && dataStart === -1) dataStart = i;
  }
  if (dataStart === -1) return null;
  const data = lines.slice(dataStart).map((l, i) => (i === 0 ? l.slice(5).replace(/^ /, '') : l)).join('\n');
  return { event, data };
}

export function ChatPage() {
  const { spaceId, conversationId } = useParams<{ spaceId: string; conversationId?: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const abortRef = useRef<AbortController | null>(null);
  const [input, setInput] = useState('');
  const [streamingContent, setStreamingContent] = useState('');
  const [streamingCitations, setStreamingCitations] = useState<Citation[]>([]);
  const [isStreaming, setIsStreaming] = useState(false);
  const [sidebarOpen, setSidebarOpen] = useState(true);

  const { data: space } = useQuery({
    queryKey: ['space', spaceId],
    queryFn: () => api.get<{ id: string; name: string }>(`/spaces/${spaceId}`),
    enabled: !!spaceId,
  });

  const { data: conversations } = useQuery({
    queryKey: ['conversations', spaceId],
    queryFn: () => api.get<Conversation[]>(`/spaces/${spaceId}/conversations`),
    enabled: !!spaceId,
  });

  const { data: messages } = useQuery({
    queryKey: ['messages', conversationId],
    queryFn: () => api.get<Message[]>(`/conversations/${conversationId}/messages`),
    enabled: !!conversationId,
  });

  const createConversation = useMutation({
    mutationFn: () => api.post<Conversation>(`/spaces/${spaceId}/conversations`, { title: 'New Chat' }),
    onSuccess: (conv) => {
      navigate(`/spaces/${spaceId}/chat/${conv.id}`);
      queryClient.invalidateQueries({ queryKey: ['conversations', spaceId] });
    },
  });

  const deleteConversation = useMutation({
    mutationFn: (id: string) => api.delete(`/conversations/${id}`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['conversations', spaceId] });
      if (conversationId) navigate(`/spaces/${spaceId}/chat`);
    },
  });

  const scrollToBottom = useCallback(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, []);

  useEffect(() => { scrollToBottom(); }, [messages, streamingContent, scrollToBottom]);

  useEffect(() => () => { abortRef.current?.abort(); }, []);

  const handleSend = useCallback(async () => {
    const text = input.trim();
    if (!text || isStreaming || !spaceId) return;

    let convId = conversationId;
    if (!convId) {
      try {
        const conv = await api.post<Conversation>(`/spaces/${spaceId}/conversations`, { title: text.slice(0, 80) });
        convId = conv.id;
        navigate(`/spaces/${spaceId}/chat/${convId}`, { replace: true });
        queryClient.invalidateQueries({ queryKey: ['conversations', spaceId] });
      } catch { return; }
    }

    setInput('');
    setStreamingContent('');
    setStreamingCitations([]);
    setIsStreaming(true);

    // ponytail: stream over fetch (Authorization header, token stays out of the URL) so the stream can be aborted
    const token = localStorage.getItem('access_token');
    const url = `${API_BASE}/conversations/${convId}/stream?question=${encodeURIComponent(text)}`;

    const finishStream = () => {
      abortRef.current = null;
      setIsStreaming(false);
      setStreamingContent('');
      if (convId) queryClient.invalidateQueries({ queryKey: ['messages', convId] });
    };

    const controller = new AbortController();
    abortRef.current = controller;

    try {
      const resp = await fetch(url, {
        headers: { Authorization: `Bearer ${token || ''}` },
        signal: controller.signal,
      });
      if (!resp.ok || !resp.body) throw new Error(`Stream failed (${resp.status})`);

      const reader = resp.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';

      let result = await reader.read();
      while (!result.done) {
        buffer += decoder.decode(result.value, { stream: true });
        let sep: number;
        while ((sep = buffer.indexOf('\n\n')) !== -1) {
          const raw = buffer.slice(0, sep);
          buffer = buffer.slice(sep + 2);
          const parsed = parseSse(raw);
          if (!parsed) continue;
          if (parsed.event === 'message.delta') {
            setStreamingContent(parsed.data);
          } else if (parsed.event === 'citation') {
            try { setStreamingCitations(JSON.parse(parsed.data) as Citation[]); }
            catch (err) { console.error('Failed to parse citation event', err); }
          } else if (parsed.event === 'message.completed') {
            finishStream();
          } else if (parsed.event === 'message.error') {
            console.error('Stream error:', parsed.data);
            toast({ title: 'Something went wrong', description: parsed.data || 'Failed to generate a response.', variant: 'destructive' });
            finishStream();
          }
        }
        result = await reader.read();
      }
      finishStream();
    } catch (err) {
      if ((err as Error).name !== 'AbortError') console.error('Stream error:', err);
      finishStream();
    }
  }, [input, isStreaming, spaceId, conversationId, navigate, queryClient]);

  // Build message list including the currently streaming message
  const allMessages = conversationId && messages ? [...messages] : [];
  if (isStreaming && streamingContent) {
    allMessages.push({
      id: 'streaming',
      conversation_id: conversationId || '',
      role: 'assistant',
      content: streamingContent,
      model: null,
      created_at: new Date().toISOString(),
      citations: streamingCitations,
    });
  }

  return (
    <div className="flex h-[calc(100dvh-4rem)] -m-6">
      <h1 className="sr-only">{space?.name || 'Chat'}</h1>
      {/* Conversation sidebar */}
      {sidebarOpen && (
        <div className="w-72 border-r border-border/40 flex flex-col glass">
          <div className="p-3 border-b border-border/40">
            <Button
              variant="default"
              className="w-full gap-2"
              onClick={() => createConversation.mutate()}
              disabled={createConversation.isPending}
            >
              <Plus className="w-4 h-4" />
              New Chat
            </Button>
          </div>
          <div className="flex-1 overflow-y-auto p-2 space-y-1">
            {conversations?.length === 0 && (
              <p className="text-sm text-muted-foreground text-center py-8">No conversations yet</p>
            )}
            {conversations?.map((conv) => (
              <div key={conv.id} className="group flex items-center gap-1">
                <Link
                  to={`/spaces/${spaceId}/chat/${conv.id}`}
                  className={`flex-1 flex items-center gap-2 px-3 py-2 rounded-lg text-sm transition-all ${
                    conv.id === conversationId
                      ? 'bg-primary/15 text-primary'
                      : 'text-muted-foreground hover:text-foreground hover:bg-white/[0.04]'
                  }`}
                >
                  <MessageSquare className="w-4 h-4 flex-shrink-0" />
                  <span className="truncate">{conv.title}</span>
                </Link>
                <button
                  onClick={() => deleteConversation.mutate(conv.id)}
                  aria-label="Delete conversation"
                  className="opacity-100 sm:opacity-0 sm:group-hover:opacity-100 focus:opacity-100 p-1.5 rounded text-muted-foreground hover:text-destructive hover:bg-destructive/10 transition-all"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Main chat area */}
      <div className="flex-1 flex flex-col">
        {/* Chat header */}
        <div className="flex items-center gap-2 px-4 py-3 border-b border-border/40 glass-strong glow-primary-sm">
          <button
            onClick={() => setSidebarOpen(!sidebarOpen)}
            className="p-1.5 rounded-lg hover:bg-white/[0.06] text-muted-foreground transition-colors"
          >
            {sidebarOpen ? <PanelLeftClose className="w-4 h-4" /> : <PanelLeft className="w-4 h-4" />}
          </button>
          <Link to={`/spaces/${spaceId}`} className="text-sm font-medium hover:text-primary transition-colors">
            {space?.name || 'Loading...'}
          </Link>
          {conversationId && conversations && (
            <>
              <span className="text-muted-foreground/50">/</span>
              <span className="text-sm text-muted-foreground truncate">
                {conversations.find((c) => c.id === conversationId)?.title || 'Chat'}
              </span>
            </>
          )}
        </div>

        {/* Messages */}
        <div className="flex-1 overflow-y-auto px-4 py-6 space-y-6">
          {!conversationId && (
            <div className="flex flex-col items-center justify-center h-full text-center space-y-4">
              <div className="p-4 rounded-2xl bg-primary/10 glow-primary">
                <Bot className="w-10 h-10 text-accent" />
              </div>
              <div>
                <p className="text-lg font-medium text-foreground">Start a conversation</p>
                <p className="text-sm text-muted-foreground max-w-md mt-1">Ask questions about your knowledge space and get AI-powered answers with citations.</p>
              </div>
            </div>
          )}

          {allMessages.length === 0 && conversationId && (
            <div className="flex items-center justify-center h-full">
              <Loader2 className="w-6 h-6 animate-spin text-primary" />
            </div>
          )}

          {allMessages.map((msg) => (
            <MessageBubble key={msg.id} message={msg} />
          ))}
          <div ref={messagesEndRef} />
        </div>

        {/* Input area */}
        <div className="px-4 py-3 border-t border-border/40 glass-strong">
          <div className="flex gap-2 max-w-4xl mx-auto">
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); handleSend(); } }}
              placeholder="Ask a question about your documents..."
              aria-label="Ask a question about your documents"
              disabled={isStreaming}
              className="flex-1 px-4 py-2.5 bg-black/20 border border-border/50 rounded-lg text-sm placeholder:text-muted-foreground focus:outline-none focus:ring-2 focus:ring-ring/50 transition-all disabled:opacity-50"
            />
            <Button onClick={handleSend} disabled={!input.trim() || isStreaming}>
              {isStreaming ? <Loader2 className="w-4 h-4 animate-spin" /> : <Send className="w-4 h-4" />}
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}
