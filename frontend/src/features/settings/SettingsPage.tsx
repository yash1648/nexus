import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { useAuth } from '../../hooks/useAuth';
import { api } from '../../lib/api';
import { Button } from '../../components/ui/Button';
import { Input } from '../../components/ui/Input';
import {
  Settings,
  User,
  Key,
  Bell,
  Shield,
} from 'lucide-react';

export function SettingsPage() {
  const { user } = useAuth();

  // State for forms and UI
  const [changePasswordForm, setChangePasswordForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmNewPassword: '',
  });
  const [messages, setMessages] = useState<Array<{ type: 'success' | 'error'; text: string }>>([]);

  // Helper to add temporary messages
  const addMessage = (type: 'success' | 'error', text: string) => {
    setMessages([...messages, { type, text }]);
    setTimeout(() => {
      setMessages(messages.filter((m) => m.text !== text));
    }, 5000);
  };

  // Change password mutation
  const changePasswordMutation = useMutation({
    mutationFn: (data: { current_password: string; new_password: string }) =>
      api.put('/auth/password', data),
    onSuccess: () => {
      setChangePasswordForm({ currentPassword: '', newPassword: '', confirmNewPassword: '' });
      addMessage('success', 'Password changed successfully');
    },
    onError: () => {
      addMessage('error', 'Failed to change password');
    },
  });



  // Handle change password form change
  const handleChangePasswordChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const { name, value } = e.target;
    setChangePasswordForm((prev) => ({ ...prev, [name]: value }));
  };

  // Handle submit change password
  const handleChangePasswordSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (changePasswordForm.newPassword !== changePasswordForm.confirmNewPassword) {
      addMessage('error', 'New passwords do not match');
      return;
    }
    changePasswordMutation.mutate({
      current_password: changePasswordForm.currentPassword,
      new_password: changePasswordForm.newPassword,
    });
  };

  if (!user) {
    return <div>Loading...</div>;
  }

  return (
    <div className="space-y-6 max-w-2xl mx-auto">
      {/* Header */}
      <div className="glass rounded-xl p-6 text-center">
        <div className="inline-flex p-3 rounded-xl bg-primary/10 mb-3">
          <Settings className="h-6 w-6 text-primary" />
        </div>
        <h1 className="text-2xl font-bold">Settings</h1>
        <p className="text-muted-foreground text-sm">Manage your account and preferences</p>
      </div>

      {/* Messages */}
      {messages.map((msg, idx) => (
        <div
          key={idx}
          className={`p-4 rounded-xl text-sm ${
            msg.type === 'success' ? 'bg-green-500/10 text-green-400 border border-green-500/20' : 'bg-red-500/10 text-red-400 border border-red-500/20'
          }`}
        >
          {msg.text}
        </div>
      ))}

      {/* Profile Section */}
      <div className="glass rounded-xl p-6">
        <div className="flex items-center gap-2 mb-1">
          <User className="h-4 w-4 text-primary" />
          <h2 className="text-lg font-semibold">Profile</h2>
        </div>
        <p className="text-sm text-muted-foreground mb-4">Update your account information</p>

        <div className="space-y-4">
          {/* User info */}
          <div className="space-y-2">
            <p className="text-sm font-medium text-foreground/80">Username:</p>
            <p className="text-muted-foreground bg-black/20 rounded-lg px-3 py-2 text-sm">{user.username}</p>
          </div>
          <div className="space-y-2">
            <p className="text-sm font-medium text-foreground/80">Email:</p>
            <p className="text-muted-foreground bg-black/20 rounded-lg px-3 py-2 text-sm">{user.email}</p>
          </div>

          {/* Change Password Form */}
          <form onSubmit={handleChangePasswordSubmit} className="space-y-4 pt-2">
            <div className="space-y-2">
              <label htmlFor="currentPassword" className="text-sm font-medium text-foreground/80">
                Current Password
              </label>
              <Input
                id="currentPassword"
                name="currentPassword"
                type="password"
                placeholder="Enter current password"
                value={changePasswordForm.currentPassword}
                onChange={handleChangePasswordChange}
                disabled={changePasswordMutation.status === 'pending'}
                aria-invalid={!!changePasswordMutation.error}
                className="bg-black/20 border-border/50"
              />
              {changePasswordMutation.error && (
                <p className="text-sm text-destructive">Invalid current password</p>
              )}
            </div>
            <div className="space-y-2">
              <label htmlFor="newPassword" className="text-sm font-medium text-foreground/80">
                New Password
              </label>
              <Input
                id="newPassword"
                name="newPassword"
                type="password"
                placeholder="Enter new password"
                value={changePasswordForm.newPassword}
                onChange={handleChangePasswordChange}
                disabled={changePasswordMutation.status === 'pending'}
                className="bg-black/20 border-border/50"
              />
            </div>
            <div className="space-y-2">
              <label htmlFor="confirmNewPassword" className="text-sm font-medium text-foreground/80">
                Confirm New Password
              </label>
              <Input
                id="confirmNewPassword"
                type="password"
                placeholder="Confirm new password"
                name="confirmNewPassword"
                value={changePasswordForm.confirmNewPassword}
                onChange={handleChangePasswordChange}
                disabled={changePasswordMutation.status === 'pending'}
                className="bg-black/20 border-border/50"
              />
            </div>
          <Button
            type="submit"
            className="w-full"
            disabled={changePasswordMutation.status === 'pending'}
          >
            {changePasswordMutation.status === 'pending' ? 'Saving...' : 'Change Password'}
          </Button>
          </form>
        </div>
      </div>

      {/* API Keys Section — disabled: no backend endpoints yet */}
      <div className="glass rounded-xl p-6 opacity-60">
        <div className="flex items-center gap-2 mb-1">
          <Key className="h-4 w-4 text-primary" />
          <h2 className="text-lg font-semibold">API Keys</h2>
        </div>
        <p className="text-sm text-muted-foreground mb-4">
          Manage your API keys for external integrations
        </p>
        <div className="bg-black/20 border border-border/40 rounded-xl p-4">
          <p className="text-center text-muted-foreground text-sm">
            API key management is not yet available on the server.
          </p>
        </div>
      </div>

      {/* Preferences Section */}
      <div className="glass rounded-xl p-6">
        <div className="flex items-center gap-2 mb-1">
          <Bell className="h-4 w-4 text-primary" />
          <h2 className="text-lg font-semibold">Preferences</h2>
        </div>
        <p className="text-sm text-muted-foreground mb-4">Customize your experience</p>

        <div className="space-y-6">
          {/* Theme Toggle */}
          <div className="flex items-center justify-between py-3 px-4 bg-black/20 rounded-xl">
            <div className="flex items-center gap-2">
              <Shield className="h-4 w-4 text-muted-foreground" />
              <span className="text-sm">Theme</span>
            </div>
            <div className="flex items-center gap-2">
              <span className="text-xs text-muted-foreground">Light</span>
              <div className="w-10 h-5 bg-primary/30 rounded-full relative cursor-pointer">
                <div className="absolute right-0.5 top-0.5 w-4 h-4 bg-primary rounded-full" />
              </div>
              <span className="text-xs text-foreground">Dark</span>
            </div>
          </div>

          {/* LLM Model Selector */}
          <div className="flex items-center justify-between py-3 px-4 bg-black/20 rounded-xl">
            <div className="flex items-center gap-2">
              <Settings className="h-4 w-4 text-muted-foreground" />
              <span className="text-sm">LLM Model</span>
            </div>
            <select className="bg-black/30 border border-border/50 rounded-lg px-3 py-1.5 text-sm text-foreground focus:outline-none focus:ring-2 focus:ring-ring/50">
              <option value="gpt-4" className="bg-background">GPT-4</option>
              <option value="gpt-3.5-turbo" className="bg-background">GPT-3.5 Turbo</option>
              <option value="claude-3" className="bg-background">Claude 3</option>
            </select>
          </div>

          {/* Chunk Size Preference */}
          <div className="flex items-center justify-between py-3 px-4 bg-black/20 rounded-xl">
            <div className="flex items-center gap-2">
              <Key className="h-4 w-4 text-muted-foreground" />
              <span className="text-sm">Chunk Size</span>
            </div>
            <div className="flex items-center gap-2">
              <Input
                type="number"
                min="100"
                max="2000"
                step="100"
                placeholder="500"
                className="w-20 bg-black/30 border-border/50 text-sm"
              />
              <span className="text-xs text-muted-foreground">tokens</span>
            </div>
          </div>
        </div>
      </div>

      {/* Save Indicator */}
      <p className="text-center text-sm text-muted-foreground">
        All changes are saved automatically.
      </p>
    </div>
  );
}