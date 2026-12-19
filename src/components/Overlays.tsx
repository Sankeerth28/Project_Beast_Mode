import React, { useState } from 'react';
import { Award, Droplets, Footprints, Moon, Plus, Scale, Shield, Wallet, X } from 'lucide-react';
import { useBeast } from '../state/BeastStore';
import { SECONDARY_MODULES } from './NavigationChrome';
import { todayIso } from '../core/dateUtils';
import { getCharacterArtwork } from '../data/assetManifest';
import { getMotivationQuote, getRankStatus } from '../core/ascensionEngine';

export const QuickAddModal: React.FC = () => {
  const { quickAddOpen, setQuickAddOpen, state, updateDailyMetrics, addExpense, pushToast } = useBeast();
  const [tab, setTab] = useState<'METRICS' | 'EXPENSE'>('METRICS');
  const today = todayIso();
  const cur = state.dailyMetrics[today] ?? { date: today, waterMl: 0, steps: 0, creatineTaken: false };
  const [weight, setWeight] = useState(cur.weightKg ? String(cur.weightKg) : '');
  const [steps, setSteps] = useState('');
  const [sleep, setSleep] = useState(cur.sleepHours ? String(cur.sleepHours) : '');
  const [expTitle, setExpTitle] = useState('');
  const [expAmt, setExpAmt] = useState('');
  const [expCat, setExpCat] = useState<'Protein' | 'Groceries' | 'Supplements' | 'Gym' | 'Eating Out' | 'Other'>('Protein');

  if (!quickAddOpen) return null;

  const saveMetrics = () => {
    const patch: Record<string, unknown> = {};
    if (weight.trim()) patch.weightKg = Number(weight);
    if (steps.trim()) patch.steps = cur.steps + Number(steps);
    if (sleep.trim()) patch.sleepHours = Number(sleep);
    if (Object.keys(patch).length > 0) {
      updateDailyMetrics(today, patch);
      pushToast('Daily log updated', undefined, 'success');
    }
    setSteps('');
    setQuickAddOpen(false);
  };

  const saveExpense = () => {
    const amount = Number(expAmt);
    if (!expTitle.trim() || !amount || amount <= 0) return;
    addExpense({ date: today, title: expTitle.trim(), amountInr: amount, category: expCat, isPlanned: true, notes: '' });
    setExpTitle('');
    setExpAmt('');
    setQuickAddOpen(false);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/70 p-0 sm:p-4">
      <div className="w-full sm:max-w-md rounded-t-2xl sm:rounded-2xl bg-[var(--surface)] border border-[var(--border)] p-5">
        <div className="flex items-center justify-between mb-4">
          <h2 className="font-display text-xl font-bold tracking-wide">Quick Log</h2>
          <button
            type="button"
            onClick={() => setQuickAddOpen(false)}
            aria-label="Close quick log"
            className="w-9 h-9 rounded-lg border border-[var(--border)] flex items-center justify-center text-[var(--text-secondary)]"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="grid grid-cols-2 gap-2 mb-4">
          <button
            type="button"
            onClick={() => updateDailyMetrics(today, { waterMl: cur.waterMl + 500 })}
            className="h-11 rounded-xl border border-[var(--border)] bg-[var(--surface-elevated)] flex items-center justify-center gap-2 text-xs font-medium hover:border-[var(--system-blue)]"
          >
            <Droplets className="w-4 h-4 text-[var(--system-blue)]" /> +500ml Water
          </button>
          <button
            type="button"
            onClick={() => updateDailyMetrics(today, { steps: cur.steps + 1000 })}
            className="h-11 rounded-xl border border-[var(--border)] bg-[var(--surface-elevated)] flex items-center justify-center gap-2 text-xs font-medium hover:border-[var(--secondary-accent)]"
          >
            <Footprints className="w-4 h-4 text-[var(--secondary-accent)]" /> +1,000 Steps
          </button>
        </div>

        <div className="flex border-b border-[var(--border)] mb-4">
          {(['METRICS', 'EXPENSE'] as const).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setTab(t)}
              className={`flex-1 pb-2 text-xs font-semibold border-b-2 transition-colors ${
                tab === t ? 'border-[var(--accent)] text-[var(--accent)]' : 'border-transparent text-[var(--text-secondary)]'
              }`}
            >
              {t === 'METRICS' ? 'Weight / Sleep / Steps' : 'Log Expense (₹)'}
            </button>
          ))}
        </div>

        {tab === 'METRICS' ? (
          <div className="space-y-3">
            <label className="block">
              <span className="text-xs text-[var(--text-secondary)] flex items-center gap-1.5 mb-1"><Scale className="w-3.5 h-3.5" /> Morning Weight (kg)</span>
              <input type="number" step="0.1" value={weight} onChange={(e) => setWeight(e.target.value)} placeholder="e.g. 73.4" className="w-full h-11 px-3 rounded-xl bg-[var(--bg)] border border-[var(--border)] text-sm tabular-nums" />
            </label>
            <label className="block">
              <span className="text-xs text-[var(--text-secondary)] flex items-center gap-1.5 mb-1"><Moon className="w-3.5 h-3.5" /> Sleep Hours</span>
              <input type="number" step="0.25" value={sleep} onChange={(e) => setSleep(e.target.value)} placeholder="e.g. 7.5" className="w-full h-11 px-3 rounded-xl bg-[var(--bg)] border border-[var(--border)] text-sm tabular-nums" />
            </label>
            <label className="block">
              <span className="text-xs text-[var(--text-secondary)] flex items-center gap-1.5 mb-1"><Footprints className="w-3.5 h-3.5" /> Add Steps</span>
              <input type="number" step="500" value={steps} onChange={(e) => setSteps(e.target.value)} placeholder="e.g. 2500" className="w-full h-11 px-3 rounded-xl bg-[var(--bg)] border border-[var(--border)] text-sm tabular-nums" />
            </label>
            <button type="button" onClick={saveMetrics} className="w-full h-11 rounded-xl bg-[var(--accent)] text-[var(--accent-on)] font-semibold text-sm flex items-center justify-center gap-2">
              <Plus className="w-4 h-4" /> Save Today's Metrics
            </button>
          </div>
        ) : (
          <div className="space-y-3">
            <label className="block">
              <span className="text-xs text-[var(--text-secondary)] flex items-center gap-1.5 mb-1"><Wallet className="w-3.5 h-3.5" /> Item</span>
              <input type="text" value={expTitle} onChange={(e) => setExpTitle(e.target.value)} placeholder="e.g. Egg tray (30)" className="w-full h-11 px-3 rounded-xl bg-[var(--bg)] border border-[var(--border)] text-sm" />
            </label>
            <div className="grid grid-cols-2 gap-3">
              <label className="block">
                <span className="text-xs text-[var(--text-secondary)] mb-1 block">Amount (₹)</span>
                <input type="number" value={expAmt} onChange={(e) => setExpAmt(e.target.value)} placeholder="210" className="w-full h-11 px-3 rounded-xl bg-[var(--bg)] border border-[var(--border)] text-sm tabular-nums" />
              </label>
              <label className="block">
                <span className="text-xs text-[var(--text-secondary)] mb-1 block">Category</span>
                <select value={expCat} onChange={(e) => setExpCat(e.target.value as typeof expCat)} className="w-full h-11 px-3 rounded-xl bg-[var(--bg)] border border-[var(--border)] text-sm">
                  {['Protein', 'Groceries', 'Supplements', 'Gym', 'Eating Out', 'Other'].map((c) => <option key={c}>{c}</option>)}
                </select>
              </label>
            </div>
            <button type="button" onClick={saveExpense} className="w-full h-11 rounded-xl bg-[var(--accent)] text-[var(--accent-on)] font-semibold text-sm">
              Log Expense
            </button>
          </div>
        )}
      </div>
    </div>
  );
};

export const MoreModulesDrawer: React.FC = () => {
  const { moreOpen, setMoreOpen, setRoute, state } = useBeast();
  if (!moreOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-black/70">
      <div className="w-full max-w-md h-full bg-[var(--surface)] border-l border-[var(--border)] p-5 overflow-y-auto">
        <div className="flex items-center justify-between mb-5">
          <div>
            <h2 className="font-display text-2xl font-bold tracking-wide">Command Directory</h2>
            <p className="text-xs text-[var(--text-secondary)]">All Ascension 3.0 modules</p>
          </div>
          <button
            type="button"
            onClick={() => setMoreOpen(false)}
            aria-label="Close directory"
            className="w-9 h-9 rounded-lg border border-[var(--border)] flex items-center justify-center text-[var(--text-secondary)]"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
        <div className="space-y-6 pb-8">
          {SECONDARY_MODULES.map((group) => (
            <div key={group.group}>
              <h3 className="text-[11px] font-semibold uppercase tracking-wider text-[var(--text-tertiary)] mb-2">
                {group.group}
              </h3>
              <div className="grid grid-cols-1 gap-1.5">
                {group.items.map(({ route, label, icon: Icon, optIn }) => (
                  <button
                    key={route}
                    type="button"
                    onClick={() => {
                      setRoute(route);
                      setMoreOpen(false);
                    }}
                    className="h-11 px-3 rounded-xl border border-[var(--border)] bg-[var(--bg-secondary)] hover:border-[var(--accent)] flex items-center justify-between text-sm text-[var(--text-primary)]"
                  >
                    <span className="flex items-center gap-3">
                      <Icon className="w-4 h-4 text-[var(--accent)]" />
                      {label}
                    </span>
                    {optIn && !state.profile.womensHealthEnabled && (
                      <span className="text-[11px] text-[var(--text-tertiary)]">Opt-in</span>
                    )}
                  </button>
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

export const DailySplashOverlay: React.FC = () => {
  const { splashOpen, dismissSplash, state } = useBeast();
  if (!splashOpen) return null;
  const rank = getRankStatus(state.xpTotal, state.profile);
  const quote = getMotivationQuote(state.profile.motivationStyle);
  const art = getCharacterArtwork(state.profile.characterStyle, rank.index);

  return (
    <div className="fixed inset-0 z-50 bg-[#08090D] flex items-center justify-center p-6">
      <div className="max-w-md w-full rounded-2xl border border-[var(--border-gold)] bg-[var(--surface)] overflow-hidden">
        <div className="relative h-64 w-full">
          <img src={art} alt={rank.title} className="w-full h-full object-cover object-top" />
          <div className="absolute inset-0 bg-gradient-to-t from-[var(--surface)] via-black/30 to-transparent" />
          <div className="absolute bottom-3 left-5">
            <div className="text-xs font-semibold uppercase tracking-widest text-[var(--accent)]">
              Level {rank.level} · {rank.title}
            </div>
            <h2 className="font-display text-3xl font-bold text-white">Daily Ascension</h2>
          </div>
        </div>
        <div className="p-6 space-y-5">
          <blockquote className="text-base text-[var(--text-primary)] leading-relaxed">
            “{quote.quote}”
            <footer className="text-xs text-[var(--text-secondary)] mt-2">— {quote.author}</footer>
          </blockquote>
          <button
            type="button"
            onClick={dismissSplash}
            className="w-full h-11 rounded-xl bg-[var(--accent)] text-[var(--accent-on)] font-semibold text-sm"
          >
            Enter Command Centre
          </button>
        </div>
      </div>
    </div>
  );
};

export const RankUpCeremonyModal: React.FC = () => {
  const { rankUpQueue, dismissRankUp, state } = useBeast();
  if (!rankUpQueue) return null;
  const art = getCharacterArtwork(state.profile.characterStyle, rankUpQueue.level - 1);

  return (
    <div className="fixed inset-0 z-50 bg-black/85 flex items-center justify-center p-6">
      <div className="max-w-sm w-full rounded-2xl border border-[var(--border-gold)] bg-[var(--surface)] overflow-hidden text-center">
        <div className="relative h-72">
          <img src={art} alt={rankUpQueue.title} className="w-full h-full object-cover object-top" />
          <div className="absolute inset-0 bg-gradient-to-t from-[var(--surface)] via-transparent to-transparent" />
        </div>
        <div className="p-6 space-y-4">
          <div className="inline-flex items-center gap-1.5 text-xs font-semibold uppercase tracking-widest text-[var(--accent)]">
            <Shield className="w-4 h-4" /> Rank Achieved
          </div>
          <h2 className="font-display text-4xl font-bold text-[var(--text-primary)] leading-none">
            Level {rankUpQueue.level}: {rankUpQueue.title}
          </h2>
          <p className="text-sm text-[var(--text-secondary)]">
            Forged through real logged effort. New themes and titles may now be unlocked in your loadout.
          </p>
          <button
            type="button"
            onClick={dismissRankUp}
            className="w-full h-11 rounded-xl bg-[var(--accent)] text-[var(--accent-on)] font-semibold text-sm"
          >
            Continue
          </button>
        </div>
      </div>
    </div>
  );
};

export const ToastStack: React.FC = () => {
  const { toasts, dismissToast } = useBeast();
  if (toasts.length === 0) return null;
  return (
    <div className="fixed top-4 right-4 z-[60] flex flex-col gap-2 max-w-xs w-full pointer-events-none">
      {toasts.map((t) => (
        <div
          key={t.id}
          className={`pointer-events-auto rounded-xl border px-4 py-3 flex items-start justify-between gap-3 bg-[var(--surface-elevated)] ${
            t.kind === 'achievement'
              ? 'border-[var(--border-gold)]'
              : t.kind === 'success'
                ? 'border-[var(--emerald)]/40'
                : 'border-[var(--border)]'
          }`}
        >
          <div className="flex items-start gap-2.5">
            {t.kind === 'achievement' && <Award className="w-4 h-4 text-[var(--accent)] shrink-0 mt-0.5" />}
            <div>
              <div className="text-xs font-semibold text-[var(--text-primary)]">{t.title}</div>
              {t.subtitle && <div className="text-[11px] text-[var(--text-secondary)] mt-0.5">{t.subtitle}</div>}
            </div>
          </div>
          <button type="button" onClick={() => dismissToast(t.id)} aria-label="Dismiss" className="text-[var(--text-tertiary)] hover:text-[var(--text-primary)]">
            <X className="w-3.5 h-3.5" />
          </button>
        </div>
      ))}
    </div>
  );
};
