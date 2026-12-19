import React from 'react';
import { ArrowLeft, LayoutGrid } from 'lucide-react';
import { useBeast } from '../state/BeastStore';

export const PageHeader: React.FC<{
  title: string;
  subtitle?: string;
  backToHome?: boolean;
  action?: React.ReactNode;
}> = ({ title, subtitle, backToHome = false, action }) => {
  const { setRoute, setMoreOpen } = useBeast();

  return (
    <header className="flex items-start justify-between gap-4 mb-6">
      <div className="flex items-start gap-3 min-w-0">
        {backToHome && (
          <button
            type="button"
            onClick={() => setRoute('HOME')}
            aria-label="Back to Home"
            className="mt-0.5 w-10 h-10 rounded-xl border border-[var(--border)] bg-[var(--surface)] flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text-primary)] shrink-0"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
        )}
        <div className="min-w-0">
          <h1 className="font-display text-3xl sm:text-4xl font-bold tracking-tight text-[var(--text-primary)] leading-none">
            {title}
          </h1>
          {subtitle && (
            <p className="text-sm text-[var(--text-secondary)] mt-1.5">{subtitle}</p>
          )}
        </div>
      </div>
      <div className="flex items-center gap-2 shrink-0">
        {action}
        <button
          type="button"
          onClick={() => setMoreOpen(true)}
          aria-label="Open all modules"
          className="lg:hidden w-10 h-10 rounded-xl border border-[var(--border)] bg-[var(--surface)] flex items-center justify-center text-[var(--accent)]"
        >
          <LayoutGrid className="w-4 h-4" />
        </button>
      </div>
    </header>
  );
};

export const ProgressBar: React.FC<{
  value: number;
  max: number;
  color?: string;
  className?: string;
}> = ({ value, max, color = 'var(--accent)', className = '' }) => {
  const pct = Math.max(0, Math.min(100, (value / Math.max(1, max)) * 100));
  return (
    <div className={`h-2 w-full rounded-full bg-[var(--surface-elevated)] overflow-hidden ${className}`}>
      <div
        className="h-full rounded-full transition-all duration-300"
        style={{ width: `${pct}%`, backgroundColor: color }}
      />
    </div>
  );
};

export const MetricCell: React.FC<{
  label: string;
  value: string;
  sub?: string;
  accent?: string;
}> = ({ label, value, sub, accent }) => (
  <div className="min-w-0">
    <div className="text-[11px] font-medium uppercase tracking-wider text-[var(--text-tertiary)] truncate">
      {label}
    </div>
    <div
      className="font-mono-num text-2xl font-bold mt-0.5 leading-tight truncate"
      style={accent ? { color: accent } : undefined}
    >
      {value}
    </div>
    {sub && <div className="text-xs text-[var(--text-secondary)] mt-0.5 truncate">{sub}</div>}
  </div>
);
