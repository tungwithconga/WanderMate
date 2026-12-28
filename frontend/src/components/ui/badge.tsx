import * as React from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const badgeVariants = cva('inline-flex items-center gap-1 whitespace-nowrap rounded-full px-3 py-1 text-xs font-semibold transition-colors', {
  variants: {
    variant: {
      default: 'bg-secondary text-secondary-foreground ring-1 ring-inset ring-emerald-500/25',
      primary: 'bg-primary text-primary-foreground',
      accent: 'bg-accent text-accent-foreground',
      outline: 'border border-white/15 bg-card text-slate-300',
      soft: 'bg-amber-500/15 text-amber-200 ring-1 ring-inset ring-amber-400/25',
      ai: 'bg-amber-500/15 text-amber-200 ring-1 ring-inset ring-amber-400/25',
      warn: 'bg-amber-500/15 text-amber-200 ring-1 ring-inset ring-amber-400/30',
    },
  },
  defaultVariants: { variant: 'default' },
});

export interface BadgeProps extends React.HTMLAttributes<HTMLSpanElement>, VariantProps<typeof badgeVariants> {}

export function Badge({ className, variant, ...props }: BadgeProps) {
  return <span className={cn(badgeVariants({ variant }), className)} {...props} />;
}
