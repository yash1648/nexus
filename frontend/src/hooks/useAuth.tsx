import { createContext, useContext, useState, useEffect, useCallback, ReactNode } from 'react';
import { api } from '../lib/api';

interface User {
  id: string;
  username: string;
  email: string;
}

interface AuthContextType {
  user: User | null;
  workspaceId: string | null;
  isAuthenticated: boolean;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (username: string, email: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [workspaceId, setWorkspaceId] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  const fetchWorkspace = useCallback(async () => {
    try {
      const workspaces = await api.get<Array<{ id: string }>>('/workspaces');
      if (workspaces.length > 0) {
        setWorkspaceId(workspaces[0].id);
      }
    } catch {
      // workspace fetch is best-effort
    }
  }, []);

  const checkAuth = useCallback(async () => {
    try {
      const token = localStorage.getItem('access_token');
      if (token) {
        const userData = await api.get<User>('/auth/me');
        setUser(userData);
        await fetchWorkspace();
      }
    } catch {
      localStorage.removeItem('access_token');
      localStorage.removeItem('refresh_token');
    } finally {
      setLoading(false);
    }
  }, [fetchWorkspace]);

  useEffect(() => {
    checkAuth();
  }, [checkAuth]);

  async function login(email: string, password: string) {
    const response = await api.post<{ access_token: string; refresh_token: string }>('/auth/login', { email, password });
    localStorage.setItem('access_token', response.access_token);
    localStorage.setItem('refresh_token', response.refresh_token);
    // Fetch user info after login
    const userData = await api.get<User>('/auth/me');
    setUser(userData);
    await fetchWorkspace();
  }

  async function register(username: string, email: string, password: string) {
    const response = await api.post<{ access_token: string; refresh_token: string }>('/auth/register', { username, email, password });
    localStorage.setItem('access_token', response.access_token);
    localStorage.setItem('refresh_token', response.refresh_token);
    const userData = await api.get<User>('/auth/me');
    setUser(userData);
    await fetchWorkspace();
  }

  async function logout() {
    try {
      await api.post('/auth/logout', {});
    } finally {
      localStorage.removeItem('access_token');
      localStorage.removeItem('refresh_token');
      setUser(null);
      setWorkspaceId(null);
    }
  }

  return (
    <AuthContext.Provider value={{ user, workspaceId, isAuthenticated: !!user, loading, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used within AuthProvider');
  return context;
}
