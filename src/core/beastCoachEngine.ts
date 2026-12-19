import type { BeastState } from '../types/entities';
import { getRankStatus } from './ascensionEngine';
import { todayIso } from './dateUtils';

export const COACH_QUICK_PROMPTS = [
  'What should I eat to close my protein gap?',
  'I only have 35 minutes today — what workout?',
  'Review my recovery and sleep readiness',
  'Am I staying inside my fitness budget?',
  'How do I build strength without burning out?',
  'Explain my current rank and next XP milestone',
];

export function generateOfflineCoachReply(query: string, state: BeastState): string {
  const q = query.toLowerCase();
  const today = todayIso();
  const todayMeals = state.mealLogs.filter((m) => m.date === today);
  const protein = Math.round(todayMeals.reduce((s, m) => s + m.proteinG, 0));
  const kcal = Math.round(todayMeals.reduce((s, m) => s + m.kcal, 0));
  const proteinGap = Math.max(0, state.profile.proteinTargetG - protein);
  const metrics = state.dailyMetrics[today];
  const month = today.slice(0, 7);
  const monthSpend = Math.round(
    state.expenses.filter((e) => e.date.startsWith(month)).reduce((s, e) => s + e.amountInr, 0)
  );
  const rank = getRankStatus(state.xpTotal, state.profile);

  // Safety screening first
  if (q.includes('starve') || q.includes('skip eating') || q.includes('purge') || q.includes('chest pain') || q.includes('faint')) {
    return 'Safety check: please pause intense exercise or extreme restriction and consult a qualified doctor or registered professional. Your body needs steady nourishment, hydration, and medical guidance when warning signs appear.';
  }

  if (q.includes('protein') || q.includes('eat') || q.includes('meal') || q.includes('diet') || q.includes('calorie')) {
    const safeChoice =
      state.profile.dietType === 'Vegan'
        ? '60g dry soya chunks (~31g protein) or roasted chana + dal'
        : state.profile.dietType === 'Veg'
          ? '60g dry soya chunks (~31g protein) or 100g paneer + 200g curd (~25g protein)'
          : '3–4 boiled eggs (~19–25g protein) or 60g dry soya chunks (~31g protein)';
    return [
      `Today you have logged ${kcal} / ${state.profile.dailyCalorieTarget} kcal and ${protein}g / ${state.profile.proteinTargetG}g protein.`,
      proteinGap > 0
        ? `Remaining protein gap: ${proteinGap}g. Budget-friendly household option aligned with your ${state.profile.dietType} preference: ${safeChoice}.`
        : 'You have already met your protein target today. Focus on hydration, fibre, and steady sleep.',
      'Note: Check your personal allergy flags inside Nutrition before trying a new food.',
    ].join('\n\n');
  }

  if (q.includes('35 min') || q.includes('busy') || q.includes('short') || q.includes('workout') || q.includes('train') || q.includes('gym')) {
    const activeProgram = state.programs.find((p) => p.id === state.profile.activeProgramId) ?? state.programs[0];
    const nextDay = activeProgram?.templates[state.workouts.length % Math.max(1, activeProgram.templates.length)];
    return [
      `Switch to Busy Mode (35 min) on ${nextDay?.title ?? 'your next session'}.`,
      'Perform 2 hard working sets (1–2 RIR) per movement instead of 3–4, keep rest at 75–90 seconds, and superset isolation movements.',
      `Total logged sessions so far: ${state.workouts.length}. Consistency beats skipping every time.`,
    ].join('\n\n');
  }

  if (q.includes('sleep') || q.includes('recover') || q.includes('tired') || q.includes('sore') || q.includes('burn out')) {
    const sleep = metrics?.sleepHours ? `${metrics.sleepHours}h logged today` : 'not logged yet today';
    const water = metrics?.waterMl ? `${(metrics.waterMl / 1000).toFixed(1)}L` : '0L';
    return [
      `Recovery snapshot: Sleep is ${sleep}, water is ${water} / ${(state.profile.waterTargetMl / 1000).toFixed(1)}L.`,
      'If soreness or fatigue is high (4–5/5), drop working sets by 30%, keep RPE/RIR conservative (2–3 RIR), and hit a brisk 15-minute walk instead of pushing to failure.',
      `Protect your ${state.profile.lightsOutTime || '10:30 PM'} lights-out window tonight.`,
    ].join('\n\n');
  }

  if (q.includes('budget') || q.includes('spend') || q.includes('money') || q.includes('cost') || q.includes('finance')) {
    const left = state.profile.monthlyFitnessBudgetInr - monthSpend;
    return [
      `Monthly fitness spend: ₹${monthSpend.toLocaleString('en-IN')} / ₹${state.profile.monthlyFitnessBudgetInr.toLocaleString('en-IN')}.`,
      left >= 0
        ? `You have ₹${left.toLocaleString('en-IN')} remaining this month. High-value protein picks (soya chunks, roasted chana, eggs, dal, toned milk) keep cost per 25g protein very low.`
        : `You are ₹${Math.abs(left).toLocaleString('en-IN')} over budget. Pause optional supplements or eating-out spend and lean on household staples this week.`,
    ].join('\n\n');
  }

  if (q.includes('rank') || q.includes('xp') || q.includes('level') || q.includes('badge')) {
    return [
      `Current rank: Level ${rank.level} — ${rank.title} (${state.xpTotal.toLocaleString('en-IN')} XP).`,
      rank.isMax
        ? 'You have reached the pinnacle rank. Keep defending your weekly discipline score.'
        : `${rank.xpToNext.toLocaleString('en-IN')} XP to reach Level ${rank.level + 1}. Completing today’s daily mission deck and logging a workout are your fastest XP gains.`,
    ].join('\n\n');
  }

  return [
    `Offline Coach snapshot (${rank.title}, Level ${rank.level}):`,
    `• Protein today: ${protein}g / ${state.profile.proteinTargetG}g (${kcal} kcal)`,
    `• Sessions logged: ${state.workouts.length} | PRs: ${state.personalRecords.length}`,
    `• Budget this month: ₹${monthSpend.toLocaleString('en-IN')} / ₹${state.profile.monthlyFitnessBudgetInr.toLocaleString('en-IN')}`,
    'Ask me about your protein gap, a 35-minute Busy Mode workout, recovery readiness, budget, or XP rank.',
  ].join('\n');
}
