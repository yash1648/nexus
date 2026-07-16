import { useState, useEffect } from 'react';
import { cn } from '../../lib/utils';

interface ToastProps {
  title: string;
  description?: string;
  variant?: 'default' | 'destructive' | 'success';
  onClose: () => void;
}

export function Toast({ title, description, variant = 'default', onClose }: ToastProps) {
  const variants = {
    default: 'bg-popover text-popover-foreground border-border',
    destructive: 'bg-destructive/10 text-destructive border-destructive/30',
    success: 'bg-success/10 text-success border-success/30',
  };

  return (
    <div
      className={cn(
        'pointer-events-auto fixed bottom-4 right-4 z-50 w-full max-w-sm rounded-lg shadow-lg p-4 animate-slide-in',
        variants[variant]
      )}
      role="alert"
    >
      <div className="flex items-start gap-3">
        <div className="flex-1">
          <p className="font-medium">{title}</p>
          {description && <p className="text-sm opacity-80 mt-1">{description}</p>}
        </div>
        <button
          onClick={onClose}
          className="text-muted-foreground hover:text-foreground transition-colors"
          aria-label="Close"
        >
          <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
          </svg>
        </button>
      </div>
    </div>
  );
}

interface ToasterState {
  toasts: Array<{
    id: number;
    title: string;
    description?: string;
    variant?: 'default' | 'destructive' | 'success';
  }>;
}

let toastId = 0;
let listeners: Array<(state: ToasterState) => void> = [];
let state: ToasterState = { toasts: [] };

function notify() {
  listeners.forEach((l) => l(state));
}

export function toast(options: {
  title: string;
  description?: string;
  variant?: 'default' | 'destructive' | 'success';
}) {
  const id = ++toastId;
  state = { ...state, toasts: [...state.toasts, { id, ...options }] };
  notify();
  
  setTimeout(() => {
    dismiss(id);
  }, 5000);
}

export function dismiss(id: number) {
  state = { ...state, toasts: state.toasts.filter((t) => t.id !== id) };
  notify();
}

export function useToaster() {
  const [toastState, setToastState] = useState(state);
  
  useEffect(() => {
    listeners.push(setToastState);
    return () => {
      listeners = listeners.filter((l) => l !== setToastState);
    };
  }, []);

  return toastState;
}

function Toaster() {
  const { toasts } = useToaster();
  
  return (
    <div className="fixed bottom-4 right-4 z-50 flex flex-col gap-2 pointer-events-none">
      {toasts.map((t) => (
        <Toast
          key={t.id}
          title={t.title}
          description={t.description}
          variant={t.variant}
          onClose={() => dismiss(t.id)}
        />
      ))}
    </div>
  );
}

export { Toaster };