import * as React from 'react';
import { cn } from '@/lib/utils';

export const Input = React.forwardRef<HTMLInputElement, React.InputHTMLAttributes<HTMLInputElement>>(
  ({ className, type, ...props }, ref) => (
    <input
      type={type}
      ref={ref}
      className={cn(
        'flex min-h-11 w-full rounded-xl border border-black/[0.1] bg-card px-3.5 py-2 text-base transition-all duration-200 placeholder:text-muted-foreground/75 hover:border-black/[0.2] focus-visible:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/30 focus-visible:ring-offset-0 disabled:opacity-50 dark:border-white/[0.14] dark:hover:border-white/[0.24]',
        className,
      )}
      {...props}
    />
  ),
);
Input.displayName = 'Input';

export const Select = React.forwardRef<HTMLSelectElement, React.SelectHTMLAttributes<HTMLSelectElement>>(
  ({ className, ...props }, ref) => (
    <select
      ref={ref}
      className={cn(
        'flex min-h-11 w-full rounded-xl border border-black/[0.1] bg-card px-3 py-2 text-base transition-all duration-200 hover:border-black/[0.2] focus-visible:border-primary focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring/30 focus-visible:ring-offset-0 dark:border-white/[0.14]',
        className,
      )}
      {...props}
    />
  ),
);
Select.displayName = 'Select';

export const Label = ({ className, ...props }: React.LabelHTMLAttributes<HTMLLabelElement>) => (
  <label className={cn('text-sm font-semibold text-foreground', className)} {...props} />
);
