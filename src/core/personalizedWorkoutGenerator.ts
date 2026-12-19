import type { Exercise, UserProfile, WorkoutProgram, WorkoutTemplate } from '../types/entities';

export function isExerciseSafeForProfile(ex: Exercise, profile: UserProfile): boolean {
  const name = ex.name.toLowerCase();
  const safety = ex.safetyNotes.toLowerCase();
  const injuries = profile.injuries.map((i) => i.toLowerCase());

  if (profile.pregnancyFlag || profile.postpartumFlag) {
    if (name.includes('crunch') || name.includes('jump') || name.includes('conventional barbell deadlift')) {
      return false;
    }
  }
  if (injuries.some((i) => i.includes('back') || i.includes('lumbar'))) {
    if (name.includes('conventional barbell deadlift') || name.includes('barbell bent-over row') || safety.includes('spinal shear')) {
      return false;
    }
  }
  if (injuries.some((i) => i.includes('knee'))) {
    if (name.includes('jump rope') || name.includes('bulgarian') || name.includes('sissy')) {
      return false;
    }
  }
  if (injuries.some((i) => i.includes('shoulder'))) {
    if (name.includes('dips') || name.includes('standing barbell ohp') || name.includes('behind')) {
      return false;
    }
  }
  return true;
}

export function generatePersonalizedProgram(profile: UserProfile, exercises: Exercise[]): WorkoutProgram {
  const days = Math.max(2, Math.min(6, profile.trainingDaysPerWeek || 4));
  const loc = profile.trainingLocation;
  const availableEq = new Set(profile.equipmentAvailable.map((e) => e.toLowerCase()));

  const compatible = exercises.filter((ex) => {
    if (!isExerciseSafeForProfile(ex, profile)) return false;
    const eqCat = (ex.equipmentCategory || ex.equipment).toLowerCase();
    if (loc === 'HOME_BODYWEIGHT') return eqCat.includes('bodyweight') || eqCat.includes('mat');
    if (loc === 'HOME_MINIMAL') {
      return (
        eqCat.includes('bodyweight') ||
        eqCat.includes('dumbbell') ||
        eqCat.includes('band') ||
        availableEq.has(eqCat)
      );
    }
    return true;
  });

  const pick = (preferredIds: string[], fallbackMuscle: string): string => {
    for (const id of preferredIds) {
      if (compatible.some((e) => e.id === id)) return id;
    }
    const found = compatible.find((e) => e.primaryMuscle.toLowerCase().includes(fallbackMuscle.toLowerCase()));
    return found?.id ?? exercises[0]?.id ?? 'push_up';
  };

  const makeSets = (isCompound: boolean) => (profile.sessionDurationMin <= 40 ? (isCompound ? 3 : 2) : isCompound ? 4 : 3);
  const repMain = profile.primaryGoal === 'STRENGTH' ? '5-8' : '8-12';
  const repIso = '10-15';

  const templates: WorkoutTemplate[] = [];
  const baseUpperA = [
    { exerciseId: pick(['incline_db_press', 'push_up', 'band_chest_press'], 'Chest'), sets: makeSets(true), busySets: 2, repRange: repMain, restSec: 120, rirTarget: '1-2' },
    { exerciseId: pick(['lat_pulldown', 'pull_up', 'band_lat_pulldown'], 'Back'), sets: makeSets(true), busySets: 2, repRange: repMain, restSec: 120, rirTarget: '1-2' },
    { exerciseId: pick(['seated_shoulder_press', 'arnold_db_press', 'pike_push_up'], 'Shoulder'), sets: makeSets(true), busySets: 2, repRange: '8-12', restSec: 90, rirTarget: '2' },
    { exerciseId: pick(['chest_supported_row', 'single_arm_db_row', 'inverted_row'], 'Back'), sets: makeSets(false), busySets: 2, repRange: '10-12', restSec: 90, rirTarget: '1-2' },
    { exerciseId: pick(['db_lateral_raise', 'cable_lateral_raise', 'band_pull_apart'], 'Shoulder'), sets: makeSets(false), busySets: 2, repRange: repIso, restSec: 60, rirTarget: '1' },
    { exerciseId: pick(['triceps_rope_pushdown', 'band_triceps_pushdown', 'close_grip_push_up'], 'Tricep'), sets: 2, busySets: 2, repRange: repIso, restSec: 60, rirTarget: '1' },
  ];

  const baseLowerA = [
    { exerciseId: pick(['leg_press_hack_squat', 'goblet_squat', 'bodyweight_squat'], 'Quad'), sets: makeSets(true), busySets: 2, repRange: repMain, restSec: 150, rirTarget: '1-2' },
    { exerciseId: pick(['romanian_deadlift', 'db_romanian_deadlift', 'bodyweight_glute_bridge'], 'Hamstring'), sets: makeSets(true), busySets: 2, repRange: '8-12', restSec: 120, rirTarget: '2' },
    { exerciseId: pick(['hip_thrust', 'db_hip_thrust', 'single_leg_glute_bridge'], 'Glute'), sets: makeSets(false), busySets: 2, repRange: '10-12', restSec: 90, rirTarget: '1-2' },
    { exerciseId: pick(['seated_leg_curl', 'slider_hamstring_curl', 'reverse_lunge'], 'Hamstring'), sets: 3, busySets: 2, repRange: repIso, restSec: 75, rirTarget: '1-2' },
    { exerciseId: pick(['standing_calf_raise', 'db_standing_calf_raise', 'single_leg_bw_calf_raise'], 'Calves'), sets: 3, busySets: 2, repRange: '12-15', restSec: 60, rirTarget: '1' },
    { exerciseId: pick(['cable_crunch', 'dead_bug', 'forearm_plank'], 'Core'), sets: 3, busySets: 2, repRange: '12-15', restSec: 60, rirTarget: '1-2' },
  ];

  const baseFullBody = (variant: number) => [
    baseUpperA[0],
    baseLowerA[0],
    baseUpperA[1],
    baseLowerA[1],
    variant % 2 === 0 ? baseUpperA[4] : baseLowerA[2],
    baseLowerA[5],
  ];

  const splitDefs: { title: string; focus: string; ex: typeof baseUpperA }[] =
    days <= 3
      ? Array.from({ length: days }, (_, i) => ({
          title: `Full Body ${String.fromCharCode(65 + i)}`,
          focus: 'Balanced compound strength',
          ex: baseFullBody(i),
        }))
      : days === 4
        ? [
            { title: 'Upper Body A', focus: 'Chest, Back & Shoulders', ex: baseUpperA },
            { title: 'Lower Body A', focus: 'Quads, Hinge & Core', ex: baseLowerA },
            { title: 'Upper Body B', focus: 'Back width, Press & Arms', ex: [...baseUpperA.slice(0, 5), { exerciseId: pick(['incline_db_curl', 'ez_bar_bicep_curl', 'band_bicep_curl'], 'Bicep'), sets: 3, busySets: 2, repRange: '10-12', restSec: 60, rirTarget: '1' }] },
            { title: 'Lower Body B', focus: 'Glutes, Hamstrings & Calves', ex: baseLowerA },
          ]
        : Array.from({ length: days }, (_, i) => ({
            title: ['Push', 'Pull', 'Legs', 'Upper Power', 'Lower & Core', 'Arms & Conditioning'][i] ?? `Day ${i + 1}`,
            focus: ['Chest, Delts & Triceps', 'Back, Rear Delts & Biceps', 'Quads, Hamstrings & Calves', 'Upper Hypertrophy', 'Posterior Chain & Core', 'Accessories & Zone 2'][i] ?? 'Hybrid',
            ex: i % 2 === 0 ? baseUpperA : baseLowerA,
          }));

  splitDefs.forEach((def, idx) => {
    templates.push({
      id: `pers_day_${idx + 1}`,
      programId: 'personalized_active',
      dayIndex: idx + 1,
      title: def.title,
      focus: def.focus,
      estimatedMinutes: profile.sessionDurationMin || 55,
      exercises: def.ex,
    });
  });

  return {
    id: 'personalized_active',
    name: `Personalized ${days}-Day Plan`,
    daysPerWeek: days,
    level: profile.experienceLevel || 'Intermediate',
    goal: profile.primaryGoal || 'BODY_RECOMPOSITION',
    description: `Tailored for ${loc.replace(/_/g, ' ').toLowerCase()}, ${profile.sessionDurationMin} min sessions, and your safety profile.`,
    isPersonalized: true,
    templates,
  };
}
