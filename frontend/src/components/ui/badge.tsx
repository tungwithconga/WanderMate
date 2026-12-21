import * as React from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const badgeVariants = cva('inline-flex items-center gap-1 whitespace-nowrap rounded-full px-3 py-1 text-xs font-semibold transition-colors', {
  variants: {
    variant: {
      default: 'bg-secondary text-secondary-foreground ring-1 ring-inset ring-primary/15',
      primary: 'bg-primary text-primary-foreground',
      accent: 'bg-accent text-accent-foreground',
      outline: 'border border-black/[0.08] bg-card text-muted-foreground dark:border-white/[0.12]',
      soft: 'bg-accent-soft text-accent-soft-foreground ring-1 ring-inset ring-amber-500/20',
      ai: 'bg-amber-50 text-amber-800 ring-1 ring-inset ring-amber-500/25 dark:bg-amber-950/70 dark:text-amber-200',
      warn: 'bg-amber-100/90 text-amber-900 ring-1 ring-inset ring-amber-500/25 dark:bg-amber-950 dark:text-amber-200',
    },
  },
  defaultVariants: { variant: 'default' },
});

export interface BadgeProps extends React.HTMLAttributes<HTMLSpanElement>, VariantProps<typeof badgeVariants> {}

export function Badge({ className, variant, ...props }: BadgeProps) {
  return <span className={cn(badgeVariants({ variant }), className)} {...props} />;
}
