import type { DailyMetricLog, HabitLog, UserProfile, WorkoutSession } from '../types/entities';
import { addDaysIso, todayIso } from './dateUtils';

export function computeConsistencyStreak(params: {
  workouts: WorkoutSession[];
  cultDates: string[];
  dailyMetrics: Record<string, DailyMetricLog>;
  targetDaysPerWeek: number;
}): number {
  const activeDates = new Set<string>();
  for (const w of params.workouts) activeDates.add(w.date);
  for (const d of params.cultDates) activeDates.add(d);
  for (const [date, m] of Object.entries(params.dailyMetrics)) {
    if (m.steps >= 6000) activeDates.add(date);
  }
  // Protect planned rest days by allowing up to (7 - targetDaysPerWeek) gap days per 7-day rolling window
  const maxRestGap = Math.max(1, 7 - Math.max(2, Math.min(6, params.targetDaysPerWeek)));
  const end = todayIso();
  let streak = 0;
  let consecutiveRest = 0;
  for (let i = 0; i < 180; i++) {
    const date = addDaysIso(end, -i);
    if (activeDates.has(date)) {
      streak++;
      consecutiveRest = 0;
    } else if (i === 0) {
      // Today hasn't ended yet; don't break streak
      continue;
    } else {
      consecutiveRest++;
      if (consecutiveRest > maxRestGap) break;
    }
  }
  return streak;
}

export function computeWeeklyDisciplineScore(params: {
  profile: UserProfile;
  weekDates: string[];
  workouts: WorkoutSession[];
  habitLogs: Record<string, Record<string, boolean>>;
  activeHabitIds: string[];
  proteinByDate: Record<string, number>;
  dailyMetrics: Record<string, DailyMetricLog>;
}): { score: number; breakdown: { workouts: number; habits: number; protein: number; sleep: number } } {
  const { profile, weekDates, workouts, habitLogs, activeHabitIds, proteinByDate, dailyMetrics } = params;
  const weekSet = new Set(weekDates);
  const weekWorkouts = workouts.filter((w) => weekSet.has(w.date)).length;
  const workoutScore = Math.min(1, weekWorkouts / Math.max(1, profile.trainingDaysPerWeek)) * 35;

  let habitTotal = 0;
  let habitDone = 0;
  for (const date of weekDates) {
    const dayLogs = habitLogs[date] ?? {};
    for (const hid of activeHabitIds) {
      habitTotal++;
      if (dayLogs[hid]) habitDone++;
    }
  }
  const habitScore = habitTotal > 0 ? (habitDone / habitTotal) * 25 : 0;

  let proteinHits = 0;
  for (const date of weekDates) {
    if ((proteinByDate[date] ?? 0) >= profile.proteinFloorG) proteinHits++;
  }
  const proteinScore = (proteinHits / 7) * 25;

  let sleepSum = 0;
  let sleepCount = 0;
  for (const date of weekDates) {
    const s = dailyMetrics[date]?.sleepHours;
    if (typeof s === 'number' && s > 0) {
      sleepSum += s;
      sleepCount++;
    }
  }
  const avgSleep = sleepCount > 0 ? sleepSum / sleepCount : 0;
  const sleepScore = sleepCount > 0 ? Math.min(1, avgSleep / Math.max(6, profile.sleepTargetHrs)) * 15 : 0;

  const score = Math.round(workoutScore + habitScore + proteinScore + sleepScore);
  return {
    score,
    breakdown: {
      workouts: Math.round(workoutScore),
      habits: Math.round(habitScore),
      protein: Math.round(proteinScore),
      sleep: Math.round(sleepScore),
    },
  };
}

export type _UnusedHabitLog = HabitLog;
