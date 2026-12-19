import type { CultAttendanceLog, CultClassPlan, CultMembership } from '../types/entities';
import { addDaysIso, daysBetweenIso, todayIso } from './dateUtils';

export function computeMembershipMetrics(membership: CultMembership, attendance: CultAttendanceLog[]) {
  const today = todayIso();
  const daysRemaining = Math.max(0, daysBetweenIso(today, membership.endDate));
  const totalDays = Math.max(1, daysBetweenIso(membership.startDate, membership.endDate));
  const elapsedDays = Math.max(1, Math.min(totalDays, daysBetweenIso(membership.startDate, today)));
  const visits = attendance.length;
  const costPerVisit = visits > 0 ? Math.round(membership.totalCostInr / visits) : membership.totalCostInr;
  const monthlyEquivalent = Math.round((membership.totalCostInr / totalDays) * 30);
  const progressPct = Math.round((elapsedDays / totalDays) * 100);
  const status = membership.isFrozen ? 'Frozen' : daysRemaining === 0 ? 'Expired' : daysRemaining <= 30 ? 'Expiring Soon' : 'Active';
  const expectedVisits = Math.max(1, Math.round((elapsedDays / 7) * 3));
  const roiLabel = visits >= expectedVisits ? 'Strong Value' : visits >= expectedVisits * 0.6 ? 'On Track' : 'Underutilized';
  return {
    daysRemaining,
    totalDays,
    elapsedDays,
    progressPct,
    visits,
    costPerVisit,
    monthlyEquivalent,
    status,
    roiLabel,
  };
}

export function buildAttendanceWeeklySeries(attendance: CultAttendanceLog[], weeks = 8) {
  const end = todayIso();
  const result: { label: string; visits: number; minutes: number }[] = [];
  for (let w = weeks - 1; w >= 0; w--) {
    const weekEnd = addDaysIso(end, -w * 7);
    const weekStart = addDaysIso(weekEnd, -6);
    const matches = attendance.filter((a) => a.date >= weekStart && a.date <= weekEnd);
    result.push({
      label: w === 0 ? 'This wk' : `-${w}w`,
      visits: matches.length,
      minutes: matches.reduce((s, m) => s + m.durationMin, 0),
    });
  }
  return result;
}

export function buildAttendanceHeatmap(attendance: CultAttendanceLog[], weeks = 16) {
  const counts: Record<string, number> = {};
  for (const a of attendance) counts[a.date] = (counts[a.date] ?? 0) + 1;
  const end = todayIso();
  const totalDays = weeks * 7;
  const grid: { date: string; count: number }[] = [];
  for (let i = totalDays - 1; i >= 0; i--) {
    const date = addDaysIso(end, -i);
    grid.push({ date, count: counts[date] ?? 0 });
  }
  return grid;
}

export function assessClassRecoveryConflict(
  plan: CultClassPlan,
  recentHighIntensityDates: string[]
): { level: 'OK' | 'CAUTION'; message: string } {
  if (plan.intensity === 'High') {
    const prev = addDaysIso(plan.date, -1);
    if (recentHighIntensityDates.includes(prev) || recentHighIntensityDates.includes(plan.date)) {
      return {
        level: 'CAUTION',
        message: 'Back-to-back high-intensity session detected — prioritize hydration and sleep or swap for Yoga/Mobility.',
      };
    }
  }
  return { level: 'OK', message: 'Good recovery spacing for this session.' };
}
