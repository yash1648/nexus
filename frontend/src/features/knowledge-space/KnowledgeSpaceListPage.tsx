import * as React from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { formatDistanceToNow } from 'date-fns';
import { FolderKanban, Plus, Search, ChevronRight, FileText } from 'lucide-react';
import { Button } from '../../components/ui/Button';
import { Input } from '../../components/ui/Input';
import { api } from '../../lib/api';
import { KnowledgeSpace } from '../../types';

export function KnowledgeSpaceListPage() {
  const queryClient = useQueryClient();
  const [searchParams] = useSearchParams();
  const [search, setSearch] = React.useState('');
  const [showCreateForm, setShowCreateForm] = React.useState(searchParams.get('new') === '1');
  const [newSpaceName, setNewSpaceName] = React.useState('');
  const [newSpaceDescription, setNewSpaceDescription] = React.useState('');

  const { data: spaces, isLoading, error } = useQuery<KnowledgeSpace[]>({
    queryKey: ['spaces'],
    queryFn: () => api.get<KnowledgeSpace[]>('/spaces'),
  });

  const createMutation = useMutation({
    mutationFn: (space: { name: string; description: string }) =>
      api.post<KnowledgeSpace>('/spaces', space),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['spaces'] });
      setShowCreateForm(false);
      setNewSpaceName('');
      setNewSpaceDescription('');
    },
  });

  const filteredSpaces = spaces?.filter((space) =>
    space.name.toLowerCase().includes(search.toLowerCase())
  );

  const handleCreateSpace = (e: React.FormEvent) => {
    e.preventDefault();
    createMutation.mutate({ name: newSpaceName, description: newSpaceDescription });
  };

  if (isLoading) {
    return (
      <div className="flex min-h-dvh items-center justify-center">
        <div className="flex flex-col items-center gap-3 glass-strong rounded-xl p-8">
          <div className="w-10 h-10 border-2 border-primary/30 border-t-primary rounded-full animate-spin" />
          <p className="text-sm text-muted-foreground">Loading spaces...</p>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-6 text-center">
        <div className="glass-strong rounded-xl p-8 max-w-md mx-auto border border-border/20">
          <p className="text-destructive glow-primary">Failed to load spaces</p>
        </div>
      </div>
    );
  }

  return (
    <div className="p-4 md:p-6 max-w-7xl mx-auto min-h-dvh">
      <div className="flex items-center justify-between mb-8">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">
            <span className="text-gradient-primary text-4xl">Knowledge Spaces</span>
          </h1>
          <p className="text-muted-foreground">Manage your knowledge spaces and documents</p>
        </div>
        <Button
          variant="default"
          size="sm"
          onClick={() => setShowCreateForm(!showCreateForm)}
          className="gap-2 glass-strong hover:glow-primary transition-all"
        >
          <Plus className="h-4 w-4" />
          Create New Space
        </Button>
      </div>

      {showCreateForm && (
        <div className="glass-strong rounded-xl p-6 mb-6 border border-border/20">
          <h3 className="text-lg font-semibold mb-1 glow-primary">Create New Space</h3>
          <p className="text-sm text-muted-foreground mb-4">Enter a name and description for your new knowledge space</p>
          <form onSubmit={handleCreateSpace} className="space-y-4">
            <div className="space-y-2">
              <label htmlFor="space-name" className="text-sm font-medium text-foreground/80">Name</label>
              <Input
                id="space-name"
                value={newSpaceName}
                onChange={(e) => setNewSpaceName(e.target.value)}
                placeholder="My Knowledge Space"
                required
                className="bg-background border-border rounded-lg"
              />
            </div>
            <div className="space-y-2">
              <label htmlFor="space-description" className="text-sm font-medium text-foreground/80">Description</label>
              <Input
                id="space-description"
                value={newSpaceDescription}
                onChange={(e) => setNewSpaceDescription(e.target.value)}
                placeholder="A brief description of this space"
                className="bg-background border-border rounded-lg"
              />
            </div>
            <div className="flex gap-2">
              <Button type="submit" loading={createMutation.isPending}>
                Create Space
              </Button>
              <Button
                type="button"
                variant="outline"
                onClick={() => setShowCreateForm(false)}
                className="hover:glow-primary transition-all"
              >
                Cancel
              </Button>
            </div>
          </form>
        </div>
      )}

      <div className="relative mb-6">
        <div className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground">
          <Search className="h-4 w-4" />
        </div>
        <Input
          placeholder="Search spaces..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          aria-label="Search spaces"
          className="pl-10 bg-background border-border rounded-lg glass-strong focus-visible:ring-2 focus-visible:ring-ring"
        />
      </div>

      {filteredSpaces && filteredSpaces.length > 0 ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
          {filteredSpaces.map((space) => (
            <Link key={space.id} to={`/spaces/${space.id}`} className="block group no-underline">
              <div className="glass-strong rounded-xl p-6 h-full hover:glow-primary hover:-translate-y-1 transition-all duration-300 border border-border/20">
                <div className="flex items-center gap-2 mb-3">
                  <FolderKanban className="h-5 w-5 text-primary" />
                  <h3 className="text-lg font-semibold truncate group-hover:text-accent transition-colors">{space.name}</h3>
                </div>
                <p className="text-sm text-muted-foreground line-clamp-2 mb-4">{space.description}</p>
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2 text-sm text-muted-foreground">
                    <FileText className="h-4 w-4" />
                    <span>{space.document_count} documents</span>
                  </div>
                  <span className="text-xs text-muted-foreground">
                    {formatDistanceToNow(new Date(space.updated_at), { addSuffix: true })}
                  </span>
                </div>
                <div className="flex items-center justify-end mt-3 pt-3 border-t border-border/30">
                  <ChevronRight className="h-4 w-4 text-muted-foreground group-hover:text-accent group-hover:translate-x-1 transition-all" />
                </div>
              </div>
            </Link>
          ))}
        </div>
      ) : (
        <div className="flex flex-col items-center justify-center py-16 text-center">
          <div className="p-4 rounded-2xl bg-primary/10 mb-4 glass-strong">
            <FolderKanban className="h-10 w-10 text-primary" />
          </div>
          <h3 className="text-lg font-medium glow-primary">No spaces found</h3>
          <p className="text-muted-foreground mt-1">
            {search ? 'No spaces match your search' : 'Create your first space to get started'}
          </p>
        </div>
      )}
    </div>
  );
}
