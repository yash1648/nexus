import { forwardRef, HTMLAttributes } from 'react';
import { cn } from '../../lib/utils';

const variantStyles = {
  default: 'bg-background text-foreground',
  destructive: 'border-destructive/50 text-destructive bg-destructive/10',
};

interface AlertProps extends HTMLAttributes<HTMLDivElement> {
  variant?: keyof typeof variantStyles;
}

const Alert = forwardRef<HTMLDivElement, AlertProps>(
  ({ className, variant = 'default', ...props }, ref) => (
    <div
      ref={ref}
      role="alert"
      className={cn('relative w-full rounded-lg border p-4 text-sm', variantStyles[variant], className)}
      {...props}
    />
  )
);
Alert.displayName = 'Alert';

const AlertDescription = forwardRef<HTMLParagraphElement, HTMLAttributes<HTMLParagraphElement>>(
  ({ className, ...props }, ref) => (
    <div ref={ref} className={cn('text-sm', className)} {...props} />
  )
);
AlertDescription.displayName = 'AlertDescription';

export { Alert, AlertDescription };
