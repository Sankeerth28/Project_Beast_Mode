import type { WomensHealthCycleLog } from '../types/entities';
import { daysBetweenIso, todayIso } from './dateUtils';

export const WOMENS_HEALTH_DISCLAIMER =
  'For personal tracking and educational support only — not a medical diagnosis, fertility tool, or contraception advice. Always consult a qualified healthcare professional for persistent or severe symptoms.';

export const SYMPTOM_OPTIONS = [
  'Cramps', 'Fatigue', 'Bloating', 'Headache', 'Low mood', 'Joint ache', 'Strong energy', 'Poor sleep',
];

export const RED_FLAG_SYMPTOMS = [
  'Very heavy bleeding', 'Severe pelvic pain', 'Dizziness / fainting', 'Fever', 'Missed cycles (3+ months)',
];

export function estimateCyclePhase(logs: WomensHealthCycleLog[]) {
  if (logs.length === 0) {
    return {
      phase: 'Not enough data',
      cycleDay: null as number | null,
      guidance: 'Log your most recent cycle start date to receive gentle energy-aware training prompts.',
    };
  }
  const sorted = [...logs].sort((a, b) => b.startDate.localeCompare(a.startDate));
  const latest = sorted[0];
  const day = daysBetweenIso(latest.startDate, todayIso()) + 1;
  if (day <= 0 || day > 45) {
    return {
      phase: 'Log new cycle',
      cycleDay: day,
      guidance: 'Update your latest start date if a new cycle has begun. Cycles naturally vary.',
    };
  }
  if (day <= 5) {
    return {
      phase: 'Menstrual (Estimate)',
      cycleDay: day,
      guidance: 'Listen to your symptoms — lighter loads, walking, mobility, and iron-rich foods can feel supportive.',
    };
  }
  if (day <= 13) {
    return {
      phase: 'Follicular (Estimate)',
      cycleDay: day,
      guidance: 'Many lifters report steady or rising energy; build progressive overload comfortably.',
    };
  }
  if (day <= 16) {
    return {
      phase: 'Mid-cycle Window (Estimate)',
      cycleDay: day,
      guidance: 'Energy may peak — warm up joints thoroughly and prioritize crisp form.',
    };
  }
  return {
    phase: 'Luteal (Estimate)',
    cycleDay: day,
    guidance: 'Water retention and slightly higher perceived effort are normal. Prioritize sleep, protein, and hydration.',
  };
}

export function getAdaptiveTrainingTip(symptoms: string[], energyLevel: number): string {
  if (symptoms.includes('Cramps') || symptoms.includes('Fatigue') || energyLevel <= 2) {
    return 'Symptom-adjusted day: try Busy/Survival Mode, gentle mobility, or slightly lower weights (2–3 RIR).';
  }
  if (symptoms.includes('Strong energy') || energyLevel >= 4) {
    return 'Great window for your primary strength session with controlled progression.';
  }
  return 'Follow your planned session and adjust intensity by how your warm-up sets feel.';
}
