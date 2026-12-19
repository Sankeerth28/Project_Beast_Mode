import type { DailyMetricLog, UserProfile } from '../types/entities';

export interface NutritionTargetRecommendation {
  bmrKcal: number;
  tdeeKcal: number;
  dailyCalorieTarget: number;
  calorieRange: [number, number];
  proteinTargetG: number;
  proteinFloorG: number;
  carbsTargetG: number;
  fatTargetG: number;
  fibreTargetG: number;
  waterTargetMl: number;
  safetyWarnings: string[];
  isEstimateOnly: boolean;
}

const ACTIVITY_MULTIPLIERS: Record<string, number> = {
  SEDENTARY: 1.2,
  LIGHT: 1.375,
  MODERATE: 1.55,
  ACTIVE: 1.725,
  VERY_ACTIVE: 1.9,
};

export function calculatePersonalizedTargets(profile: UserProfile): NutritionTargetRecommendation {
  const warnings: string[] = [];
  const weight = Math.max(35, Math.min(220, profile.currentWeightKg || 70));
  const height = Math.max(120, Math.min(230, profile.heightCm || 170));
  const age = Math.max(13, Math.min(95, profile.age || 25));

  // Mifflin-St Jeor equation using physiological BMR input (separate from gender identity)
  const base = 10 * weight + 6.25 * height - 5 * age;
  let bmr = base - 78; // Neutral midpoint when UNSPECIFIED
  if (profile.metabolicSex === 'MALE') bmr = base + 5;
  else if (profile.metabolicSex === 'FEMALE') bmr = base - 161;
  else warnings.push('Using midpoint BMR estimate because physiological sex is unspecified.');

  const mult = ACTIVITY_MULTIPLIERS[profile.activityLevel] ?? 1.45;
  const tdee = Math.round(bmr * mult);

  let delta = 0;
  const goal = profile.primaryGoal;
  const safetyBlocked =
    profile.pregnancyFlag ||
    profile.breastfeedingFlag ||
    profile.edSupportMode ||
    profile.under18Flag ||
    profile.age < 18;

  if (safetyBlocked) {
    warnings.push('Calorie deficits are paused automatically due to your active safety profile; maintenance/health-focused guidance is recommended.');
    delta = profile.pregnancyFlag || profile.breastfeedingFlag ? 250 : 0;
  } else if (goal === 'FAT_LOSS' || goal === 'CUT') {
    delta = -400;
  } else if (goal === 'BODY_RECOMPOSITION' || goal === 'LEAN_RECOMP') {
    delta = -150;
  } else if (goal === 'MUSCLE_GAIN' || goal === 'LEAN_BULK') {
    delta = 250;
  }

  let calories = Math.round((tdee + delta) / 25) * 25;
  const floor = profile.metabolicSex === 'FEMALE' ? 1400 : profile.metabolicSex === 'MALE' ? 1600 : 1500;
  if (calories < floor) {
    calories = floor;
    warnings.push(`Target clamped to a safe minimum of ${floor} kcal/day.`);
  }

  const proteinMult = goal === 'FAT_LOSS' || goal === 'CUT' ? 1.85 : goal === 'MUSCLE_GAIN' ? 1.75 : 1.7;
  const proteinTarget = Math.round(Math.max(55, Math.min(240, weight * proteinMult)));
  const proteinFloor = Math.round(Math.max(50, proteinTarget * 0.8));
  const fatTarget = Math.round(Math.max(45, (calories * 0.26) / 9));
  const carbsTarget = Math.round(Math.max(80, (calories - proteinTarget * 4 - fatTarget * 9) / 4));
  const fibreTarget = Math.round(Math.max(25, (calories / 1000) * 14));
  const waterMl = Math.round(Math.max(2200, Math.min(4500, weight * 38)));

  return {
    bmrKcal: Math.round(bmr),
    tdeeKcal: tdee,
    dailyCalorieTarget: calories,
    calorieRange: [calories - 100, calories + 100],
    proteinTargetG: proteinTarget,
    proteinFloorG: proteinFloor,
    carbsTargetG: carbsTarget,
    fatTargetG: fatTarget,
    fibreTargetG: fibreTarget,
    waterTargetMl: waterMl,
    safetyWarnings: warnings,
    isEstimateOnly: true,
  };
}

export function computeAdjustmentAdvisory(profile: UserProfile, metrics: Record<string, DailyMetricLog>): string {
  const dated = Object.values(metrics)
    .filter((m) => typeof m.weightKg === 'number' && m.weightKg > 0)
    .sort((a, b) => a.date.localeCompare(b.date));
  if (dated.length < 7) {
    return 'Log at least 7 weigh-ins across 2 weeks before adjusting calories or macros.';
  }
  const recent = dated.slice(-7);
  const older = dated.slice(-14, -7);
  if (older.length < 3) {
    return 'Keep targets steady for one more week to compare rolling 7-day averages.';
  }
  const recentAvg = recent.reduce((s, m) => s + (m.weightKg ?? 0), 0) / recent.length;
  const olderAvg = older.reduce((s, m) => s + (m.weightKg ?? 0), 0) / older.length;
  const diff = Math.round((recentAvg - olderAvg) * 100) / 100;
  if (profile.pregnancyFlag || profile.breastfeedingFlag || profile.edSupportMode) {
    return 'Focus on steady nourishment, energy, and recovery rather than weight-based target shifts.';
  }
  if (profile.primaryGoal === 'FAT_LOSS' || profile.primaryGoal === 'CUT') {
    if (diff > -0.1) return `7-day trend is flat (${diff >= 0 ? '+' : ''}${diff} kg). Consider adding 1,500 daily steps or trimming 100–150 kcal.`;
    if (diff < -0.9) return `Weight moved down quickly (${diff} kg/wk). Add +150 kcal to protect strength and muscle.`;
    return `Ideal fat-loss pace (${diff} kg/wk). Keep your targets steady.`;
  }
  if (profile.primaryGoal === 'MUSCLE_GAIN' || profile.primaryGoal === 'LEAN_BULK') {
    if (diff < 0.05) return `Weight is flat (${diff >= 0 ? '+' : ''}${diff} kg). Add +150 kcal from easy carbs/protein.`;
    if (diff > 0.6) return `Gaining quickly (+${diff} kg/wk). Trim 100 kcal to keep gains lean.`;
    return `Lean gain pace (+${diff} kg/wk). Maintain current calories and push progressive overload.`;
  }
  return `Recomp trend is stable (${diff >= 0 ? '+' : ''}${diff} kg/wk). Prioritize gym performance and protein floor.`;
}
