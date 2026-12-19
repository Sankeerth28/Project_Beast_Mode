import type {
  AchievementDefinition,
  BeastState,
  CharacterAppearanceStyle,
  Exercise,
  MotivationStyle,
  ThemeId,
  UserProfile,
} from '../types/entities';
import { addDaysIso, daysBetweenIso, getLastNDates, todayIso } from './dateUtils';
import { computeConsistencyStreak } from './fitnessCalculators';

export interface RankInfo {
  index: number;
  level: number;
  title: string;
  subtitle: string;
  defaultMinXp: number;
  accentHex: string;
}

export const RANK_TITLES_BY_STYLE: Record<CharacterAppearanceStyle, string[]> = {
  GOD_ASCENSION: [
    'Initiate', 'Recruit', 'Warrior', 'Spartan', 'Titan',
    'Olympian', 'Ascendant', 'Demigod', 'Greek God', 'Legacy',
  ],
  GODDESS_ASCENSION: [
    'Initiate', 'Recruit', 'Warrior', 'Valkyrie', 'Titaness',
    'Olympian', 'Ascendant', 'Demigoddess', 'Greek Goddess', 'Legacy',
  ],
  NEUTRAL_WARRIOR: [
    'Initiate', 'Recruit', 'Warrior', 'Vanguard', 'Titan',
    'Olympian', 'Ascendant', 'Paragon', 'Sovereign', 'Legacy',
  ],
};

export const DEFAULT_XP_THRESHOLDS = [0, 300, 800, 1600, 2800, 4400, 6500, 9200, 12500, 16500];

export const RANK_ACCENTS = [
  '#94A3B8', '#38BDF8', '#B9F542', '#D4AF37', '#F97316',
  '#F5D87A', '#A78BFA', '#34D399', '#FFE07A', '#FFFFFF',
];

export const RANK_SUBTITLES = [
  'The first promise kept.',
  'Showing up when it counts.',
  'Strength built rep by rep.',
  'Forged through daily discipline.',
  'Heavy iron, steady mind.',
  'Consistency is your signature.',
  'Rising above every excuse.',
  'Sculpted by months of focus.',
  'Mastery of body and habit.',
  'Built to endure for life.',
];

export const THEME_OPTIONS: { id: ThemeId; name: string; unlockLevel: number; swatch: string; desc: string }[] = [
  { id: 'beast_lime', name: 'Obsidian Ascension', unlockLevel: 1, swatch: '#D4AF37', desc: 'Neutral obsidian & Spartan gold' },
  { id: 'spartan_gold', name: 'Spartan Gold', unlockLevel: 3, swatch: '#E5B94C', desc: 'Warmer forged bronze & gold' },
  { id: 'obsidian_black', name: 'Obsidian Black', unlockLevel: 4, swatch: '#E4E4E7', desc: 'Minimal monochrome slate' },
  { id: 'titan_crimson', name: 'Titan Crimson', unlockLevel: 5, swatch: '#F43F5E', desc: 'High-contrast crimson accents' },
  { id: 'olympian_blue', name: 'Olympian Blue', unlockLevel: 6, swatch: '#38BDF8', desc: 'Ice steel & sky blue highlights' },
  { id: 'emerald_ascension', name: 'Emerald Ascension', unlockLevel: 7, swatch: '#34D399', desc: 'Vibrant recovery emerald' },
  { id: 'greek_marble', name: 'Greek Marble', unlockLevel: 8, swatch: '#F0D9A0', desc: 'Sculpted temple ivory & slate' },
];

export const MOTIVATION_STYLES: { id: MotivationStyle; label: string; sample: string }[] = [
  { id: 'STOIC_SPARTAN', label: 'Stoic Spartan', sample: 'Small disciplines repeated daily build an unshakeable physique.' },
  { id: 'DISCIPLINED_COACH', label: 'Disciplined Coach', sample: 'Check the plan, log your numbers, and execute one solid set at a time.' },
  { id: 'CALM_MINIMAL', label: 'Calm Minimal', sample: 'Keep it simple today: move, fuel well, sleep on time.' },
  { id: 'ENCOURAGING', label: 'Encouraging', sample: 'Every logged meal and rep counts — you are building real momentum.' },
  { id: 'HUMOROUS', label: 'Humorous', sample: 'Future you wants bigger shoulders and a decent bedtime. Do the work.' },
  { id: 'STRICT_NO_EXCUSES', label: 'Strict / No Excuses', sample: 'Busy day? Switch to Survival Mode. Skipping is not the default.' },
];

export const UNLOCKABLE_TITLES = [
  { title: 'The Initiate', minLevel: 1 },
  { title: 'Iron Seeker', minLevel: 2 },
  { title: 'Daily Warrior', minLevel: 3 },
  { title: 'Disciplined Builder', minLevel: 4 },
  { title: 'Titan of Consistency', minLevel: 5 },
  { title: 'Olympian Contender', minLevel: 6 },
  { title: 'Ascendant Athlete', minLevel: 7 },
  { title: 'Living Statue', minLevel: 8 },
  { title: 'Mythic Discipline', minLevel: 9 },
  { title: 'Eternal Legacy', minLevel: 10 },
];

export const UNLOCKABLE_EMBLEMS = ['Shield', 'Lightning', 'Laurel', 'Trident', 'Column', 'Flame', 'Crown'];

export function getEffectiveThresholds(profile: UserProfile): number[] {
  if (profile.customXpThresholds?.length === 10) return profile.customXpThresholds;
  return DEFAULT_XP_THRESHOLDS;
}

export function getRankStatus(xpTotal: number, profile: UserProfile) {
  const thresholds = getEffectiveThresholds(profile);
  const titles = RANK_TITLES_BY_STYLE[profile.characterStyle] ?? RANK_TITLES_BY_STYLE.GOD_ASCENSION;
  let rankIndex = 0;
  for (let i = 0; i < thresholds.length; i++) {
    if (xpTotal >= thresholds[i]) rankIndex = i;
  }
  const currentMin = thresholds[rankIndex] ?? 0;
  const nextMin = thresholds[rankIndex + 1] ?? currentMin;
  const isMax = rankIndex === 9;
  const progress = isMax ? 1 : Math.max(0, Math.min(1, (xpTotal - currentMin) / Math.max(1, nextMin - currentMin)));
  return {
    index: rankIndex,
    level: rankIndex + 1,
    title: titles[rankIndex],
    subtitle: RANK_SUBTITLES[rankIndex],
    accentHex: RANK_ACCENTS[rankIndex],
    xpTotal,
    currentMinXp: currentMin,
    nextMinXp: isMax ? currentMin : nextMin,
    xpToNext: isMax ? 0 : Math.max(0, nextMin - xpTotal),
    progress,
    isMax,
  };
}

export function getMotivationQuote(style: MotivationStyle, daySeed = todayIso()): { quote: string; author: string } {
  const bank: Record<MotivationStyle, { quote: string; author: string }[]> = {
    STOIC_SPARTAN: [
      { quote: 'We are what we repeatedly do. Excellence is not an act, but a habit.', author: 'Aristotle (paraphrased)' },
      { quote: 'No one is worthy of the name of athlete who skips the basics when tired.', author: 'Ascension Creed' },
      { quote: 'Control the effort, respect the recovery, and let time carve the result.', author: 'Spartan Principle' },
    ],
    DISCIPLINED_COACH: [
      { quote: 'Win the session you have today, not the perfect session you imagined.', author: 'Coach Notes' },
      { quote: 'Log the set, hit your protein floor, protect seven hours of sleep.', author: 'Daily Standard' },
      { quote: 'Consistency beats intensity every single quarter.', author: 'Training Rule' },
    ],
    CALM_MINIMAL: [
      { quote: 'Move with intention. Eat real food. Rest deeply.', author: 'Simple Protocol' },
      { quote: 'Progress grows quietly from ordinary days done well.', author: 'Quiet Focus' },
      { quote: 'One steady step today keeps the path open tomorrow.', author: 'Daily Rhythm' },
    ],
    ENCOURAGING: [
      { quote: 'You do not need perfection — just one honest checkmark today.', author: 'Your Future Self' },
      { quote: 'Every rep you log is proof that you kept your word.', author: 'Momentum Note' },
      { quote: 'Hard days count double for building self-trust.', author: 'Ascension Support' },
    ],
    HUMOROUS: [
      { quote: 'The iron does not care about your unread Slack messages.', author: 'Gym Wisdom' },
      { quote: 'Soya chunks: humble, affordable, surprisingly undefeated.', author: 'Kitchen Lore' },
      { quote: 'Go to bed early so your muscles can actually read the memo.', author: 'Recovery Desk' },
    ],
    STRICT_NO_EXCUSES: [
      { quote: 'Short on time? Run Busy Mode. Thirty-five minutes beats zero.', author: 'Non-Negotiable' },
      { quote: 'Motivation visits occasionally. Standards live here.', author: 'Ascension Code' },
      { quote: 'Execute first. Evaluate later.', author: 'Iron Rule' },
    ],
  };
  const list = bank[style] ?? bank.STOIC_SPARTAN;
  const num = daySeed.split('').reduce((a, c) => a + c.charCodeAt(0), 0);
  return list[num % list.length];
}

export interface CharacterAttribute {
  id: string;
  label: string;
  value: number; // 0-100
  detail: string;
  color: string;
}

export function computeCharacterAttributes(state: BeastState): CharacterAttribute[] {
  const last14 = getLastNDates(14);
  const last14Set = new Set(last14);
  const recentWorkouts = state.workouts.filter((w) => last14Set.has(w.date));
  const target14 = Math.max(4, state.profile.trainingDaysPerWeek * 2);
  const strength = Math.min(100, Math.round((recentWorkouts.length / target14) * 65 + Math.min(35, state.personalRecords.length * 4)));

  let proteinDays = 0;
  let totalSleep = 0;
  let sleepCount = 0;
  let stepDays = 0;
  let waterDays = 0;
  for (const d of last14) {
    const p = state.mealLogs.filter((m) => m.date === d).reduce((s, m) => s + m.proteinG, 0);
    if (p >= state.profile.proteinFloorG) proteinDays++;
    const m = state.dailyMetrics[d];
    if (m?.sleepHours && m.sleepHours > 0) {
      totalSleep += m.sleepHours;
      sleepCount++;
    }
    if ((m?.steps ?? 0) >= state.profile.stepTarget * 0.75) stepDays++;
    if ((m?.waterMl ?? 0) >= state.profile.waterTargetMl * 0.8) waterDays++;
  }
  const nutrition = Math.min(100, Math.round((proteinDays / 14) * 100));
  const avgSleep = sleepCount > 0 ? totalSleep / sleepCount : 0;
  const recovery = Math.min(100, Math.round((Math.min(1, avgSleep / 7.5) * 60) + (waterDays / 14) * 40));
  const endurance = Math.min(100, Math.round((stepDays / 14) * 70 + Math.min(30, state.cultAttendance.length * 5)));

  const streak = computeConsistencyStreak({
    workouts: state.workouts,
    cultDates: state.cultAttendance.map((c) => c.date),
    dailyMetrics: state.dailyMetrics,
    targetDaysPerWeek: state.profile.trainingDaysPerWeek,
  });
  const activeHabitIds = state.habits.filter((h) => h.isActive).map((h) => h.id);
  let hDone = 0;
  let hTotal = 0;
  for (const d of last14) {
    for (const hid of activeHabitIds) {
      hTotal++;
      if (state.habitLogs[d]?.[hid]) hDone++;
    }
  }
  const discipline = Math.min(100, Math.round((hTotal > 0 ? (hDone / hTotal) * 75 : 0) + Math.min(25, streak * 2)));

  const month = todayIso().slice(0, 7);
  const spent = state.expenses.filter((e) => e.date.startsWith(month)).reduce((s, e) => s + e.amountInr, 0);
  const budget = Math.max(1, state.profile.monthlyFitnessBudgetInr);
  const wealth = spent <= budget ? Math.min(100, 70 + Math.round((1 - spent / budget) * 30)) : Math.max(25, Math.round((budget / spent) * 70));

  return [
    { id: 'str', label: 'Strength', value: strength, detail: `${recentWorkouts.length} sessions / 14d`, color: '#D4AF37' },
    { id: 'nut', label: 'Nutrition', value: nutrition, detail: `${proteinDays}/14 protein days`, color: '#B9F542' },
    { id: 'rec', label: 'Recovery', value: recovery, detail: avgSleep > 0 ? `${avgSleep.toFixed(1)}h avg sleep` : 'Log sleep to calibrate', color: '#34D399' },
    { id: 'end', label: 'Endurance', value: endurance, detail: `${stepDays}/14 step days`, color: '#38BDF8' },
    { id: 'dis', label: 'Discipline', value: discipline, detail: `${streak}-day streak`, color: '#A78BFA' },
    { id: 'wlt', label: 'Wealth', value: wealth, detail: `₹${Math.round(spent)} / ₹${budget}`, color: '#F5D87A' },
  ];
}

export interface DailyMission {
  id: string;
  title: string;
  subtitle: string;
  xpReward: number;
  completed: boolean;
  route: 'TRAIN' | 'NUTRITION' | 'HABITS' | 'RECOVERY' | 'PROGRESS';
}

export function evaluateDailyMissions(state: BeastState, date = todayIso()): DailyMission[] {
  const hasWorkout = state.workouts.some((w) => w.date === date) || state.cultAttendance.some((c) => c.date === date);
  const protein = state.mealLogs.filter((m) => m.date === date).reduce((s, m) => s + m.proteinG, 0);
  const metrics = state.dailyMetrics[date];
  const water = metrics?.waterMl ?? 0;
  const steps = metrics?.steps ?? 0;
  const activeHabits = state.habits.filter((h) => h.isActive);
  const habitsDone = activeHabits.filter((h) => state.habitLogs[date]?.[h.id]).length;
  const overrides = state.briefings[date]?.missionOverrides ?? {};

  return [
    {
      id: 'm_train',
      title: 'Complete Training or Active Recovery',
      subtitle: hasWorkout ? 'Session logged today' : 'Run Beast, Busy, or Survival Mode',
      xpReward: 120,
      completed: hasWorkout || !!overrides.m_train,
      route: 'TRAIN',
    },
    {
      id: 'm_protein',
      title: `Hit ${state.profile.proteinFloorG}g+ Protein Floor`,
      subtitle: `${Math.round(protein)}g / ${state.profile.proteinFloorG}g logged`,
      xpReward: 60,
      completed: protein >= state.profile.proteinFloorG || !!overrides.m_protein,
      route: 'NUTRITION',
    },
    {
      id: 'm_water',
      title: `Hydrate ${(state.profile.waterTargetMl / 1000).toFixed(1)}L`,
      subtitle: `${(water / 1000).toFixed(1)}L / ${(state.profile.waterTargetMl / 1000).toFixed(1)}L`,
      xpReward: 30,
      completed: water >= state.profile.waterTargetMl || !!overrides.m_water,
      route: 'RECOVERY',
    },
    {
      id: 'm_steps',
      title: `Walk ${state.profile.stepTarget.toLocaleString('en-IN')} Steps`,
      subtitle: `${steps.toLocaleString('en-IN')} / ${state.profile.stepTarget.toLocaleString('en-IN')}`,
      xpReward: 40,
      completed: steps >= state.profile.stepTarget || !!overrides.m_steps,
      route: 'PROGRESS',
    },
    {
      id: 'm_habits',
      title: 'Check 6+ Daily Habits',
      subtitle: `${habitsDone} / ${activeHabits.length} completed`,
      xpReward: 40,
      completed: habitsDone >= Math.min(6, activeHabits.length) || !!overrides.m_habits,
      route: 'HABITS',
    },
  ];
}

export function evaluateAchievements(state: BeastState, definitions: AchievementDefinition[]): string[] {
  const toUnlock: string[] = [];
  const totalWorkouts = state.workouts.length;
  const totalPrs = state.personalRecords.length;
  const totalVolume = state.workouts.reduce((s, w) => s + w.totalVolumeKg, 0);
  const totalCult = state.cultAttendance.length;
  const streak = computeConsistencyStreak({
    workouts: state.workouts,
    cultDates: state.cultAttendance.map((c) => c.date),
    dailyMetrics: state.dailyMetrics,
    targetDaysPerWeek: state.profile.trainingDaysPerWeek,
  });
  const datesWithLogs = new Set(state.mealLogs.map((m) => m.date));
  const proteinDays = [...datesWithLogs].filter(
    (d) => state.mealLogs.filter((m) => m.date === d).reduce((s, m) => s + m.proteinG, 0) >= state.profile.proteinFloorG
  ).length;
  const sleepDays7h = Object.values(state.dailyMetrics).filter((m) => (m.sleepHours ?? 0) >= 7).length;
  const waterDaysHit = Object.values(state.dailyMetrics).filter((m) => m.waterMl >= state.profile.waterTargetMl).length;
  const weightEntries = Object.values(state.dailyMetrics).filter((m) => typeof m.weightKg === 'number' && m.weightKg > 0).length;
  const rank = getRankStatus(state.xpTotal, state.profile);
  const journalCount = state.journalEntries.length;
  const month = todayIso().slice(0, 7);
  const monthSpend = state.expenses.filter((e) => e.date.startsWith(month)).reduce((s, e) => s + e.amountInr, 0);
  const gymBagAllChecked = state.gymBag.length > 0 && state.gymBag.every((g) => g.checked);
  const cultDistinctFormats = new Set(state.cultAttendance.map((c) => c.sessionType)).size;
  const cultDuration = state.cultAttendance.reduce((s, c) => s + c.durationMin, 0);

  const check = (id: string, ok: boolean) => {
    if (ok && !state.unlockedAchievements[id]) toUnlock.push(id);
  };

  for (const def of definitions) {
    switch (def.id) {
      case 'first_workout': check(def.id, totalWorkouts >= 1); break;
      case 'workouts_5': check(def.id, totalWorkouts >= 5); break;
      case 'workouts_15': check(def.id, totalWorkouts >= 15); break;
      case 'workouts_30': check(def.id, totalWorkouts >= 30); break;
      case 'workouts_75': check(def.id, totalWorkouts >= 75); break;
      case 'workouts_150': check(def.id, totalWorkouts >= 150); break;
      case 'first_pr': check(def.id, totalPrs >= 1); break;
      case 'prs_10': check(def.id, totalPrs >= 10); break;
      case 'volume_10k': check(def.id, totalVolume >= 10000); break;
      case 'volume_50k': check(def.id, totalVolume >= 50000); break;
      case 'volume_100k': check(def.id, totalVolume >= 100000); break;
      case 'first_protein_day': check(def.id, proteinDays >= 1); break;
      case 'protein_7': check(def.id, proteinDays >= 7); break;
      case 'protein_30': check(def.id, proteinDays >= 30); break;
      case 'meals_logged_10': check(def.id, state.mealLogs.length >= 10); break;
      case 'recipes_created': check(def.id, state.recipes.length >= 4); break;
      case 'streak_3': check(def.id, streak >= 3); break;
      case 'streak_7': check(def.id, streak >= 7); break;
      case 'streak_14': check(def.id, streak >= 14); break;
      case 'streak_30': check(def.id, streak >= 30); break;
      case 'sleep_7_days': check(def.id, sleepDays7h >= 7); break;
      case 'water_7_days': check(def.id, waterDaysHit >= 7); break;
      case 'weight_10_logs': check(def.id, weightEntries >= 10); break;
      case 'budget_keeper': check(def.id, state.expenses.length >= 1 && monthSpend <= state.profile.monthlyFitnessBudgetInr); break;
      case 'zero_impulse': check(def.id, state.expenses.length >= 3 && state.expenses.every((e) => e.isPlanned)); break;
      case 'first_journal': check(def.id, journalCount >= 1); break;
      case 'rank_warrior': check(def.id, rank.level >= 3); break;
      case 'rank_titan': check(def.id, rank.level >= 5); break;
      case 'rank_olympian': check(def.id, rank.level >= 6); break;
      case 'cult_first_visit': check(def.id, totalCult >= 1); break;
      case 'cult_10_visits': check(def.id, totalCult >= 10); break;
      case 'cult_25_visits': check(def.id, totalCult >= 25); break;
      case 'cult_explorer': check(def.id, cultDistinctFormats >= 3); break;
      case 'cult_10_hours': check(def.id, cultDuration >= 600); break;
      case 'gym_bag_ready': check(def.id, gymBagAllChecked); break;
      default: break;
    }
  }
  return toUnlock;
}

export const CANONICAL_MUSCLES = [
  'Upper Chest', 'Mid/Lower Chest', 'Lats', 'Upper Back', 'Rear Delts',
  'Front Delts', 'Side Delts', 'Biceps', 'Triceps', 'Forearms',
  'Quads', 'Hamstrings', 'Glutes', 'Calves', 'Abs', 'Lower Back',
] as const;

export type CanonicalMuscle = (typeof CANONICAL_MUSCLES)[number];

export interface MuscleVolumeStatus {
  muscle: CanonicalMuscle;
  effectiveSets: number;
  directSets: number;
  secondarySets: number;
  status: 'Low' | 'Maintenance' | 'Optimal' | 'High';
  side: 'FRONT' | 'BACK' | 'BOTH';
}

const MUSCLE_SYNONYMS: Record<string, CanonicalMuscle> = {
  'upper chest': 'Upper Chest',
  chest: 'Mid/Lower Chest',
  'mid chest': 'Mid/Lower Chest',
  'lower chest': 'Mid/Lower Chest',
  lats: 'Lats',
  back: 'Lats',
  'upper back': 'Upper Back',
  traps: 'Upper Back',
  'rear delts': 'Rear Delts',
  'front delts': 'Front Delts',
  'side delts': 'Side Delts',
  shoulders: 'Side Delts',
  biceps: 'Biceps',
  brachialis: 'Biceps',
  triceps: 'Triceps',
  arms: 'Biceps',
  forearms: 'Forearms',
  grip: 'Forearms',
  quads: 'Quads',
  legs: 'Quads',
  hamstrings: 'Hamstrings',
  glutes: 'Glutes',
  calves: 'Calves',
  abs: 'Abs',
  core: 'Abs',
  obliques: 'Abs',
  'lower back': 'Lower Back',
  'lumbar stabilizers': 'Lower Back',
  'full body': 'Quads',
};

function mapMuscleText(text: string): CanonicalMuscle[] {
  const tokens = text.toLowerCase().split(/[,/&]+/).map((t) => t.trim()).filter(Boolean);
  const out = new Set<CanonicalMuscle>();
  for (const tok of tokens) {
    if (MUSCLE_SYNONYMS[tok]) {
      out.add(MUSCLE_SYNONYMS[tok]);
      continue;
    }
    for (const [key, val] of Object.entries(MUSCLE_SYNONYMS)) {
      if (tok.includes(key)) out.add(val);
    }
  }
  return [...out];
}

export function computeMuscleDevelopmentMap(state: BeastState, windowDays = 7): MuscleVolumeStatus[] {
  const end = todayIso();
  const start = addDaysIso(end, -(windowDays - 1));
  const exMap = new Map<string, Exercise>(state.exercises.map((e) => [e.id, e]));
  const direct: Record<string, number> = {};
  const secondary: Record<string, number> = {};

  for (const session of state.workouts) {
    if (session.date < start || session.date > end) continue;
    for (const s of session.sets) {
      if (!s.completed || s.isWarmup) continue;
      const ex = exMap.get(s.exerciseId);
      if (!ex) continue;
      for (const m of mapMuscleText(ex.primaryMuscle)) {
        direct[m] = (direct[m] ?? 0) + 1;
      }
      for (const m of mapMuscleText(ex.secondaryMuscles)) {
        secondary[m] = (secondary[m] ?? 0) + 0.5;
      }
    }
  }

  const backMuscles = new Set<CanonicalMuscle>(['Lats', 'Upper Back', 'Rear Delts', 'Hamstrings', 'Glutes', 'Calves', 'Lower Back']);

  return CANONICAL_MUSCLES.map((muscle) => {
    const d = direct[muscle] ?? 0;
    const sec = secondary[muscle] ?? 0;
    const eff = Math.round((d + sec) * 10) / 10;
    const status: MuscleVolumeStatus['status'] =
      eff >= 16 ? 'High' : eff >= 8 ? 'Optimal' : eff >= 3 ? 'Maintenance' : 'Low';
    const side: MuscleVolumeStatus['side'] =
      muscle === 'Side Delts' || muscle === 'Forearms' || muscle === 'Triceps'
        ? 'BOTH'
        : backMuscles.has(muscle)
          ? 'BACK'
          : 'FRONT';
    return { muscle, effectiveSets: eff, directSets: d, secondarySets: sec, status, side };
  });
}

export function detectComebackProtocol(state: BeastState): { needsComeback: boolean; daysSinceLast: number; plan: string[] } {
  const sortedDates = state.workouts.map((w) => w.date).sort();
  if (sortedDates.length === 0) {
    return {
      needsComeback: false,
      daysSinceLast: 0,
      plan: ['Start with a calm 30-min full-body session to establish baseline weights.'],
    };
  }
  const last = sortedDates[sortedDates.length - 1];
  const gap = daysBetweenIso(last, todayIso());
  if (gap >= 5) {
    return {
      needsComeback: true,
      daysSinceLast: gap,
      plan: [
        `Day 1: Full-body re-entry at 75–80% of previous working weights (2–3 RIR).`,
        `Day 2: Hydration (3L), 7,000 steps, and hitting your ${state.profile.proteinFloorG}g protein floor.`,
        `Day 3: Resume your normal split with crisp technique — no punishment cardio.`,
      ],
    };
  }
  return {
    needsComeback: false,
    daysSinceLast: gap,
    plan: ['You are active and on track. Keep stacking consistent sessions.'],
  };
}

export function computeWrappedRecap(state: BeastState, period: 'MONTHLY' | 'YEARLY' | 'ALL_TIME') {
  const today = todayIso();
  const prefix = period === 'MONTHLY' ? today.slice(0, 7) : period === 'YEARLY' ? today.slice(0, 4) : '';
  const workouts = state.workouts.filter((w) => !prefix || w.date.startsWith(prefix));
  const totalVolumeKg = Math.round(workouts.reduce((s, w) => s + w.totalVolumeKg, 0));
  const totalMinutes = workouts.reduce((s, w) => s + w.durationMinutes, 0);
  const totalSets = workouts.reduce((s, w) => s + w.workingSets, 0);
  const prs = state.personalRecords.filter((p) => !prefix || p.date.startsWith(prefix)).length;
  const cultVisits = state.cultAttendance.filter((c) => !prefix || c.date.startsWith(prefix)).length;
  const meals = state.mealLogs.filter((m) => !prefix || m.date.startsWith(prefix));
  const totalProtein = Math.round(meals.reduce((s, m) => s + m.proteinG, 0));
  const exCounts: Record<string, number> = {};
  for (const w of workouts) {
    for (const s of w.sets) {
      if (!s.isWarmup && s.completed) {
        exCounts[s.exerciseName] = (exCounts[s.exerciseName] ?? 0) + 1;
      }
    }
  }
  const topExercise = Object.entries(exCounts).sort((a, b) => b[1] - a[1])[0]?.[0] ?? '—';
  return {
    periodLabel: period === 'MONTHLY' ? today.slice(0, 7) : period === 'YEARLY' ? today.slice(0, 4) : 'All Time',
    workoutsCount: workouts.length,
    totalVolumeKg,
    totalMinutes,
    totalSets,
    prs,
    cultVisits,
    totalProtein,
    topExercise,
    xpTotal: state.xpTotal,
    rank: getRankStatus(state.xpTotal, state.profile).title,
  };
}
