import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { formatDistanceToNow } from 'date-fns';
import {
  FolderKanban,
  MessageSquare,
  FileText,
  Plus,
  ArrowRight,
  LayoutDashboard,
} from 'lucide-react';
import { api } from '../../lib/api';
import type { DashboardStats, KnowledgeSpace } from '../../types';
import {
  Card,
  CardContent,
  CardFooter,
  CardHeader,
} from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';

export function DashboardPage() {
  const {
    data: stats,
    isLoading: statsLoading,
    error: statsError,
  } = useQuery<DashboardStats, Error>({
    queryKey: ['dashboard-stats'],
    queryFn: () => api.get<DashboardStats>('/dashboard'),
  });

  const {
    data: spaces,
    isLoading: spacesLoading,
    error: spacesError,
  } = useQuery<KnowledgeSpace[], Error>({
    queryKey: ['spaces'],
    queryFn: () => api.get<KnowledgeSpace[]>('/spaces'),
  });

  if (statsLoading || spacesLoading) {
    return (
      <div className="flex h-full items-center justify-center">
        <div className="flex flex-col items-center gap-3">
          <div className="w-10 h-10 border-2 border-primary/30 border-t-primary rounded-full animate-spin" />
          <p className="text-sm text-muted-foreground">Loading dashboard...</p>
        </div>
      </div>
    );
  }

  if (statsError || spacesError) {
    return (
      <div className="flex h-full items-center justify-center p-6">
        <div className="glass rounded-xl p-8 max-w-md text-center glow-primary">
          <p className="text-muted-foreground">
            Failed to load dashboard data. Please try again later.
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Page Header */}
      <div className="flex items-center justify-between">
        <h1 className="text-3xl font-bold text-gradient-primary">Your Workspaces</h1>
        <Button variant="default" size="lg">
          <Plus className="h-4 w-4 mr-2" />
          New Workspace
        </Button>
      </div>

      {/* Stats cards */}
      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
        <StatCard
          title="Total Spaces"
          value={stats?.total_spaces ?? 0}
          icon={<FolderKanban className="h-5 w-5" />}
          to="/spaces"
        />
        <StatCard
          title="Total Documents"
          value={stats?.total_documents ?? 0}
          icon={<FileText className="h-5 w-5" />}
          to="/spaces"
        />
        <StatCard
          title="Total Conversations"
          value={stats?.total_conversations ?? 0}
          icon={<MessageSquare className="h-5 w-5" />}
          to="/spaces"
        />
      </div>

      {/* Workspace Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
        {spaces && spaces.length > 0 ? (
          spaces.map((ws: KnowledgeSpace) => (
            <Card key={ws.id} className="glass hover:glass-strong hover:-translate-y-1 transition-all duration-300">
              <CardHeader className="p-6">
                <div className="flex flex-row items-center justify-between mb-4">
                  <div>
                    <h3 className="font-semibold text-lg text-foreground">{ws.name}</h3>
                    <p className="text-sm text-muted-foreground line-clamp-2 mt-1">{ws.description}</p>
                  </div>
                  <div className="rounded-xl bg-primary/10 p-3 text-primary hover:bg-primary/20 transition-colors duration-300">
                    <LayoutDashboard className="h-5 w-5" />
                  </div>
                </div>
                <div className="flex items-center gap-4 text-sm text-muted-foreground">
                  <span>{ws.document_count ?? ws.doc_count} docs</span>
                  <span>{formatDistanceToNow(new Date(ws.updated_at ?? ws.created_at), { addSuffix: true })}</span>
                </div>
              </CardHeader>
              <CardFooter className="p-6">
                <Link
                  to={`/spaces/${ws.id}`}
                  className="w-full flex items-center justify-center gap-2 rounded-lg bg-primary/15 text-primary border border-primary/30 px-4 py-2 text-sm font-medium hover:bg-primary/25 transition-all duration-300 hover:-translate-y-0.5"
                >
                  <ArrowRight className="h-4 w-4" />
                  Open
                </Link>
              </CardFooter>
            </Card>
          ))
        ) : (
          <div className="col-span-1 sm:col-span-2 lg:col-span-3 flex flex-col items-center justify-center p-12">
            <div className="w-16 h-16 rounded-full bg-primary/10 flex items-center justify-center mb-6">
              <LayoutDashboard className="h-8 w-8 text-gradient-primary" />
            </div>
            <h2 className="text-xl font-semibold text-foreground mb-4">No workspaces yet</h2>
            <p className="text-muted-foreground text-center max-w-xl mb-6">Create your first workspace to get started</p>
            <Button variant="default" size="lg" className="glass-hover">
              <Plus className="h-4 w-4 mr-2" />
              Create Workspace
            </Button>
          </div>
        )}
      </div>
    </div>
  );
}

function StatCard({
  title,
  value,
  icon,
  to,
}: {
  title: string;
  value: number;
  icon: React.ReactNode;
  to: string;
}) {
  return (
    <Link to={to} className="block">
      <Card className="glass hover:glass-strong hover:-translate-y-1 transition-all duration-300">
        <CardHeader className="flex flex-row items-center justify-between p-6">
          <div className="text-sm font-medium text-muted-foreground">{title}</div>
          <div className="rounded-xl bg-primary/10 p-3 text-primary hover:bg-primary/20 transition-colors duration-300">
            {icon}
          </div>
        </CardHeader>
        <CardContent className="p-6 pt-0">
          <div className="text-4xl font-bold tabular-nums text-foreground">{value}</div>
        </CardContent>
      </Card>
    </Link>
  );
}
