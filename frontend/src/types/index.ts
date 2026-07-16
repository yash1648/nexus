export interface KnowledgeSpace {
  id: string;
  workspace_id: string;
  name: string;
  description: string;
  system_prompt: string;
  document_count: number;
  created_at: string;
  updated_at: string;
  doc_count?: number;
}

export interface Document {
  id: string;
  knowledge_space_id: string;
  original_filename: string;
  mime_type: string;
  file_size: number;
  status: string;
  page_count: number;
  chunk_count: number;
  failure_reason: string | null;
  uploaded_at: string;
  processed_at: string | null;
}

export interface Conversation {
  id: string;
  knowledge_space_id: string;
  title: string;
  message_count: number;
  created_at: string;
  updated_at: string;
}

export interface Citation {
  number: number;
  document_id: string;
  document_name: string;
  chunk_id: string;
  page_number: number | null;
  quote: string;
  similarity_score?: number | null;
}

export interface Message {
  id: string;
  conversation_id: string;
  role: 'user' | 'assistant';
  content: string;
  model: string | null;
  created_at: string;
  citations: Citation[];
}

export interface DashboardStats {
  total_spaces: number;
  total_documents: number;
  total_conversations: number;
  recent_conversations: Conversation[];
  recent_documents: Document[];
}
