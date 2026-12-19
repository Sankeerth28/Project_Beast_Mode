export type ThemeId =
  | 'beast_lime'
  | 'spartan_gold'
  | 'obsidian_black'
  | 'titan_crimson'
  | 'olympian_blue'
  | 'emerald_ascension'
  | 'greek_marble';

export type CharacterAppearanceStyle =
  | 'GOD_ASCENSION'
  | 'GODDESS_ASCENSION'
  | 'NEUTRAL_WARRIOR';

export type MotivationStyle =
  | 'STOIC_SPARTAN'
  | 'DISCIPLINED_COACH'
  | 'CALM_MINIMAL'
  | 'ENCOURAGING'
  | 'HUMOROUS'
  | 'STRICT_NO_EXCUSES';

export type GraphicsQualityMode = 'PERFORMANCE' | 'BALANCED' | 'ULTRA';

export type PrimaryTab = 'HOME' | 'TRAIN' | 'NUTRITION' | 'PROGRESS' | 'COACH';

export type AppRoute =
  | PrimaryTab
  | 'ACTIVE_WORKOUT'
  | 'CHARACTER'
  | 'TROPHIES'
  | 'MUSCLE_MAP'
  | 'WRAPPED'
  | 'BRIEFINGS'
  | 'VISION_BOARD'
  | 'JOURNAL'
  | 'CULT_HUB'
  | 'GYM_PREP'
  | 'PERSONALIZATION'
  | 'WOMENS_HEALTH'
  | 'INBODY'
  | 'PHOTOS'
  | 'HABITS'
  | 'RECOVERY'
  | 'CHALLENGES'
  | 'ROADMAP'
  | 'FINANCE'
  | 'SUPPLEMENTS'
  | 'GROCERIES'
  | 'SCHEDULE'
  | 'REPORTS'
  | 'ACTION_PLAN'
  | 'SETTINGS'
  | 'BACKUP';

export interface UserProfile {
  id: number;
  name: string;
  genderIdentity: string;
  metabolicSex: 'MALE' | 'FEMALE' | 'UNSPECIFIED';
  age: number;
  heightCm: number;
  currentWeightKg: number;
  targetWeightKg: number;
  activityLevel: string;
  transformationPath: string;
  primaryGoal: string;
  experienceLevel: string;
  trainingDaysPerWeek: number;
  sessionDurationMin: number;
  trainingLocation: string;
  equipmentAvailable: string[];
  injuries: string[];
  dietType: string;
  allergies: string[];
  dailyCalorieTarget: number;
  proteinTargetG: number;
  proteinFloorG: number;
  carbsTargetG: number;
  fatTargetG: number;
  fibreTargetG: number;
  waterTargetMl: number;
  stepTarget: number;
  sleepTargetHrs: number;
  activeProgramId: string;
  trainingMode: 'BEAST' | 'BUSY' | 'SURVIVAL';
  officeDays: string[];
  gymStartTime: string;
  lightsOutTime: string;
  monthlySalaryInr: number;
  monthlyRentInr: number;
  monthlyBillsInr: number;
  monthlySavingsGoalInr: number;
  monthlyFitnessBudgetInr: number;
  cultMembershipCostInr: number;
  cultMembershipEndDate: string;
  characterStyle: CharacterAppearanceStyle;
  themeId: ThemeId;
  darkMode: boolean;
  motivationStyle: MotivationStyle;
  selectedTitle: string;
  selectedEmblem: string;
  dailySplashEnabled: boolean;
  lastSplashDate: string;
  reducedMotion: boolean;
  graphicsQuality: GraphicsQualityMode;
  privacyHideWeight: boolean;
  privacyHideNutrition: boolean;
  privacyHideFinance: boolean;
  privacyHideHealth: boolean;
  aiCoachConsentEnabled: boolean;
  womensHealthEnabled: boolean;
  pregnancyFlag: boolean;
  breastfeedingFlag: boolean;
  postpartumFlag: boolean;
  edSupportMode: boolean;
  medicalSupervision: boolean;
  under18Flag: boolean;
  onboardingCompleted: boolean;
  journeyStartDate: string;
  customXpThresholds: number[];
}

export interface Exercise {
  id: string;
  name: string;
  primaryMuscle: string;
  secondaryMuscles: string;
  equipment: string;
  loadType: 'DUMBBELL_PER_HAND' | 'DUMBBELL_TOTAL' | 'BARBELL_TOTAL' | 'MACHINE' | 'CABLE' | 'BODYWEIGHT' | 'BAND';
  isCompound: boolean;
  defaultRestSec: number;
  techniqueCues: string;
  commonMistakes: string;
  safetyNotes: string;
  alternatives: string;
  muscleGroup?: string;
  equipmentCategory?: string;
  difficulty?: string;
  movementPattern?: string;
  isCustom?: boolean;
}

export interface Exercise3DManifestEntry {
  exerciseId: string;
  displayName: string;
  primaryMuscle: string;
  secondaryMuscles: string;
  equipment: string;
  catalogOrigin: string;
  status: string;
  stage: string;
  hasAnimated3DModel: boolean;
  assetPath: string | null;
  thumbnailDrawableName: string | null;
  clipName: string | null;
  durationSec: number | null;
  defaultCameraPreset: 'THREE_QUARTER' | 'FRONT' | 'SIDE' | 'BACK' | null;
  cameraTargetY: number | null;
  fileSizeBytes: number | null;
  triangleCount: number | null;
  primaryMuscleMaterials: string[];
  secondaryMuscleMaterials: string[];
}

export interface WorkoutProgramExercise {
  exerciseId: string;
  sets: number;
  repRange: string;
  restSec: number;
  rirTarget: string;
  busySets?: number;
  notes?: string;
}

export interface WorkoutTemplate {
  id: string;
  programId: string;
  dayIndex: number;
  title: string;
  focus: string;
  estimatedMinutes: number;
  isRestOrRecovery?: boolean;
  exercises: WorkoutProgramExercise[];
}

export interface WorkoutProgram {
  id: string;
  name: string;
  daysPerWeek: number;
  level: string;
  goal: string;
  description: string;
  isPersonalized?: boolean;
  templates: WorkoutTemplate[];
}

export interface LoggedSet {
  id: string;
  exerciseId: string;
  exerciseName: string;
  setNumber: number;
  weightKg: number;
  reps: number;
  rir: number;
  isWarmup: boolean;
  completed: boolean;
  loadType: Exercise['loadType'];
}

export interface WorkoutSession {
  id: string;
  date: string;
  templateId: string;
  title: string;
  programName: string;
  mode: 'BEAST' | 'BUSY' | 'SURVIVAL';
  durationMinutes: number;
  totalVolumeKg: number;
  workingSets: number;
  notes: string;
  prsAchieved: number;
  completedAt: number;
  sets: LoggedSet[];
}

export interface PersonalRecord {
  id: string;
  exerciseId: string;
  exerciseName: string;
  weightKg: number;
  reps: number;
  estimated1RmKg: number;
  date: string;
  loadType: Exercise['loadType'];
}

export interface FoodItem {
  id: string;
  name: string;
  category: string;
  dietType: 'Veg' | 'Vegan' | 'Eggetarian' | 'Non-Veg';
  state: 'RAW' | 'COOKED' | 'READY';
  servingLabel: string;
  servingGrams: number;
  kcalPer100g: number;
  proteinPer100g: number;
  carbsPer100g: number;
  fatPer100g: number;
  fibrePer100g: number;
  cookedYieldMultiplier: number;
  estCostPer100gInr: number;
  allergens: string[];
  notes: string;
  isCustom?: boolean;
}

export interface MealLogItem {
  id: string;
  date: string;
  mealCategory: 'Breakfast' | 'Lunch' | 'Evening Snack' | 'Dinner' | 'Post-Workout';
  foodId: string;
  foodName: string;
  quantity: number;
  unit: string;
  grams: number;
  kcal: number;
  proteinG: number;
  carbsG: number;
  fatG: number;
  fibreG: number;
  estCostInr: number;
  timestamp: number;
}

export interface MealTemplate {
  id: string;
  name: string;
  mealCategory: string;
  dietType: 'Veg' | 'Vegan' | 'Eggetarian' | 'Non-Veg';
  prepTimeMin: number;
  isHouseholdOnly: boolean;
  isNoCook: boolean;
  isOfficeFriendly: boolean;
  items: {
    foodId: string;
    foodName: string;
    qty: number;
    unit: string;
    kcal: number;
    protein: number;
    carbs: number;
    fat: number;
    fibre: number;
  }[];
  totalKcal: number;
  totalProteinG: number;
  totalCarbsG: number;
  totalFatG: number;
  totalFibreG: number;
  estExtraCostInr: number;
  notes: string;
}

export interface CustomRecipe {
  id: string;
  name: string;
  servings: number;
  prepTimeMin: number;
  dietType: 'Veg' | 'Vegan' | 'Eggetarian' | 'Non-Veg';
  ingredients: {
    foodId: string;
    name: string;
    grams: number;
    kcal: number;
    proteinG: number;
    carbsG: number;
    fatG: number;
    fibreG: number;
  }[];
  instructions: string;
  totalKcal: number;
  totalProteinG: number;
  totalCarbsG: number;
  totalFatG: number;
  totalFibreG: number;
}

export interface DailyMetricLog {
  date: string;
  weightKg?: number;
  waistCm?: number;
  chestCm?: number;
  shouldersCm?: number;
  armsCm?: number;
  thighsCm?: number;
  hipsCm?: number;
  neckCm?: number;
  waterMl: number;
  steps: number;
  sleepHours?: number;
  energyScore?: number; // 1-5
  sorenessScore?: number; // 1-5
  stressScore?: number; // 1-5
  creatineTaken: boolean;
  notes?: string;
}

export interface InBodyReport {
  id: string;
  date: string;
  weightKg: number;
  skeletalMuscleMassKg: number;
  bodyFatMassKg: number;
  bodyFatPercent: number;
  visceralFatLevel: number;
  bmrKcal: number;
  score: number;
  notes: string;
}

export interface ProgressPhoto {
  id: string;
  date: string;
  pose: 'Front' | 'Side' | 'Back' | 'Flex';
  weightKg?: number;
  dataUrl: string;
  notes: string;
}

export interface HabitDefinition {
  id: string;
  name: string;
  category: string;
  isActive: boolean;
  orderIndex: number;
}

export interface HabitLog {
  id: string;
  date: string;
  habitId: string;
  completed: boolean;
}

export interface Challenge {
  id: string;
  title: string;
  category: string;
  durationDays: number;
  currentDay: number;
  xpReward: number;
  description: string;
  isActive: boolean;
  completed: boolean;
}

export interface RoadmapMilestone {
  id: string;
  weekLabel: string;
  title: string;
  target: string;
  category: string;
  completed: boolean;
}

export interface FinanceExpense {
  id: string;
  date: string;
  category: 'Protein' | 'Groceries' | 'Supplements' | 'Gym' | 'Gear' | 'Eating Out' | 'Transport' | 'Other';
  title: string;
  amountInr: number;
  isPlanned: boolean;
  notes: string;
}

export interface SupplementItem {
  id: string;
  name: string;
  dosage: string;
  timing: string;
  stockDaysLeft: number;
  monthlyCostInr: number;
  priority: 'Core' | 'Optional' | 'Situational';
  notes: string;
  takenToday: boolean;
}

export interface GroceryItem {
  id: string;
  name: string;
  category: string;
  quantity: string;
  estCostInr: number;
  checked: boolean;
  proteinRole: string;
}

export interface ScheduleBlock {
  id: string;
  dayType: 'Office' | 'WFH' | 'Weekend';
  startTime: string;
  endTime: string;
  title: string;
  category: string;
  notes: string;
}

export interface ActionPlanTask {
  id: string;
  phase: string;
  title: string;
  category: string;
  priority: 'High' | 'Medium' | 'Low';
  completed: boolean;
}

export interface GymBagItem {
  id: string;
  name: string;
  essential: boolean;
  checked: boolean;
}

export interface VisionBoardItem {
  id: string;
  type: 'GOAL' | 'WHY' | 'QUOTE' | 'FUTURE_LETTER';
  title: string;
  content: string;
  unlockDay: number;
  createdAt: string;
}

export interface JournalEntry {
  id: string;
  date: string;
  type: 'DAILY' | 'WEEKLY';
  mood: number;
  energy: number;
  motivation: number;
  stress: number;
  wins: string;
  struggles: string;
  gratitude: string;
  tomorrowFocus: string;
}

export interface DailyBriefingState {
  date: string;
  morningCompleted: boolean;
  eveningCompleted: boolean;
  missionOverrides: Record<string, boolean>;
  focusWord: string;
  reflectionNote: string;
}

export interface CultMembership {
  planName: string;
  centerName: string;
  startDate: string;
  endDate: string;
  totalCostInr: number;
  freezeDaysUsed: number;
  freezeDaysTotal: number;
  extensionDays: number;
  isFrozen: boolean;
  notes: string;
}

export interface CultAttendanceLog {
  id: string;
  date: string;
  centerName: string;
  sessionType: 'Strength' | 'HRX' | 'S&C' | 'Yoga' | 'Boxing' | 'Burn' | 'Dance' | 'Open Gym';
  durationMin: number;
  energyAfter: number;
  notes: string;
}

export interface CultClassPlan {
  id: string;
  date: string;
  time: string;
  className: string;
  format: 'HRX' | 'S&C' | 'Yoga' | 'Boxing' | 'Burn' | 'Dance';
  centerName: string;
  instructor: string;
  intensity: 'Low' | 'Moderate' | 'High';
  booked: boolean;
}

export interface GymEquipmentItem {
  id: string;
  name: string;
  category: string;
  available: boolean;
  busyAlternative: string;
}

export interface TrainerFeedback {
  id: string;
  date: string;
  trainerName: string;
  focus: string;
  note: string;
  actionItem: string;
}

export interface WomensHealthCycleLog {
  id: string;
  startDate: string;
  endDate?: string;
  symptoms: string[];
  flow: 'None' | 'Light' | 'Moderate' | 'Heavy';
  energyLevel: number;
  painLevel: number;
  notes: string;
}

export interface AchievementDefinition {
  id: string;
  title: string;
  description: string;
  category: 'Training' | 'Gym' | 'Nutrition' | 'Consistency' | 'Recovery' | 'Finance' | 'Milestone';
  rarity: 'Common' | 'Uncommon' | 'Rare' | 'Epic' | 'Legendary';
  xpReward: number;
  targetValue: number;
}

export interface UnlockedAchievement {
  id: string;
  unlockedAt: number;
  date: string;
}

export interface XpEvent {
  eventKey: string;
  amount: number;
  reason: string;
  date: string;
  timestamp: number;
}

export interface ChatMessage {
  id: string;
  role: 'user' | 'assistant';
  text: string;
  mode: 'OFFLINE' | 'AI';
  timestamp: number;
}

export interface TargetHistoryEntry {
  id: string;
  date: string;
  kcal: number;
  proteinG: number;
  carbsG: number;
  fatG: number;
  reason: string;
}

export interface BeastState {
  profile: UserProfile;
  exercises: Exercise[];
  programs: WorkoutProgram[];
  workouts: WorkoutSession[];
  personalRecords: PersonalRecord[];
  foods: FoodItem[];
  mealLogs: MealLogItem[];
  mealTemplates: MealTemplate[];
  recipes: CustomRecipe[];
  dailyMetrics: Record<string, DailyMetricLog>;
  inBodyReports: InBodyReport[];
  progressPhotos: ProgressPhoto[];
  habits: HabitDefinition[];
  habitLogs: Record<string, Record<string, boolean>>; // date -> habitId -> done
  challenges: Challenge[];
  roadmap: RoadmapMilestone[];
  expenses: FinanceExpense[];
  supplements: SupplementItem[];
  groceries: GroceryItem[];
  schedule: ScheduleBlock[];
  actionPlan: ActionPlanTask[];
  gymBag: GymBagItem[];
  visionBoard: VisionBoardItem[];
  journalEntries: JournalEntry[];
  briefings: Record<string, DailyBriefingState>;
  cultMembership: CultMembership;
  cultAttendance: CultAttendanceLog[];
  cultClasses: CultClassPlan[];
  gymEquipment: GymEquipmentItem[];
  trainerFeedback: TrainerFeedback[];
  womensHealthLogs: WomensHealthCycleLog[];
  unlockedAchievements: Record<string, UnlockedAchievement>;
  xpTotal: number;
  xpEvents: XpEvent[];
  chatMessages: ChatMessage[];
  targetHistory: TargetHistoryEntry[];
}
