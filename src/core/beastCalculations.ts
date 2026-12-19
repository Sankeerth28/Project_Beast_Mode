import type {
  DailyMetricLog,
  Exercise,
  FinanceExpense,
  FoodItem,
  LoggedSet,
  UserProfile,
  WorkoutSession,
} from '../types/entities';
import { addDaysIso, todayIso } from './dateUtils';

export function epley1Rm(weightKg: number, reps: number): number {
  if (weightKg <= 0 || reps <= 0) return 0;
  if (reps === 1) return Math.round(weightKg * 10) / 10;
  return Math.round(weightKg * (1 + reps / 30) * 10) / 10;
}

export function effectiveLoadKg(weightKg: number, loadType: Exercise['loadType']): number {
  if (loadType === 'DUMBBELL_PER_HAND') return weightKg * 2;
  return weightKg;
}

export function setVolumeKg(set: Pick<LoggedSet, 'weightKg' | 'reps' | 'loadType' | 'isWarmup'>): number {
  if (set.isWarmup || set.reps <= 0 || set.weightKg <= 0) return 0;
  return Math.round(effectiveLoadKg(set.weightKg, set.loadType) * set.reps * 10) / 10;
}

export function sessionVolumeKg(sets: LoggedSet[]): number {
  return Math.round(sets.reduce((sum, s) => sum + (s.completed ? setVolumeKg(s) : 0), 0));
}

export function evaluateOverloadHint(
  exerciseSets: LoggedSet[],
  targetRepRange: string,
  loadType: Exercise['loadType']
): string {
  const working = exerciseSets.filter((s) => !s.isWarmup && s.completed && s.reps > 0);
  if (working.length === 0) return 'Log your first working set to establish a baseline.';
  const parts = targetRepRange.split('-').map((p) => Number(p.replace(/[^0-9]/g, '')));
  const upperRep = parts.length === 2 ? parts[1] : parts[0] || 10;
  const hitTopAll = working.every((s) => s.reps >= upperRep && s.rir <= 2);
  const topWeight = Math.max(...working.map((s) => s.weightKg));
  if (hitTopAll) {
    const step = loadType === 'DUMBBELL_PER_HAND' ? 2 : loadType === 'BARBELL_TOTAL' ? 2.5 : 2.5;
    return `Ready to progress: add +${step} kg next session and aim for clean form.`;
  }
  const avgReps = working.reduce((sum, s) => sum + s.reps, 0) / working.length;
  if (avgReps < upperRep) {
    return `Stay at ${topWeight} kg and build toward ${upperRep} reps per set with 1–2 RIR.`;
  }
  return 'Solid work — repeat load once more or refine tempo before increasing weight.';
}

export function computeBmi(weightKg: number, heightCm: number): { value: number; label: string; disclaimer: string } {
  if (weightKg <= 0 || heightCm <= 0) {
    return { value: 0, label: '—', disclaimer: 'Enter height and weight.' };
  }
  const hM = heightCm / 100;
  const value = Math.round((weightKg / (hM * hM)) * 10) / 10;
  let label = 'Normal range';
  if (value < 18.5) label = 'Underweight';
  else if (value < 23) label = 'Healthy (Asian ref)';
  else if (value < 25) label = 'Moderate (Asian ref)';
  else if (value < 30) label = 'Elevated';
  else label = 'High';
  return {
    value,
    label,
    disclaimer: 'BMI does not separate muscle mass from fat mass; pair with waist and strength trends.',
  };
}

export function computeAnthropometry(log?: DailyMetricLog, heightCm?: number) {
  const whr = log?.waistCm && log?.hipsCm ? Math.round((log.waistCm / log.hipsCm) * 100) / 100 : null;
  const wthr = log?.waistCm && heightCm ? Math.round((log.waistCm / heightCm) * 100) / 100 : null;
  const swr = log?.shouldersCm && log?.waistCm ? Math.round((log.shouldersCm / log.waistCm) * 100) / 100 : null;
  return { whr, wthr, swr };
}

export function computeRollingWeightAverage(
  dailyMetrics: Record<string, DailyMetricLog>,
  days = 14
): { date: string; weight: number | null; avg7d: number | null }[] {
  const end = todayIso();
  const points: { date: string; weight: number | null; avg7d: number | null }[] = [];
  for (let i = days - 1; i >= 0; i--) {
    const date = addDaysIso(end, -i);
    const weight = dailyMetrics[date]?.weightKg ?? null;
    const windowWeights: number[] = [];
    for (let j = 0; j < 7; j++) {
      const wd = addDaysIso(date, -j);
      const w = dailyMetrics[wd]?.weightKg;
      if (typeof w === 'number' && w > 0) windowWeights.push(w);
    }
    const avg7d =
      windowWeights.length > 0
        ? Math.round((windowWeights.reduce((a, b) => a + b, 0) / windowWeights.length) * 10) / 10
        : null;
    points.push({ date, weight, avg7d });
  }
  return points;
}

export function calculateFoodMacros(food: FoodItem, gramsInput: number, inputState: 'RAW' | 'COOKED' = food.state === 'COOKED' ? 'COOKED' : 'RAW') {
  let effectiveGrams = gramsInput;
  if (food.state === 'RAW' && inputState === 'COOKED' && food.cookedYieldMultiplier > 1) {
    effectiveGrams = gramsInput / food.cookedYieldMultiplier;
  } else if (food.state === 'COOKED' && inputState === 'RAW' && food.cookedYieldMultiplier > 1) {
    effectiveGrams = gramsInput * food.cookedYieldMultiplier;
  }
  const factor = Math.max(0, effectiveGrams) / 100;
  return {
    effectiveGrams: Math.round(gramsInput * 10) / 10,
    kcal: Math.round(food.kcalPer100g * factor),
    proteinG: Math.round(food.proteinPer100g * factor * 10) / 10,
    carbsG: Math.round(food.carbsPer100g * factor * 10) / 10,
    fatG: Math.round(food.fatPer100g * factor * 10) / 10,
    fibreG: Math.round(food.fibrePer100g * factor * 10) / 10,
    estCostInr: Math.round(food.estCostPer100gInr * factor * 10) / 10,
  };
}

export function proteinAffordability(food: FoodItem) {
  const proteinPer100g = food.proteinPer100g;
  if (proteinPer100g <= 0) {
    return { costPerGramInr: 0, costPer25gInr: 0, monthlyCostFor25gDailyInr: 0, gramsFor25gProtein: 0 };
  }
  const costPerGramInr = food.estCostPer100gInr / proteinPer100g;
  const costPer25gInr = costPerGramInr * 25;
  const gramsFor25gProtein = (25 / proteinPer100g) * 100;
  return {
    costPerGramInr: Math.round(costPerGramInr * 100) / 100,
    costPer25gInr: Math.round(costPer25gInr * 10) / 10,
    monthlyCostFor25gDailyInr: Math.round(costPer25gInr * 30),
    gramsFor25gProtein: Math.round(gramsFor25gProtein),
  };
}

export function computeDisposableIncome(profile: UserProfile) {
  const fixed = profile.monthlyRentInr + profile.monthlyBillsInr + profile.monthlySavingsGoalInr;
  return Math.max(0, profile.monthlySalaryInr - fixed);
}

export function summarizeMonthlySpend(expenses: FinanceExpense[], monthPrefix: string) {
  const filtered = expenses.filter((e) => e.date.startsWith(monthPrefix));
  const total = filtered.reduce((s, e) => s + e.amountInr, 0);
  const byCategory: Record<string, number> = {};
  for (const e of filtered) {
    byCategory[e.category] = (byCategory[e.category] ?? 0) + e.amountInr;
  }
  return { total: Math.round(total), byCategory, count: filtered.length };
}

export function buildWeeklyReview(params: {
  workouts: WorkoutSession[];
  proteinDaysHit: number;
  habitScorePct: number;
  avgSleep: number;
  avgSteps: number;
  disciplineScore: number;
  targetDays: number;
}): { headline: string; recommendations: string[] } {
  const { workouts, proteinDaysHit, habitScorePct, avgSleep, avgSteps, disciplineScore, targetDays } = params;
  const recommendations: string[] = [];
  if (workouts.length < targetDays) {
    recommendations.push(`Schedule ${targetDays - workouts.length} more session(s) or switch to Busy Mode (35 min) to protect consistency.`);
  } else {
    recommendations.push('Training frequency target met — prioritize crisp technique and small load progressions.');
  }
  if (proteinDaysHit < 5) {
    recommendations.push('Anchor every dinner with a low-effort protein booster (eggs, soya chunks, curd, or paneer).');
  }
  if (avgSleep > 0 && avgSleep < 7) {
    recommendations.push('Average sleep dipped under 7 hours — protect your lights-out window before adding training volume.');
  }
  if (avgSteps > 0 && avgSteps < 6000) {
    recommendations.push('Add a 12-minute walk after lunch or dinner to lift daily steps without extra gym fatigue.');
  }
  if (habitScorePct < 70) {
    recommendations.push('Focus on your top 3 keystone habits next week instead of chasing perfection.');
  }
  const headline =
    disciplineScore >= 85
      ? 'Exceptional week — momentum is compounding.'
      : disciplineScore >= 65
        ? 'Solid foundation — trim one friction point to level up.'
        : 'Reset calmly — small daily wins rebuild the streak.';
  return { headline, recommendations };
}
