import React from 'react';
import {
  Activity,
  Award,
  BookOpen,
  Calendar,
  Dumbbell,
  Flame,
  HeartPulse,
  Home,
  LayoutGrid,
  MessageSquare,
  Plus,
  Settings,
  Shield,
  Sparkles,
  TrendingUp,
  Trophy,
  Utensils,
  Wallet,
  Briefcase,
  Database,
  FileBarChart,
  Moon,
  CheckSquare,
  ShoppingCart,
  Pill,
  Target,
  Map,
  Compass,
  SlidersHorizontal,
  Camera,
  ClipboardList,
  Building2,
} from 'lucide-react';
import type { AppRoute, PrimaryTab } from '../types/entities';
import { useBeast } from '../state/BeastStore';
import { getRankStatus } from '../core/ascensionEngine';

export const PRIMARY_NAV_ITEMS: { id: PrimaryTab; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
  { id: 'HOME', label: 'Home', icon: Home },
  { id: 'TRAIN', label: 'Train', icon: Dumbbell },
  { id: 'NUTRITION', label: 'Nutrition', icon: Utensils },
  { id: 'PROGRESS', label: 'Progress', icon: TrendingUp },
  { id: 'COACH', label: 'Coach', icon: MessageSquare },
];

export const SECONDARY_MODULES: {
  group: string;
  items: { route: AppRoute; label: string; icon: React.ComponentType<{ className?: string }>; optIn?: boolean }[];
}[] = [
  {
    group: 'Ascension RPG',
    items: [
      { route: 'CHARACTER', label: 'Character Evolution', icon: Shield },
      { route: 'TROPHIES', label: 'Trophy Hall', icon: Trophy },
      { route: 'MUSCLE_MAP', label: 'Muscle Map', icon: Activity },
      { route: 'WRAPPED', label: 'Wrapped Recap', icon: Sparkles },
      { route: 'BRIEFINGS', label: 'Briefings & Comeback', icon: Compass },
    ],
  },
  {
    group: 'Arena & Body',
    items: [
      { route: 'CULT_HUB', label: 'Cult Command Centre', icon: Building2 },
      { route: 'GYM_PREP', label: 'Gym Bag Prep', icon: Briefcase },
      { route: 'INBODY', label: 'InBody Reports', icon: ClipboardList },
      { route: 'PHOTOS', label: 'Progress Photos', icon: Camera },
      { route: 'WOMENS_HEALTH', label: 'Goddess Health', icon: HeartPulse, optIn: true },
    ],
  },
  {
    group: 'Lifestyle & Ops',
    items: [
      { route: 'HABITS', label: 'Daily Habits', icon: CheckSquare },
      { route: 'RECOVERY', label: 'Recovery & Sleep', icon: Moon },
      { route: 'CHALLENGES', label: 'Challenges', icon: Flame },
      { route: 'ROADMAP', label: 'Roadmap', icon: Map },
      { route: 'VISION_BOARD', label: 'Vision Board', icon: Target },
      { route: 'JOURNAL', label: 'Journal', icon: BookOpen },
      { route: 'SUPPLEMENTS', label: 'Supplements', icon: Pill },
      { route: 'GROCERIES', label: 'Groceries', icon: ShoppingCart },
      { route: 'SCHEDULE', label: 'Schedule (.ics)', icon: Calendar },
      { route: 'FINANCE', label: 'Fitness Finance', icon: Wallet },
    ],
  },
  {
    group: 'Insights & System',
    items: [
      { route: 'REPORTS', label: 'Reports & Review', icon: FileBarChart },
      { route: 'ACTION_PLAN', label: 'Action Plan', icon: Award },
      { route: 'PERSONALIZATION', label: 'Personalization', icon: SlidersHorizontal },
      { route: 'SETTINGS', label: 'Settings & Themes', icon: Settings },
      { route: 'BACKUP', label: 'Backup & Export', icon: Database },
    ],
  },
];

export const SidebarRail: React.FC = () => {
  const { state, route, setRoute, setMoreOpen, setQuickAddOpen, activeWorkout } = useBeast();
  const rank = getRankStatus(state.xpTotal, state.profile);

  return (
    <aside className="hidden lg:flex flex-col w-64 shrink-0 h-screen sticky top-0 border-r border-[var(--border)] bg-[var(--bg-secondary)] px-3 py-5 justify-between">
      <div className="flex flex-col gap-6 overflow-y-auto pr-1">
        <button
          type="button"
          onClick={() => setRoute('HOME')}
          className="flex items-center gap-3 px-2 text-left"
        >
          <div className="w-9 h-9 rounded-xl bg-[var(--accent-container)] border border-[var(--border-gold)] flex items-center justify-center text-[var(--accent)] shrink-0">
            <Shield className="w-5 h-5" />
          </div>
          <div className="min-w-0">
            <div className="font-display text-lg font-bold tracking-wide text-[var(--text-primary)] leading-none">
              BEAST MODE
            </div>
            <div className="text-[11px] text-[var(--accent)] font-medium mt-0.5 truncate">
              Lvl {rank.level} · {rank.title}
            </div>
          </div>
        </button>

        {activeWorkout && (
          <button
            type="button"
            onClick={() => setRoute('ACTIVE_WORKOUT')}
            className="mx-1 px-3 py-2.5 rounded-xl bg-[var(--accent)] text-[var(--accent-on)] text-xs font-semibold flex items-center justify-between"
          >
            <span className="truncate">Resume: {activeWorkout.title}</span>
            <Dumbbell className="w-4 h-4 shrink-0" />
          </button>
        )}

        <nav className="flex flex-col gap-1" aria-label="Primary navigation">
          {PRIMARY_NAV_ITEMS.map(({ id, label, icon: Icon }) => {
            const active = route === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => setRoute(id)}
                className={`h-11 px-3 rounded-xl flex items-center gap-3 text-sm font-medium transition-colors whitespace-nowrap shrink-0 ${
                  active
                    ? 'bg-[var(--accent-container)] text-[var(--accent)] border border-[var(--border-gold)]'
                    : 'text-[var(--text-secondary)] hover:bg-[var(--surface)] hover:text-[var(--text-primary)] border border-transparent'
                }`}
              >
                <Icon className="w-4 h-4 shrink-0" />
                <span>{label}</span>
              </button>
            );
          })}
        </nav>

        <div className="border-t border-[var(--border)] pt-4 flex flex-col gap-1">
          <div className="px-3 text-[11px] font-medium uppercase tracking-wider text-[var(--text-tertiary)] mb-1">
            Modules
          </div>
          {[
            { route: 'CHARACTER' as AppRoute, label: 'Character Evolution', icon: Shield },
            { route: 'TROPHIES' as AppRoute, label: 'Trophy Hall', icon: Trophy },
            { route: 'MUSCLE_MAP' as AppRoute, label: 'Muscle Map', icon: Activity },
            { route: 'CULT_HUB' as AppRoute, label: 'Cult Command', icon: Building2 },
            { route: 'HABITS' as AppRoute, label: 'Daily Habits', icon: CheckSquare },
            { route: 'FINANCE' as AppRoute, label: 'Finance', icon: Wallet },
            { route: 'REPORTS' as AppRoute, label: 'Reports', icon: FileBarChart },
            { route: 'SETTINGS' as AppRoute, label: 'Settings', icon: Settings },
          ].map(({ route: r, label, icon: Icon }) => (
            <button
              key={r}
              type="button"
              onClick={() => setRoute(r)}
              className={`h-9 px-3 rounded-lg flex items-center gap-3 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                route === r
                  ? 'bg-[var(--surface-elevated)] text-[var(--accent)]'
                  : 'text-[var(--text-secondary)] hover:bg-[var(--surface)] hover:text-[var(--text-primary)]'
              }`}
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span>{label}</span>
            </button>
          ))}
          <button
            type="button"
            onClick={() => setMoreOpen(true)}
            className="h-9 px-3 rounded-lg flex items-center gap-3 text-xs font-medium text-[var(--accent)] hover:bg-[var(--surface)] whitespace-nowrap shrink-0"
          >
            <LayoutGrid className="w-4 h-4 shrink-0" />
            <span>All 25+ Modules</span>
          </button>
        </div>
      </div>

      <button
        type="button"
        onClick={() => setQuickAddOpen(true)}
        className="h-11 w-full rounded-xl bg-[var(--accent)] text-[var(--accent-on)] font-semibold text-sm flex items-center justify-center gap-2 hover:opacity-95 transition-opacity shrink-0"
      >
        <Plus className="w-4 h-4" /> Quick Log
      </button>
    </aside>
  );
};

export const MobileBottomNav: React.FC = () => {
  const { route, setRoute } = useBeast();

  return (
    <nav
      aria-label="Mobile navigation"
      className="lg:hidden fixed bottom-0 left-0 right-0 z-40 border-t border-[var(--border)] bg-[var(--nav-bg)] px-2 pt-1.5 pb-safe"
    >
      <div className="grid grid-cols-5 max-w-lg mx-auto">
        {PRIMARY_NAV_ITEMS.map(({ id, label, icon: Icon }) => {
          const active = route === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => setRoute(id)}
              className={`min-h-[48px] flex flex-col items-center justify-center gap-1 rounded-xl transition-colors whitespace-nowrap shrink-0 ${
                active ? 'text-[var(--accent)]' : 'text-[var(--text-secondary)]'
              }`}
            >
              <Icon className="w-5 h-5" />
              <span className="text-[11px] font-medium leading-none">{label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
};
