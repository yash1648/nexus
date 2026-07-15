import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { formatDistanceToNow } from 'date-fns';
import {
  LayoutDashboard,
  FolderKanban,
  MessageSquare,
  FileText,
  Plus,
  ArrowRight,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { api } from '../../lib/api';
import type { DashboardStats } from '../../types';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '../../components/ui/Card';

export function DashboardPage() {
  const { user } = useAuth();

  const {
    data: stats,
    isLoading,
    error,
  } = useQuery<DashboardStats, Error>({
    queryKey: ['dashboard-stats'],
    queryFn: () => api.get<DashboardStats>('/dashboard'),
  });

  if (isLoading) {
    return (
      <div className="flex h-full items-center justify-center">
        <div className="flex flex-col items-center gap-3">
          <div className="w-10 h-10 border-2 border-primary/30 border-t-primary rounded-full animate-spin" />
          <p className="text-sm text-muted-foreground">Loading dashboard...</p>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="flex h-full items-center justify-center p-6">
        <div className="glass rounded-xl p-8 max-w-md text-center glow-cyan">
          <p className="text-muted-foreground">
            Failed to load dashboard data. Please try again later.
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Welcome banner */}
      <div className="glass rounded-xl p-6 glow-cyan">
        <div className="flex items-center gap-4">
          <div className="p-3 rounded-xl bg-primary/10">
            <LayoutDashboard className="h-6 w-6 text-primary" />
          </div>
          <div>
            <h1 className="text-2xl font-bold tracking-tight">
              Welcome back, <span className="text-gradient-cyan">{user?.username ?? 'User'}</span>!
            </h1>
            <p className="text-muted-foreground">
              Your Nexus workspace is ready.
            </p>
          </div>
        </div>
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

      {/* Recent Conversations */}
      <Card>
        <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-2">
          <div className="space-y-1">
            <CardTitle className="text-base font-medium">Recent Conversations</CardTitle>
            <CardDescription>Your latest interactions</CardDescription>
          </div>
        </CardHeader>
        <CardContent>
          {stats?.recent_conversations && stats.recent_conversations.length > 0 ? (
            <div className="space-y-1">
              {stats.recent_conversations.map((conv) => (
                <Link
                  key={conv.id}
                  to={`/spaces/${conv.knowledge_space_id}/chat/${conv.id}`}
                  className="flex items-center justify-between rounded-lg px-3 py-2.5 hover:bg-white/[0.04] transition-colors group"
                >
                  <div className="space-y-0.5">
                    <p className="font-medium truncate max-w-[200px] md:max-w-[400px] group-hover:text-primary transition-colors">{conv.title}</p>
                    <p className="text-sm text-muted-foreground">
                      {formatDistanceToNow(new Date(conv.created_at), { addSuffix: true })}
                      {' • '}
                      {conv.message_count} messages
                    </p>
                  </div>
                  <ArrowRight className="h-4 w-4 text-muted-foreground group-hover:text-primary transition-colors" />
                </Link>
              ))}
            </div>
          ) : (
            <p className="text-sm text-muted-foreground text-center py-4">
              No recent conversations yet.
            </p>
          )}
        </CardContent>
      </Card>

      {/* Recent Documents */}
      <Card>
        <CardHeader className="flex flex-row items-center justify-between space-y-0 pb-2">
          <div className="space-y-1">
            <CardTitle className="text-base font-medium">Recent Documents</CardTitle>
            <CardDescription>Your latest uploads</CardDescription>
          </div>
        </CardHeader>
        <CardContent>
          {stats?.recent_documents && stats.recent_documents.length > 0 ? (
            <div className="space-y-1">
              {stats.recent_documents.map((doc) => (
                <Link
                  key={doc.id}
                  to={`/spaces/${doc.knowledge_space_id}`}
                  className="flex items-center justify-between rounded-lg px-3 py-2.5 hover:bg-white/[0.04] transition-colors group"
                >
                  <div className="space-y-0.5">
                    <p className="font-medium truncate max-w-[200px] md:max-w-[400px] group-hover:text-primary transition-colors">{doc.original_filename}</p>
                    <div className="flex items-center gap-2">
                      <StatusBadge status={doc.status} />
                      <span className="text-sm text-muted-foreground">
                        {formatDistanceToNow(new Date(doc.uploaded_at), { addSuffix: true })}
                      </span>
                    </div>
                  </div>
                  <ArrowRight className="h-4 w-4 text-muted-foreground group-hover:text-primary transition-colors" />
                </Link>
              ))}
            </div>
          ) : (
            <p className="text-sm text-muted-foreground text-center py-4">
              No recent documents yet.
            </p>
          )}
        </CardContent>
      </Card>

      {/* Quick actions */}
      <div className="flex flex-wrap items-center gap-4 pt-2">
        <Link
          to="/spaces?new=1"
          className="inline-flex items-center gap-2 rounded-lg bg-primary/15 text-primary border border-primary/30 px-4 py-2 text-sm font-medium hover:bg-primary/25 transition-all glow-cyan-sm"
        >
          <Plus className="h-4 w-4" />
          New Knowledge Space
        </Link>
        <Link
          to="/spaces"
          className="inline-flex items-center gap-2 rounded-lg bg-secondary/50 text-secondary-foreground border border-border/50 px-4 py-2 text-sm font-medium hover:bg-secondary transition-all"
        >
          <FileText className="h-4 w-4" />
          Upload Document
        </Link>
        <Link
          to="/spaces"
          className="inline-flex items-center gap-2 rounded-lg bg-secondary/50 text-secondary-foreground border border-border/50 px-4 py-2 text-sm font-medium hover:bg-secondary transition-all"
        >
          <MessageSquare className="h-4 w-4" />
          Start Chat
        </Link>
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
    <Link
      to={to}
      className="block glass rounded-xl p-5 hover:glow-cyan transition-all duration-300 group"
    >
      <div className="flex items-center justify-between">
        <div className="space-y-1">
          <p className="text-sm font-medium text-muted-foreground">{title}</p>
          <p className="text-3xl font-bold tabular-nums">{value}</p>
        </div>
        <div className="rounded-xl bg-primary/10 p-3 text-primary group-hover:bg-primary/20 transition-colors">
          {icon}
        </div>
      </div>
    </Link>
  );
}

function StatusBadge({ status }: { status: string }) {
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
