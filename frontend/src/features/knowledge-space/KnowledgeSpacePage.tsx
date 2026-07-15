import { useState, useRef } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { formatDistanceToNow } from 'date-fns';
import { FolderKanban, FileText, Upload, MessageSquare, Trash2, ArrowLeft } from 'lucide-react';

import { api } from '../../lib/api';
import { Button } from '../../components/ui/Button';

// Import types
import type { KnowledgeSpace, Document } from '../../types';

function DocStatusBadge({ status }: { status: string }) {
  const styles: Record<string, string> = {
    ready: 'bg-green-500/10 text-green-400 border-green-500/20',
    processing: 'bg-yellow-500/10 text-yellow-400 border-yellow-500/20',
    error: 'bg-red-500/10 text-red-400 border-red-500/20',
  };
  return (
    <span className={`px-2 py-0.5 rounded-full text-xs font-medium border ${styles[status] || styles.error}`}>
      {status}
    </span>
  );
}

export function KnowledgeSpacePage() {
  const { spaceId } = useParams<{ spaceId: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [uploading, setUploading] = useState(false);

  // Fetch space details
  const { data: space, isLoading: isSpaceLoading, error: spaceError } = useQuery<KnowledgeSpace>({
    queryKey: ['space', spaceId],
    queryFn: () => api.get(`/spaces/${spaceId}`),
    enabled: !!spaceId,
  });

  // Fetch documents
  const { data: documents, isLoading: isDocumentsLoading, error: documentsError } = useQuery<Document[]>({
    queryKey: ['space', spaceId, 'documents'],
    queryFn: () => api.get(`/spaces/${spaceId}/documents`),
    enabled: !!spaceId,
    // ponytail: ingestion is async; poll only while a doc is still processing
    refetchInterval: (q) => {
      const docs = q.state.data;
      if (!docs) return false;
      const inProgress = docs.some(d => d.status !== 'READY' && d.status !== 'FAILED');
      return inProgress ? 2000 : false;
    },
  });

  // Mutation for uploading documents
  const uploadMutation = useMutation({
    mutationFn: (formData: FormData) => api.post(`/spaces/${spaceId}/documents`, formData),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['space', spaceId, 'documents'] });
      setUploading(false);
    },
    onError: (error) => {
      console.error('Upload failed:', error);
      setUploading(false);
    }
  });

  // Mutation for deleting documents
  const deleteMutation = useMutation<void, Error, string>({ 
    mutationFn: (docId) => api.delete(`/documents/${docId}`), 
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['space', spaceId, 'documents'] });
    },
    onError: (error) => {
      console.error('Delete failed:', error);
    }
  });

  const handleFileUpload = (event: React.ChangeEvent<HTMLInputElement>) => {
    if (event.target.files && event.target.files.length > 0) {
      setUploading(true);
      const file = event.target.files[0];
      const formData = new FormData();
      formData.append('file', file);
      uploadMutation.mutate(formData);
    }
  };

  const handleDeleteDocument = (docId: string) => {
    if (window.confirm('Are you sure you want to delete this document?')) {
      deleteMutation.mutate(docId);
    }
  };

  const handleUploadClick = () => {
    fileInputRef.current?.click();
  };

  if (isSpaceLoading || isDocumentsLoading) {
    return (
      <div className="flex justify-center items-center h-screen">
        <div className="flex flex-col items-center gap-3">
          <div className="w-10 h-10 border-2 border-primary/30 border-t-primary rounded-full animate-spin" />
          <p className="text-sm text-muted-foreground">Loading space...</p>
        </div>
      </div>
    );
  }

  if (spaceError || documentsError) {
    return (
      <div className="flex justify-center items-center h-screen">
        <div className="glass rounded-xl p-8 text-center">
          <p className="text-destructive">Error loading data.</p>
        </div>
      </div>
    );
  }

  if (!spaceId) {
    return (
      <div className="flex justify-center items-center h-screen">
        <div className="glass rounded-xl p-8 text-center">
          <p className="text-muted-foreground">Invalid space ID.</p>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto p-6">
      {/* 1. Space Header */}
      <div className="glass rounded-xl p-6 mb-8">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-4">
            <Button variant="ghost" size="icon" onClick={() => navigate('/spaces')} className="text-muted-foreground">
              <ArrowLeft className="h-5 w-5" />
            </Button>
            <div>
              <h2 className="text-2xl font-bold">{space?.name || 'Space'}</h2>
              <p className="text-sm text-muted-foreground">{space?.description || 'Details about your knowledge space'}</p>
            </div>
          </div>
          <div className="flex items-center gap-2 text-sm text-muted-foreground bg-black/20 px-3 py-1.5 rounded-full">
            <FolderKanban className="h-4 w-4 text-primary" />
            <span>{space?.document_count ?? 0} Documents</span>
          </div>
        </div>
      </div>

      <main className="grid grid-cols-1 lg:grid-cols-[1fr_250px] gap-8">
        {/* 2. Documents Section */}
        <section>
          <div className="glass rounded-xl min-h-[300px]">
            <div className="px-6 py-4 border-b border-border/30">
              <h3 className="text-lg font-semibold">Documents</h3>
              <p className="text-sm text-muted-foreground">Manage your uploaded documents</p>
            </div>
            <div className="p-6">
              {documentsError && <p className="text-red-400">Error loading documents.</p>}
              {(documentsError || (documents && documents.length === 0)) ? (
                <div className="flex flex-col items-center justify-center py-10">
                   <FileText className="h-12 w-12 text-muted-foreground mb-4" />
                   <p className="text-lg text-muted-foreground mb-2">No documents yet</p>
                   <p className="text-sm text-muted-foreground mb-4">Upload your first document to get started</p>
                   <Button onClick={handleUploadClick} loading={uploading}>
                     {uploading ? 'Uploading...' : 'Upload Document'}
                   </Button>
                   <input 
                     type="file"
                     ref={fileInputRef}
                     accept=".pdf,.txt,.md,.doc,.docx"
                     onChange={handleFileUpload}
                     className="hidden"
                   />
                </div>
              ) : (
                <div className="overflow-x-auto">
                  <table className="min-w-full">
                    <thead>
                      <tr className="border-b border-border/30">
                        <th scope="col" className="px-4 py-3 text-left text-xs font-medium text-muted-foreground uppercase tracking-wider">
                          Filename
                        </th>
                        <th scope="col" className="px-4 py-3 text-left text-xs font-medium text-muted-foreground uppercase tracking-wider">
                          Status
                        </th>
                        <th scope="col" className="px-4 py-3 text-left text-xs font-medium text-muted-foreground uppercase tracking-wider">
                          Chunks
                        </th>
                        <th scope="col" className="px-4 py-3 text-left text-xs font-medium text-muted-foreground uppercase tracking-wider">
                          Uploaded
                        </th>
                        <th scope="col" className="relative px-4 py-3">
                          <span className="sr-only">Actions</span>
                        </th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-border/20">
                      {documents?.map((doc) => (
                        <tr key={doc.id} className="hover:bg-white/[0.02] transition-colors">
                          <td className="px-4 py-3 whitespace-nowrap text-sm font-medium">
                            <div className="flex items-center gap-2">
                               <FileText className="h-4 w-4 text-muted-foreground" />
                               {doc.original_filename}
                             </div>
                          </td>
                          <td className="px-4 py-3 whitespace-nowrap text-sm">
                            <DocStatusBadge status={doc.status} />
                          </td>
                          <td className="px-4 py-3 whitespace-nowrap text-sm text-muted-foreground font-mono">
                            {doc.chunk_count}
                          </td>
                          <td className="px-4 py-3 whitespace-nowrap text-sm text-muted-foreground">
                            {formatDistanceToNow(new Date(doc.uploaded_at), { addSuffix: true })}
                          </td>
                          <td className="px-4 py-3 whitespace-nowrap text-right text-sm font-medium">
                            <button onClick={() => handleDeleteDocument(doc.id)} className="p-1.5 rounded-lg text-muted-foreground hover:text-destructive hover:bg-destructive/10 transition-colors">
                              <Trash2 className="h-4 w-4" />
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
             {!documentsError && documents && documents.length > 0 && (
               <div className="px-6 py-4 border-t border-border/30 flex justify-between items-center">
                  <Button onClick={handleUploadClick} loading={uploading} disabled={uploading}>
                    {uploading ? 'Uploading...' : 'Upload More Documents'}
                  </Button>
                  <input 
                    type="file"
                    ref={fileInputRef}
                    accept=".pdf,.txt,.md,.doc,.docx"
                    onChange={handleFileUpload}
                    className="hidden"
                  />
                  <p className="text-sm text-muted-foreground">Max file size: 10MB</p>
               </div>
             )}
          </div>
        </section>

        {/* 3. Quick Actions */}
        <aside>
          <div className="glass rounded-xl p-6">
            <h3 className="text-base font-semibold mb-4">Quick Actions</h3>
            <div className="flex flex-col gap-3">
              <Button
                onClick={() => navigate(`/spaces/${spaceId}/chat`)}
                className="w-full justify-start"
                variant="outline"
              >
                <MessageSquare className="h-5 w-5 mr-2" />
                Start Chat
              </Button>
              <Button
                onClick={handleUploadClick}
                className="w-full justify-start"
                variant="outline"
                loading={uploading}
                disabled={uploading}
              >
                <Upload className="h-5 w-5 mr-2" />
                Upload Document
              </Button>
            </div>
          </div>
        </aside>
      </main>
    </div>
  );
}
