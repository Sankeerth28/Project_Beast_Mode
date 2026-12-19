import React, { createContext, useContext, useEffect, useMemo, useRef, useState } from 'react';
import type {
  AchievementDefinition,
  AppRoute,
  BeastState,
  ChatMessage,
  CultAttendanceLog,
  CultClassPlan,
  CustomRecipe,
  DailyMetricLog,
  Exercise,
  FinanceExpense,
  FoodItem,
  GroceryItem,
  InBodyReport,
  JournalEntry,
  LoggedSet,
  MealLogItem,
  ProgressPhoto,
  SupplementItem,
  TrainerFeedback,
  UserProfile,
  VisionBoardItem,
  WomensHealthCycleLog,
  WorkoutProgram,
  WorkoutSession,
  WorkoutTemplate,
} from '../types/entities';
import { createInitialSeedState, SEED_ACHIEVEMENTS } from '../data/seedData';
import { todayIso } from '../core/dateUtils';
import { epley1Rm, sessionVolumeKg } from '../core/beastCalculations';
import { evaluateAchievements, getRankStatus } from '../core/ascensionEngine';
import { calculatePersonalizedTargets } from '../core/personalizationEngine';
import { generatePersonalizedProgram } from '../core/personalizedWorkoutGenerator';
import { generateOfflineCoachReply } from '../core/beastCoachEngine';

const STORAGE_KEY = 'beast_mode_ascension_v1';

export interface ActiveWorkoutDraft {
  templateId: string;
  title: string;
  programName: string;
  mode: 'BEAST' | 'BUSY' | 'SURVIVAL';
  startedAt: number;
  paused: boolean;
  notes: string;
  sets: LoggedSet[];
  restTimerEnd: number | null;
}

interface ToastMessage {
  id: string;
  title: string;
  subtitle?: string;
  kind: 'info' | 'success' | 'achievement';
}

interface BeastContextValue {
  state: BeastState;
  route: AppRoute;
  setRoute: (r: AppRoute) => void;
  moreOpen: boolean;
  setMoreOpen: (v: boolean) => void;
  quickAddOpen: boolean;
  setQuickAddOpen: (v: boolean) => void;
  splashOpen: boolean;
  dismissSplash: () => void;
  activeWorkout: ActiveWorkoutDraft | null;
  startWorkout: (template: WorkoutTemplate, programName: string) => void;
  startCustomWorkout: (title: string) => void;
  updateActiveWorkout: (updater: (draft: ActiveWorkoutDraft) => ActiveWorkoutDraft) => void;
  cancelActiveWorkout: () => void;
  finishActiveWorkout: () => void;
  toasts: ToastMessage[];
  dismissToast: (id: string) => void;
  pushToast: (title: string, subtitle?: string, kind?: ToastMessage['kind']) => void;
  rankUpQueue: { level: number; title: string } | null;
  dismissRankUp: () => void;
  // State mutators
  updateProfile: (patch: Partial<UserProfile>, recalcTargets?: boolean) => void;
  completeOnboarding: (profilePatch: Partial<UserProfile>) => void;
  regeneratePersonalizedPlan: () => void;
  addCustomExercise: (ex: Exercise) => void;
  addMealLog: (entry: Omit<MealLogItem, 'id' | 'timestamp'>) => void;
  deleteMealLog: (id: string) => void;
  addCustomFood: (food: FoodItem) => void;
  addRecipe: (recipe: CustomRecipe) => void;
  updateDailyMetrics: (date: string, patch: Partial<DailyMetricLog>) => void;
  toggleHabit: (date: string, habitId: string) => void;
  addExpense: (exp: Omit<FinanceExpense, 'id'>) => void;
  deleteExpense: (id: string) => void;
  addInBody: (r: Omit<InBodyReport, 'id'>) => void;
  deleteInBody: (id: string) => void;
  addProgressPhoto: (p: Omit<ProgressPhoto, 'id'>) => void;
  deleteProgressPhoto: (id: string) => void;
  toggleSupplementTaken: (id: string) => void;
  addSupplement: (s: Omit<SupplementItem, 'id'>) => void;
  toggleGrocery: (id: string) => void;
  addGrocery: (g: Omit<GroceryItem, 'id'>) => void;
  toggleChallenge: (id: string) => void;
  advanceChallengeDay: (id: string) => void;
  toggleRoadmap: (id: string) => void;
  toggleActionPlan: (id: string) => void;
  toggleGymBag: (id: string) => void;
  resetGymBag: () => void;
  addVisionItem: (item: Omit<VisionBoardItem, 'id' | 'createdAt'>) => void;
  deleteVisionItem: (id: string) => void;
  addJournalEntry: (entry: Omit<JournalEntry, 'id'>) => void;
  updateBriefing: (date: string, patch: Partial<BeastState['briefings'][string]>) => void;
  updateCultMembership: (patch: Partial<BeastState['cultMembership']>) => void;
  addCultAttendance: (log: Omit<CultAttendanceLog, 'id'>) => void;
  deleteCultAttendance: (id: string) => void;
  addCultClass: (plan: Omit<CultClassPlan, 'id'>) => void;
  toggleCultClassBooked: (id: string) => void;
  toggleGymEquipment: (id: string) => void;
  addTrainerFeedback: (fb: Omit<TrainerFeedback, 'id'>) => void;
  addWomensHealthLog: (log: Omit<WomensHealthCycleLog, 'id'>) => void;
  deleteWomensHealthLog: (id: string) => void;
  sendCoachMessage: (text: string) => void;
  clearCoachChat: () => void;
  awardXp: (eventKey: string, amount: number, reason: string) => void;
  exportBackupJson: () => string;
  importBackupJson: (raw: string) => { ok: boolean; error?: string };
  exportWorkoutsCsv: () => string;
  exportScheduleIcs: () => string;
  resetAllData: () => void;
}

const BeastContext = createContext<BeastContextValue | null>(null);

function loadPersistedState(): BeastState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return createInitialSeedState();
    const parsed = JSON.parse(raw) as Partial<BeastState>;
    const seed = createInitialSeedState();
    return {
      ...seed,
      ...parsed,
      profile: { ...seed.profile, ...(parsed.profile ?? {}) },
      exercises: parsed.exercises?.length ? parsed.exercises : seed.exercises,
      foods: parsed.foods?.length ? parsed.foods : seed.foods,
      programs: parsed.programs?.length ? parsed.programs : seed.programs,
      habits: parsed.habits?.length ? parsed.habits : seed.habits,
      cultMembership: { ...seed.cultMembership, ...(parsed.cultMembership ?? {}) },
    };
  } catch {
    return createInitialSeedState();
  }
}

export function triggerFileDownload(filename: string, content: string, mime = 'text/plain;charset=utf-8') {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

export const BeastProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [state, setState] = useState<BeastState>(() => loadPersistedState());
  const [route, setRoute] = useState<AppRoute>('HOME');
  const [moreOpen, setMoreOpen] = useState(false);
  const [quickAddOpen, setQuickAddOpen] = useState(false);
  const [activeWorkout, setActiveWorkout] = useState<ActiveWorkoutDraft | null>(null);
  const [toasts, setToasts] = useState<ToastMessage[]>([]);
  const [rankUpQueue, setRankUpQueue] = useState<{ level: number; title: string } | null>(null);
  const [splashOpen, setSplashOpen] = useState<boolean>(() => {
    const s = loadPersistedState();
    return s.profile.onboardingCompleted && s.profile.dailySplashEnabled && s.profile.lastSplashDate !== todayIso();
  });

  const prevLevelRef = useRef(getRankStatus(state.xpTotal, state.profile).level);

  // Persist to localStorage
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // Storage quota exceeded (e.g., large photos) — silently avoid crashing
    }
  }, [state]);

  // Apply theme & dark mode to <html>
  useEffect(() => {
    const html = document.documentElement;
    html.setAttribute('data-theme', state.profile.themeId);
    if (state.profile.darkMode) html.classList.add('dark');
    else html.classList.remove('dark');
    if (state.profile.reducedMotion) html.classList.add('reduced-motion');
    else html.classList.remove('reduced-motion');
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) metaTheme.setAttribute('content', state.profile.darkMode ? '#08090D' : '#F4F5F8');
  }, [state.profile.themeId, state.profile.darkMode, state.profile.reducedMotion]);

  const pushToast = (title: string, subtitle?: string, kind: ToastMessage['kind'] = 'info') => {
    const id = `${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
    setToasts((prev) => [...prev.slice(-3), { id, title, subtitle, kind }]);
    window.setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, 4200);
  };

  const dismissToast = (id: string) => setToasts((prev) => prev.filter((t) => t.id !== id));

  // Evaluate rank-up & achievements whenever key metrics change
  useEffect(() => {
    const newRank = getRankStatus(state.xpTotal, state.profile);
    if (state.profile.onboardingCompleted && newRank.level > prevLevelRef.current) {
      setRankUpQueue({ level: newRank.level, title: newRank.title });
    }
    prevLevelRef.current = newRank.level;

    const unlockIds = evaluateAchievements(state, SEED_ACHIEVEMENTS);
    if (unlockIds.length > 0) {
      const defMap = new Map<string, AchievementDefinition>(SEED_ACHIEVEMENTS.map((a) => [a.id, a]));
      setState((prev) => {
        const nextUnlocked = { ...prev.unlockedAchievements };
        let bonusXp = 0;
        const nextEvents = [...prev.xpEvents];
        for (const uid of unlockIds) {
          if (nextUnlocked[uid]) continue;
          const def = defMap.get(uid);
          nextUnlocked[uid] = { id: uid, unlockedAt: Date.now(), date: todayIso() };
          if (def) {
            bonusXp += def.xpReward;
            nextEvents.push({
              eventKey: `ach_${uid}`,
              amount: def.xpReward,
              reason: `Achievement: ${def.title}`,
              date: todayIso(),
              timestamp: Date.now(),
            });
          }
        }
        return {
          ...prev,
          unlockedAchievements: nextUnlocked,
          xpTotal: prev.xpTotal + bonusXp,
          xpEvents: nextEvents,
        };
      });
      const firstDef = defMap.get(unlockIds[0]);
      if (firstDef) {
        pushToast(`Achievement Unlocked: ${firstDef.title}`, `+${firstDef.xpReward} XP • ${firstDef.rarity}`, 'achievement');
      }
    }
  }, [
    state.xpTotal,
    state.workouts.length,
    state.personalRecords.length,
    state.mealLogs.length,
    state.cultAttendance.length,
    state.journalEntries.length,
    state.expenses.length,
    state.recipes.length,
    state.profile.onboardingCompleted,
  ]);

  const awardXp = (eventKey: string, amount: number, reason: string) => {
    setState((prev) => {
      if (prev.xpEvents.some((e) => e.eventKey === eventKey)) return prev;
      return {
        ...prev,
        xpTotal: prev.xpTotal + amount,
        xpEvents: [
          ...prev.xpEvents,
          { eventKey, amount, reason, date: todayIso(), timestamp: Date.now() },
        ],
      };
    });
  };

  const dismissSplash = () => {
    setSplashOpen(false);
    setState((prev) => ({ ...prev, profile: { ...prev.profile, lastSplashDate: todayIso() } }));
  };

  const updateProfile = (patch: Partial<UserProfile>, recalcTargets = false) => {
    setState((prev) => {
      let nextProfile = { ...prev.profile, ...patch };
      let nextHistory = prev.targetHistory;
      if (recalcTargets) {
        const rec = calculatePersonalizedTargets(nextProfile);
        nextProfile = {
          ...nextProfile,
          dailyCalorieTarget: rec.dailyCalorieTarget,
          proteinTargetG: rec.proteinTargetG,
          proteinFloorG: rec.proteinFloorG,
          carbsTargetG: rec.carbsTargetG,
          fatTargetG: rec.fatTargetG,
          fibreTargetG: rec.fibreTargetG,
          waterTargetMl: rec.waterTargetMl,
        };
        nextHistory = [
          {
            id: `th_${Date.now()}`,
            date: todayIso(),
            kcal: rec.dailyCalorieTarget,
            proteinG: rec.proteinTargetG,
            carbsG: rec.carbsTargetG,
            fatG: rec.fatTargetG,
            reason: 'Personalized recalculation',
          },
          ...prev.targetHistory.slice(0, 19),
        ];
      }
      return { ...prev, profile: nextProfile, targetHistory: nextHistory };
    });
  };

  const completeOnboarding = (profilePatch: Partial<UserProfile>) => {
    setState((prev) => {
      const merged = { ...prev.profile, ...profilePatch, onboardingCompleted: true, journeyStartDate: todayIso() };
      const rec = calculatePersonalizedTargets(merged);
      const finalProfile: UserProfile = {
        ...merged,
        dailyCalorieTarget: rec.dailyCalorieTarget,
        proteinTargetG: rec.proteinTargetG,
        proteinFloorG: rec.proteinFloorG,
        carbsTargetG: rec.carbsTargetG,
        fatTargetG: rec.fatTargetG,
        fibreTargetG: rec.fibreTargetG,
        waterTargetMl: rec.waterTargetMl,
        activeProgramId: 'personalized_active',
      };
      const personalized = generatePersonalizedProgram(finalProfile, prev.exercises);
      const otherPrograms = prev.programs.filter((p) => p.id !== 'personalized_active');
      return {
        ...prev,
        profile: finalProfile,
        programs: [personalized, ...otherPrograms],
        xpTotal: prev.xpTotal + 100,
        xpEvents: [
          ...prev.xpEvents,
          { eventKey: 'onboarding_done', amount: 100, reason: 'Ascension Profile Created', date: todayIso(), timestamp: Date.now() },
        ],
      };
    });
    setRoute('HOME');
    pushToast('Ascension Initialized', '+100 XP — personalized plan ready', 'success');
  };

  const regeneratePersonalizedPlan = () => {
    setState((prev) => {
      const plan: WorkoutProgram = generatePersonalizedProgram(prev.profile, prev.exercises);
      const others = prev.programs.filter((p) => p.id !== 'personalized_active');
      return {
        ...prev,
        profile: { ...prev.profile, activeProgramId: 'personalized_active' },
        programs: [plan, ...others],
      };
    });
    pushToast('Personalized plan updated', 'Synced with your schedule, equipment & safety profile', 'success');
  };

  const startWorkout = (template: WorkoutTemplate, programName: string) => {
    const mode = state.profile.trainingMode;
    const exMap = new Map(state.exercises.map((e) => [e.id, e]));
    const sets: LoggedSet[] = [];
    for (const te of template.exercises) {
      const ex = exMap.get(te.exerciseId);
      if (!ex) continue;
      const count = mode === 'SURVIVAL' ? Math.min(2, te.sets) : mode === 'BUSY' ? (te.busySets ?? 2) : te.sets;
      const lastSets = state.workouts
        .flatMap((w) => w.sets)
        .filter((s) => s.exerciseId === ex.id && !s.isWarmup && s.completed);
      const lastWeight = lastSets.length > 0 ? lastSets[lastSets.length - 1].weightKg : 0;
      for (let i = 1; i <= count; i++) {
        sets.push({
          id: `${ex.id}_${i}_${Date.now()}_${Math.random().toString(36).slice(2, 5)}`,
          exerciseId: ex.id,
          exerciseName: ex.name,
          setNumber: i,
          weightKg: lastWeight,
          reps: 10,
          rir: 2,
          isWarmup: false,
          completed: false,
          loadType: ex.loadType,
        });
      }
    }
    setActiveWorkout({
      templateId: template.id,
      title: template.title,
      programName,
      mode,
      startedAt: Date.now(),
      paused: false,
      notes: '',
      sets,
      restTimerEnd: null,
    });
    setRoute('ACTIVE_WORKOUT');
  };

  const startCustomWorkout = (title: string) => {
    const firstEx = state.exercises[0];
    setActiveWorkout({
      templateId: 'custom',
      title,
      programName: 'Custom Session',
      mode: state.profile.trainingMode,
      startedAt: Date.now(),
      paused: false,
      notes: '',
      sets: firstEx
        ? [{
            id: `custom_1_${Date.now()}`,
            exerciseId: firstEx.id,
            exerciseName: firstEx.name,
            setNumber: 1,
            weightKg: 0,
            reps: 10,
            rir: 2,
            isWarmup: false,
            completed: false,
            loadType: firstEx.loadType,
          }]
        : [],
      restTimerEnd: null,
    });
    setRoute('ACTIVE_WORKOUT');
  };

  const updateActiveWorkout = (updater: (d: ActiveWorkoutDraft) => ActiveWorkoutDraft) => {
    setActiveWorkout((prev) => (prev ? updater(prev) : prev));
  };

  const cancelActiveWorkout = () => {
    setActiveWorkout(null);
    setRoute('TRAIN');
  };

  const finishActiveWorkout = () => {
    if (!activeWorkout) return;
    const completedWorking = activeWorkout.sets.filter((s) => s.completed && !s.isWarmup);
    if (completedWorking.length === 0) {
      pushToast('Complete at least one set', 'Tap the check icon on a working set to save your session');
      return;
    }
    const today = todayIso();
    const durationMinutes = Math.max(10, Math.round((Date.now() - activeWorkout.startedAt) / 60000));
    const totalVolumeKg = sessionVolumeKg(activeWorkout.sets);

    setState((prev) => {
      const nextPrs = [...prev.personalRecords];
      let prsAchieved = 0;
      const bestByEx = new Map<string, number>();
      for (const p of nextPrs) {
        bestByEx.set(p.exerciseId, Math.max(bestByEx.get(p.exerciseId) ?? 0, p.estimated1RmKg));
      }
      for (const s of completedWorking) {
        if (s.weightKg <= 0 || s.reps <= 0) continue;
        const est = epley1Rm(s.weightKg, s.reps);
        const cur = bestByEx.get(s.exerciseId) ?? 0;
        if (est > cur) {
          bestByEx.set(s.exerciseId, est);
          prsAchieved++;
          nextPrs.unshift({
            id: `pr_${s.exerciseId}_${Date.now()}_${Math.random().toString(36).slice(2, 5)}`,
            exerciseId: s.exerciseId,
            exerciseName: s.exerciseName,
            weightKg: s.weightKg,
            reps: s.reps,
            estimated1RmKg: est,
            date: today,
            loadType: s.loadType,
          });
        }
      }

      const session: WorkoutSession = {
        id: `ws_${Date.now()}`,
        date: today,
        templateId: activeWorkout.templateId,
        title: activeWorkout.title,
        programName: activeWorkout.programName,
        mode: activeWorkout.mode,
        durationMinutes,
        totalVolumeKg,
        workingSets: completedWorking.length,
        notes: activeWorkout.notes,
        prsAchieved,
        completedAt: Date.now(),
        sets: activeWorkout.sets.filter((s) => s.completed),
      };

      const xpEarned = 120 + prsAchieved * 50;
      const habitLogsDay = { ...(prev.habitLogs[today] ?? {}), workout_or_recovery: true };
      const shouldLogCult = prev.profile.trainingLocation === 'COMMERCIAL_GYM' && !prev.cultAttendance.some((c) => c.date === today);

      return {
        ...prev,
        workouts: [session, ...prev.workouts],
        personalRecords: nextPrs,
        habitLogs: { ...prev.habitLogs, [today]: habitLogsDay },
        cultAttendance: shouldLogCult
          ? [{
              id: `ca_${Date.now()}`,
              date: today,
              centerName: prev.cultMembership.centerName,
              sessionType: 'Strength',
              durationMin: durationMinutes,
              energyAfter: 4,
              notes: activeWorkout.title,
            }, ...prev.cultAttendance]
          : prev.cultAttendance,
        xpTotal: prev.xpTotal + xpEarned,
        xpEvents: [
          ...prev.xpEvents,
          { eventKey: `workout_${session.id}`, amount: xpEarned, reason: `Workout: ${session.title}${prsAchieved ? ` (+${prsAchieved} PR)` : ''}`, date: today, timestamp: Date.now() },
        ],
      };
    });

    setActiveWorkout(null);
    setRoute('HOME');
    pushToast('Workout Saved', `Volume ${totalVolumeKg.toLocaleString('en-IN')} kg • +120 XP`, 'success');
  };

  const addMealLog = (entry: Omit<MealLogItem, 'id' | 'timestamp'>) => {
    setState((prev) => {
      const nextLogs = [{ ...entry, id: `ml_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`, timestamp: Date.now() }, ...prev.mealLogs];
      const dayProtein = nextLogs.filter((m) => m.date === entry.date).reduce((s, m) => s + m.proteinG, 0);
      const dayHabits = { ...(prev.habitLogs[entry.date] ?? {}), calorie_logging: true };
      if (dayProtein >= prev.profile.proteinFloorG) dayHabits.protein_floor = true;
      const evKey = `meal_xp_${entry.date}`;
      const alreadyXp = prev.xpEvents.some((e) => e.eventKey === evKey);
      return {
        ...prev,
        mealLogs: nextLogs,
        habitLogs: { ...prev.habitLogs, [entry.date]: dayHabits },
        xpTotal: alreadyXp ? prev.xpTotal : prev.xpTotal + 25,
        xpEvents: alreadyXp ? prev.xpEvents : [...prev.xpEvents, { eventKey: evKey, amount: 25, reason: 'Daily meal logging', date: entry.date, timestamp: Date.now() }],
      };
    });
    pushToast('Meal logged', `${entry.foodName} • ${Math.round(entry.proteinG)}g protein`, 'success');
  };

  const deleteMealLog = (id: string) => setState((prev) => ({ ...prev, mealLogs: prev.mealLogs.filter((m) => m.id !== id) }));
  const addCustomFood = (food: FoodItem) => setState((prev) => ({ ...prev, foods: [food, ...prev.foods] }));
  const addRecipe = (recipe: CustomRecipe) => setState((prev) => ({ ...prev, recipes: [recipe, ...prev.recipes] }));
  const addCustomExercise = (ex: Exercise) => setState((prev) => ({ ...prev, exercises: [ex, ...prev.exercises] }));

  const updateDailyMetrics = (date: string, patch: Partial<DailyMetricLog>) => {
    setState((prev) => {
      const existing = prev.dailyMetrics[date] ?? { date, waterMl: 0, steps: 0, creatineTaken: false };
      const updated = { ...existing, ...patch };
      const dayHabits = { ...(prev.habitLogs[date] ?? {}) };
      if (updated.waterMl >= prev.profile.waterTargetMl) dayHabits.hydration = true;
      if (updated.steps >= prev.profile.stepTarget) dayHabits.steps_target = true;
      if ((updated.sleepHours ?? 0) >= 7) dayHabits.sleep_target = true;
      if (updated.creatineTaken) dayHabits.creatine = true;
      return {
        ...prev,
        dailyMetrics: { ...prev.dailyMetrics, [date]: updated },
        habitLogs: { ...prev.habitLogs, [date]: dayHabits },
        profile: typeof patch.weightKg === 'number' && patch.weightKg > 0 && date === todayIso()
          ? { ...prev.profile, currentWeightKg: patch.weightKg }
          : prev.profile,
      };
    });
  };

  const toggleHabit = (date: string, habitId: string) => {
    setState((prev) => {
      const day = { ...(prev.habitLogs[date] ?? {}) };
      day[habitId] = !day[habitId];
      return { ...prev, habitLogs: { ...prev.habitLogs, [date]: day } };
    });
  };

  const addExpense = (exp: Omit<FinanceExpense, 'id'>) => {
    setState((prev) => ({
      ...prev,
      expenses: [{ ...exp, id: `ex_${Date.now()}_${Math.random().toString(36).slice(2, 5)}` }, ...prev.expenses],
    }));
    pushToast('Expense logged', `₹${exp.amountInr} • ${exp.category}`, 'success');
  };
  const deleteExpense = (id: string) => setState((prev) => ({ ...prev, expenses: prev.expenses.filter((e) => e.id !== id) }));

  const addInBody = (r: Omit<InBodyReport, 'id'>) => setState((prev) => ({ ...prev, inBodyReports: [{ ...r, id: `ib_${Date.now()}` }, ...prev.inBodyReports] }));
  const deleteInBody = (id: string) => setState((prev) => ({ ...prev, inBodyReports: prev.inBodyReports.filter((r) => r.id !== id) }));

  const addProgressPhoto = (p: Omit<ProgressPhoto, 'id'>) => setState((prev) => ({ ...prev, progressPhotos: [{ ...p, id: `ph_${Date.now()}` }, ...prev.progressPhotos] }));
  const deleteProgressPhoto = (id: string) => setState((prev) => ({ ...prev, progressPhotos: prev.progressPhotos.filter((p) => p.id !== id) }));

  const toggleSupplementTaken = (id: string) => setState((prev) => ({
    ...prev,
    supplements: prev.supplements.map((s) => (s.id === id ? { ...s, takenToday: !s.takenToday } : s)),
  }));
  const addSupplement = (s: Omit<SupplementItem, 'id'>) => setState((prev) => ({
    ...prev,
    supplements: [...prev.supplements, { ...s, id: `sup_${Date.now()}` }],
  }));

  const toggleGrocery = (id: string) => setState((prev) => ({
    ...prev,
    groceries: prev.groceries.map((g) => (g.id === id ? { ...g, checked: !g.checked } : g)),
  }));
  const addGrocery = (g: Omit<GroceryItem, 'id'>) => setState((prev) => ({
    ...prev,
    groceries: [...prev.groceries, { ...g, id: `gr_${Date.now()}` }],
  }));

  const toggleChallenge = (id: string) => setState((prev) => ({
    ...prev,
    challenges: prev.challenges.map((c) => (c.id === id ? { ...c, isActive: !c.isActive } : c)),
  }));
  const advanceChallengeDay = (id: string) => setState((prev) => {
    let earned = 0;
    const next = prev.challenges.map((c) => {
      if (c.id !== id || c.completed) return c;
      const day = Math.min(c.durationDays, c.currentDay + 1);
      const done = day >= c.durationDays;
      if (done) earned = c.xpReward;
      return { ...c, currentDay: day, completed: done };
    });
    return {
      ...prev,
      challenges: next,
      xpTotal: prev.xpTotal + earned,
      xpEvents: earned > 0 ? [...prev.xpEvents, { eventKey: `ch_${id}`, amount: earned, reason: 'Challenge completed', date: todayIso(), timestamp: Date.now() }] : prev.xpEvents,
    };
  });

  const toggleRoadmap = (id: string) => setState((prev) => ({
    ...prev,
    roadmap: prev.roadmap.map((r) => (r.id === id ? { ...r, completed: !r.completed } : r)),
  }));
  const toggleActionPlan = (id: string) => setState((prev) => ({
    ...prev,
    actionPlan: prev.actionPlan.map((a) => (a.id === id ? { ...a, completed: !a.completed } : a)),
  }));

  const toggleGymBag = (id: string) => setState((prev) => ({
    ...prev,
    gymBag: prev.gymBag.map((b) => (b.id === id ? { ...b, checked: !b.checked } : b)),
  }));
  const resetGymBag = () => setState((prev) => ({
    ...prev,
    gymBag: prev.gymBag.map((b) => ({ ...b, checked: false })),
  }));

  const addVisionItem = (item: Omit<VisionBoardItem, 'id' | 'createdAt'>) => setState((prev) => ({
    ...prev,
    visionBoard: [{ ...item, id: `vb_${Date.now()}`, createdAt: todayIso() }, ...prev.visionBoard],
  }));
  const deleteVisionItem = (id: string) => setState((prev) => ({
    ...prev,
    visionBoard: prev.visionBoard.filter((v) => v.id !== id),
  }));

  const addJournalEntry = (entry: Omit<JournalEntry, 'id'>) => {
    setState((prev) => ({
      ...prev,
      journalEntries: [{ ...entry, id: `jn_${Date.now()}` }, ...prev.journalEntries],
      xpTotal: prev.xpTotal + 25,
      xpEvents: [...prev.xpEvents, { eventKey: `jn_${entry.date}_${Date.now()}`, amount: 25, reason: 'Journal reflection', date: entry.date, timestamp: Date.now() }],
    }));
    pushToast('Reflection saved', '+25 XP', 'success');
  };

  const updateBriefing = (date: string, patch: Partial<BeastState['briefings'][string]>) => setState((prev) => {
    const existing = prev.briefings[date] ?? { date, morningCompleted: false, eveningCompleted: false, missionOverrides: {}, focusWord: '', reflectionNote: '' };
    return {
      ...prev,
      briefings: { ...prev.briefings, [date]: { ...existing, ...patch } },
    };
  });

  const updateCultMembership = (patch: Partial<BeastState['cultMembership']>) => setState((prev) => ({
    ...prev,
    cultMembership: { ...prev.cultMembership, ...patch },
  }));
  const addCultAttendance = (log: Omit<CultAttendanceLog, 'id'>) => {
    setState((prev) => ({
      ...prev,
      cultAttendance: [{ ...log, id: `ca_${Date.now()}` }, ...prev.cultAttendance],
      xpTotal: prev.xpTotal + 40,
      xpEvents: [...prev.xpEvents, { eventKey: `cult_${Date.now()}`, amount: 40, reason: `Arena check-in: ${log.sessionType}`, date: log.date, timestamp: Date.now() }],
    }));
    pushToast('Check-in logged', `${log.sessionType} • +40 XP`, 'success');
  };
  const deleteCultAttendance = (id: string) => setState((prev) => ({
    ...prev,
    cultAttendance: prev.cultAttendance.filter((c) => c.id !== id),
  }));
  const addCultClass = (plan: Omit<CultClassPlan, 'id'>) => setState((prev) => ({
    ...prev,
    cultClasses: [{ ...plan, id: `cl_${Date.now()}` }, ...prev.cultClasses],
  }));
  const toggleCultClassBooked = (id: string) => setState((prev) => ({
    ...prev,
    cultClasses: prev.cultClasses.map((c) => (c.id === id ? { ...c, booked: !c.booked } : c)),
  }));
  const toggleGymEquipment = (id: string) => setState((prev) => ({
    ...prev,
    gymEquipment: prev.gymEquipment.map((e) => (e.id === id ? { ...e, available: !e.available } : e)),
  }));
  const addTrainerFeedback = (fb: Omit<TrainerFeedback, 'id'>) => setState((prev) => ({
    ...prev,
    trainerFeedback: [{ ...fb, id: `tf_${Date.now()}` }, ...prev.trainerFeedback],
  }));

  const addWomensHealthLog = (log: Omit<WomensHealthCycleLog, 'id'>) => setState((prev) => ({
    ...prev,
    womensHealthLogs: [{ ...log, id: `wh_${Date.now()}` }, ...prev.womensHealthLogs],
  }));
  const deleteWomensHealthLog = (id: string) => setState((prev) => ({
    ...prev,
    womensHealthLogs: prev.womensHealthLogs.filter((l) => l.id !== id),
  }));

  const sendCoachMessage = (text: string) => {
    const trimmed = text.trim();
    if (!trimmed) return;
    const userMsg: ChatMessage = { id: `u_${Date.now()}`, role: 'user', text: trimmed, mode: 'OFFLINE', timestamp: Date.now() };
    const reply = generateOfflineCoachReply(trimmed, state);
    const botMsg: ChatMessage = { id: `a_${Date.now() + 1}`, role: 'assistant', text: reply, mode: 'OFFLINE', timestamp: Date.now() + 1 };
    setState((prev) => ({ ...prev, chatMessages: [...prev.chatMessages, userMsg, botMsg] }));
  };

  const clearCoachChat = () => setState((prev) => ({
    ...prev,
    chatMessages: [{ id: 'cleared', role: 'assistant', text: 'Conversation cleared. Ready whenever you want to check in.', mode: 'OFFLINE', timestamp: Date.now() }],
  }));

  const exportBackupJson = () => JSON.stringify({ exportedAt: new Date().toISOString(), app: 'Beast Mode Ascension 3.0', data: state }, null, 2);
  const importBackupJson = (raw: string) => {
    try {
      const parsed = JSON.parse(raw);
      const data = parsed?.data ?? parsed;
      if (!data?.profile || !Array.isArray(data?.exercises)) {
        return { ok: false, error: 'Invalid backup file format.' };
      }
      const seed = createInitialSeedState();
      setState({ ...seed, ...data, profile: { ...seed.profile, ...data.profile } });
      pushToast('Backup restored', 'Your local records have been imported', 'success');
      return { ok: true };
    } catch {
      return { ok: false, error: 'Could not parse JSON backup file.' };
    }
  };

  const exportWorkoutsCsv = () => {
    const header = 'date,title,mode,duration_min,working_sets,volume_kg,prs';
    const rows = state.workouts.map((w) =>
      [w.date, `"${w.title.replace(/"/g, '""')}"`, w.mode, w.durationMinutes, w.workingSets, w.totalVolumeKg, w.prsAchieved].join(',')
    );
    return [header, ...rows].join('\n');
  };

  const exportScheduleIcs = () => {
    const lines = [
      'BEGIN:VCALENDAR',
      'VERSION:2.0',
      'PRODID:-//Beast Mode Ascension 3.0//EN',
    ];
    const d = todayIso().replace(/-/g, '');
    for (const block of state.schedule.filter((s) => s.dayType === 'Office')) {
      const st = block.startTime.replace(':', '') + '00';
      const en = block.endTime.replace(':', '') + '00';
      lines.push('BEGIN:VEVENT', `UID:${block.id}@beastmode`, `DTSTART:${d}T${st}`, `DTEND:${d}T${en}`, `SUMMARY:${block.title}`, `DESCRIPTION:${block.notes}`, 'END:VEVENT');
    }
    lines.push('END:VCALENDAR');
    return lines.join('\r\n');
  };

  const resetAllData = () => {
    localStorage.removeItem(STORAGE_KEY);
    setState(createInitialSeedState());
    setActiveWorkout(null);
    setRoute('HOME');
    pushToast('App data reset', 'Returned to fresh Ascension state');
  };

  const value = useMemo<BeastContextValue>(() => ({
    state,
    route,
    setRoute,
    moreOpen,
    setMoreOpen,
    quickAddOpen,
    setQuickAddOpen,
    splashOpen,
    dismissSplash,
    activeWorkout,
    startWorkout,
    startCustomWorkout,
    updateActiveWorkout,
    cancelActiveWorkout,
    finishActiveWorkout,
    toasts,
    dismissToast,
    pushToast,
    rankUpQueue,
    dismissRankUp: () => setRankUpQueue(null),
    updateProfile,
    completeOnboarding,
    regeneratePersonalizedPlan,
    addCustomExercise,
    addMealLog,
    deleteMealLog,
    addCustomFood,
    addRecipe,
    updateDailyMetrics,
    toggleHabit,
    addExpense,
    deleteExpense,
    addInBody,
    deleteInBody,
    addProgressPhoto,
    deleteProgressPhoto,
    toggleSupplementTaken,
    addSupplement,
    toggleGrocery,
    addGrocery,
    toggleChallenge,
    advanceChallengeDay,
    toggleRoadmap,
    toggleActionPlan,
    toggleGymBag,
    resetGymBag,
    addVisionItem,
    deleteVisionItem,
    addJournalEntry,
    updateBriefing,
    updateCultMembership,
    addCultAttendance,
    deleteCultAttendance,
    addCultClass,
    toggleCultClassBooked,
    toggleGymEquipment,
    addTrainerFeedback,
    addWomensHealthLog,
    deleteWomensHealthLog,
    sendCoachMessage,
    clearCoachChat,
    awardXp,
    exportBackupJson,
    importBackupJson,
    exportWorkoutsCsv,
    exportScheduleIcs,
    resetAllData,
  }), [state, route, moreOpen, quickAddOpen, splashOpen, activeWorkout, toasts, rankUpQueue]);

  return <BeastContext.Provider value={value}>{children}</BeastContext.Provider>;
};

export function useBeast() {
  const ctx = useContext(BeastContext);
  if (!ctx) throw new Error('useBeast must be used inside BeastProvider');
  return ctx;
}
