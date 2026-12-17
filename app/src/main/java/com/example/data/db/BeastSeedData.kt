package com.example.data.db

/**
 * Reference-only catalog seeder (runs once with IGNORE conflict strategy;
 * NEVER overwrites user records or injects personal health measurements).
 */
object BeastSeedData {

    suspend fun seedReferenceDataIfNeeded(dao: BeastDao) {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(UserProfileEntity())
        }
        if (dao.getGoalsOnce() == null) {
            dao.upsertGoals(FitnessGoalsEntity())
        }
        if (dao.getSettingsOnce() == null) {
            dao.upsertSettings(AppSettingsEntity())
        }

        dao.insertExercisesIgnore(exercises())
        dao.insertProgramsIgnore(programs())
        dao.insertTemplatesIgnore(templates())
        dao.insertFoodsIgnore(foods())
        dao.insertMealTemplatesIgnore(mealTemplates())
        dao.insertHabitDefinitionsIgnore(habits())
        dao.insertKitchenAppliancesIgnore(appliances())
        if (dao.countGroceryItems() == 0) {
            dao.insertGroceryItemsIgnore(defaultGroceries())
        }
        if (dao.countSupplements() == 0) {
            dao.insertSupplementsIgnore(defaultSupplements())
        }
        dao.insertChallengesIgnore(defaultChallenges())
        dao.insertAchievementsIgnore(defaultAchievements())
        if (dao.countScheduleBlocks() == 0) {
            dao.insertScheduleBlocksIgnore(defaultSchedule())
        }
        dao.insertActionPlanTasksIgnore(defaultActionPlanTasks())
        dao.insertRoadmapMilestonesIgnore(defaultRoadmapMilestones())
        dao.insertRecipesIgnore(defaultRecipes())
        dao.insertReminderConfigsIgnore(defaultReminders())
        if (dao.countGymBagItems() == 0) {
            dao.insertGymBagItemsIgnore(defaultGymBagItems())
        }
        dao.insertPackagedFoodBarcodesIgnore(defaultPackagedBarcodes())
        LegacyDataReconciler.reconcileLegacyDefaultsIfNeeded(dao)
    }

    fun exercises(): List<ExerciseEntity> = (listOf(
        // PUSH / CHEST / SHOULDERS / TRICEPS
        ExerciseEntity(
            id = "incline_db_press",
            name = "Incline Dumbbell Press",
            primaryMuscle = "Upper Chest",
            secondaryMuscles = "Front Delts, Triceps",
            equipment = "Dumbbells & Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Set bench 25–30°. Retract shoulder blades, elbows ~45° from torso, lower dumbbells to upper chest stretch, press smoothly.",
            commonMistakes = "Bench angle too steep (45°+), flaring elbows to 90°, bouncing at bottom.",
            safetyNotes = "Stop immediately if sharp anterior shoulder pain appears. Use spotter or kick-up safely.",
            alternatives = "Incline Machine Press, Incline Smith Press"
        ),
        ExerciseEntity(
            id = "flat_machine_chest_press",
            name = "Flat Machine Chest Press",
            primaryMuscle = "Chest",
            secondaryMuscles = "Front Delts, Triceps",
            equipment = "Chest Press Machine",
            loadType = "MACHINE",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Align handles with mid-chest, keep chest tall and shoulders pinned back, controlled 2s eccentric.",
            commonMistakes = "Protracting shoulders forward at lockout, half-reps.",
            safetyNotes = "Do not compare weights across different machine brands.",
            alternatives = "Flat Dumbbell Press, Barbell Bench Press"
        ),
        ExerciseEntity(
            id = "seated_shoulder_press",
            name = "Seated Shoulder Press",
            primaryMuscle = "Shoulders",
            secondaryMuscles = "Triceps, Upper Chest",
            equipment = "Dumbbells / Machine",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Back support at 75–85°, elbows slightly forward in scapular plane, brace core, press to controlled lockout.",
            commonMistakes = "Excessive lower-back arching, slamming dumbbells overhead.",
            safetyNotes = "Lower weight if neck or lower back feels strained.",
            alternatives = "Machine Shoulder Press, Standing Overhead Press"
        ),
        ExerciseEntity(
            id = "cable_chest_fly",
            name = "Cable Chest Fly",
            primaryMuscle = "Chest",
            secondaryMuscles = "Front Delts",
            equipment = "Cable Crossover",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Soft bend in elbows, sweep arms together in a hugging arc, squeeze inner chest 1s.",
            commonMistakes = "Turning fly into a press, overstretching shoulders past comfortable range.",
            safetyNotes = "Keep shoulder joints packed; reduce weight if biceps tendon pulls.",
            alternatives = "Pec Deck Fly, Dumbbell Fly"
        ),
        ExerciseEntity(
            id = "db_lateral_raise",
            name = "Dumbbell Lateral Raise",
            primaryMuscle = "Lateral Delts",
            secondaryMuscles = "Upper Traps",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Slight forward torso lean, raise arms ~20° forward of torso to shoulder height, lead with elbows, control descent.",
            commonMistakes = "Swinging momentum, shrugging traps, lifting above shoulder height with internal rotation.",
            safetyNotes = "Use light-to-moderate weight for strict V-taper shoulder tension.",
            alternatives = "Cable Lateral Raise, Machine Lateral Raise"
        ),
        ExerciseEntity(
            id = "triceps_rope_pushdown",
            name = "Triceps Rope Pushdown",
            primaryMuscle = "Triceps",
            secondaryMuscles = "Forearms",
            equipment = "Cable Stack",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Pin elbows tight to ribs, extend down and slightly apart at bottom, full control on return.",
            commonMistakes = "Swinging shoulders forward, letting elbows drift forward and up.",
            safetyNotes = "Avoid snapping elbow joints at full lockout.",
            alternatives = "Straight Bar Pushdown, Dips"
        ),
        ExerciseEntity(
            id = "overhead_triceps_ext",
            name = "Overhead Triceps Extension",
            primaryMuscle = "Triceps",
            secondaryMuscles = "Core",
            equipment = "Cable / Dumbbell",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Keep elbows pointing up/forward, stretch triceps long head behind head, extend smoothly.",
            commonMistakes = "Flaring elbows wide, hyperextending lower back.",
            safetyNotes = "Warm up elbows thoroughly; stop if elbow tendon feels sharp pain.",
            alternatives = "Dumbbell Overhead Extension, EZ-Bar Skullcrusher"
        ),
        // PULL / BACK / REAR DELTS / BICEPS
        ExerciseEntity(
            id = "lat_pulldown",
            name = "Lat Pulldown",
            primaryMuscle = "Lats",
            secondaryMuscles = "Biceps, Mid Back",
            equipment = "Cable Pulldown",
            loadType = "MACHINE",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Grip just outside shoulder width, chest lifted, drive elbows down toward hips to upper chest.",
            commonMistakes = "Leaning far back into a row, pulling behind neck, shrugging shoulders.",
            safetyNotes = "Never pull behind the neck; focus on full lat stretch at top.",
            alternatives = "Assisted Pull-Up, Neutral-Grip Pulldown"
        ),
        ExerciseEntity(
            id = "chest_supported_row",
            name = "Chest-Supported Row",
            primaryMuscle = "Upper Back",
            secondaryMuscles = "Lats, Rear Delts, Biceps",
            equipment = "Row Machine / Incline Bench",
            loadType = "MACHINE",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Keep chest glued to pad, pull elbows back squeezing shoulder blades together, pause 1s.",
            commonMistakes = "Lifting chest off pad using momentum, rushing eccentric.",
            safetyNotes = "Great spine-sparing horizontal pull for corporate desk posture.",
            alternatives = "Seated Cable Row, Dumbbell Bench Row"
        ),
        ExerciseEntity(
            id = "single_arm_cable_pulldown",
            name = "Single-Arm Cable Pulldown",
            primaryMuscle = "Lats",
            secondaryMuscles = "Biceps, Core",
            equipment = "Single Cable Handle",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 90,
            techniqueCues = "Kneel or sit tall, pull elbow tight to your flank in an arc, pause at full lat contraction.",
            commonMistakes = "Rotating torso excessively, curling with wrist.",
            safetyNotes = "Balances left-right lat asymmetries effectively.",
            alternatives = "Straight-Arm Pulldown, Single-Arm Dumbbell Row"
        ),
        ExerciseEntity(
            id = "reverse_pec_deck",
            name = "Reverse Pec Deck",
            primaryMuscle = "Rear Delts",
            secondaryMuscles = "Rhomboids, Mid Traps",
            equipment = "Pec Deck Machine",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Chest firmly against pad, neutral grip, sweep arms outward focusing on rear shoulder sweep, avoid shrugging.",
            commonMistakes = "Pinching traps excessively or using torso swing.",
            safetyNotes = "Builds 3D shoulders and offsets hunched office posture.",
            alternatives = "Face Pull, Bent-Over Rear Delt Fly"
        ),
        ExerciseEntity(
            id = "incline_db_curl",
            name = "Incline Dumbbell Curl",
            primaryMuscle = "Biceps",
            secondaryMuscles = "Forearms",
            equipment = "Dumbbells & Incline Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Bench at 45–60°, let arms hang straight down behind torso for long-head stretch, curl with supinated wrist.",
            commonMistakes = "Swinging elbows forward, shrugging shoulders.",
            safetyNotes = "Keep stretch comfortable for front shoulder.",
            alternatives = "Behind-the-Back Cable Curl, Standing Dumbbell Curl"
        ),
        ExerciseEntity(
            id = "hammer_curl",
            name = "Hammer Curl",
            primaryMuscle = "Biceps",
            secondaryMuscles = "Brachialis, Forearms",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Neutral palms-in grip, elbows stationary at sides, curl smoothly and lower under 2s control.",
            commonMistakes = "Using hip heave or swinging torso.",
            safetyNotes = "Builds arm thickness and forearm strength cleanly.",
            alternatives = "Rope Cable Hammer Curl, Reverse EZ Curl"
        ),
        // LEGS / CORE / UPPER / LOWER EXTRAS
        ExerciseEntity(
            id = "leg_press_hack_squat",
            name = "Leg Press / Hack Squat",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Adductors",
            equipment = "Leg Press / Hack Machine",
            loadType = "MACHINE",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Feet shoulder-width, knees track over toes, lower deep without lower back peeling off pad, press smoothly without locking knees harshly.",
            commonMistakes = "Butt curling off seat (butt wink), hyperextending knees at top.",
            safetyNotes = "NEVER lock knees violently under heavy load; engage safety stops.",
            alternatives = "Goblet Squat, Barbell Back Squat, Bulgarian Split Squat"
        ),
        ExerciseEntity(
            id = "romanian_deadlift",
            name = "Romanian Deadlift",
            primaryMuscle = "Hamstrings",
            secondaryMuscles = "Glutes, Lower Back",
            equipment = "Barbell / Dumbbells",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Soft knees, brace core, push hips straight back keeping bar shaved close to thighs/shins until strong hamstring stretch, drive hips forward.",
            commonMistakes = "Rounding lower back, squatting knees forward, drifting bar away from body.",
            safetyNotes = "Stop immediately on sharp lumbar pain; prioritize hip hinge control over ego weight.",
            alternatives = "Dumbbell RDL, 45° Back Extension"
        ),
        ExerciseEntity(
            id = "leg_extension",
            name = "Leg Extension",
            primaryMuscle = "Quads",
            secondaryMuscles = "None",
            equipment = "Leg Extension Machine",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Align knee joint with machine pivot, hold handles, extend smoothly with 1s squeeze at top, controlled 2s lower.",
            commonMistakes = "Kicking weight up explosively, lifting hips off seat.",
            safetyNotes = "Adjust shin pad just above ankles; stop if anterior knee pain spikes.",
            alternatives = "Sissy Squat (Assisted), Split Squat"
        ),
        ExerciseEntity(
            id = "seated_leg_curl",
            name = "Seated Leg Curl",
            primaryMuscle = "Hamstrings",
            secondaryMuscles = "Calves",
            equipment = "Seated Leg Curl Machine",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Lock lap pad firmly over thighs, align knees with axis, curl all the way back, slow controlled return.",
            commonMistakes = "Loose lap pad causing hip lift, partial range.",
            safetyNotes = "Superior hamstring stretch when seated vs lying.",
            alternatives = "Lying Leg Curl, Swiss Ball Hamstring Curl"
        ),
        ExerciseEntity(
            id = "standing_calf_raise",
            name = "Standing Calf Raise",
            primaryMuscle = "Calves",
            secondaryMuscles = "None",
            equipment = "Calf Machine / Smith",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Full 2-second pause in deep bottom stretch, drive high onto balls of feet, hold 1s at top.",
            commonMistakes = "Bouncing quickly on Achilles tendon.",
            safetyNotes = "Pause at bottom removes elastic rebound for true calf hypertrophy.",
            alternatives = "Leg Press Calf Press, Single-Leg Dumbbell Calf Raise"
        ),
        ExerciseEntity(
            id = "cable_crunch",
            name = "Cable Crunch",
            primaryMuscle = "Abs",
            secondaryMuscles = "Obliques",
            equipment = "Cable Rope",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Kneel tall, hold rope by temples, flex thoracic spine curling ribs down toward pelvis, keep hips stationary.",
            commonMistakes = "Sitting hips back onto heels instead of flexing abs, pulling with arms.",
            safetyNotes = "Use smooth spinal flexion; zero jerking.",
            alternatives = "Weighted Decline Crunch, Ab Wheel Rollout"
        ),
        ExerciseEntity(
            id = "incline_machine_press",
            name = "Incline Machine Press",
            primaryMuscle = "Upper Chest",
            secondaryMuscles = "Front Delts, Triceps",
            equipment = "Incline Chest Machine",
            loadType = "MACHINE",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Seat set so handles align with upper chest, scapulae retracted, smooth press to near lockout.",
            commonMistakes = "Shrugging shoulders up toward ears.",
            safetyNotes = "High stability allows safe progression near 1–2 RIR.",
            alternatives = "Incline Dumbbell Press, Incline Barbell Press"
        ),
        ExerciseEntity(
            id = "seated_cable_row",
            name = "Seated Cable Row",
            primaryMuscle = "Mid Back",
            secondaryMuscles = "Lats, Rear Delts, Biceps",
            equipment = "Cable Row",
            loadType = "MACHINE",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Tall torso, pull handle toward lower ribs/navel, squeeze scapulae, allow full controlled forward protraction on eccentric.",
            commonMistakes = "Rocking torso wildly back and forth.",
            safetyNotes = "Keep lumbar spine neutral throughout.",
            alternatives = "Chest-Supported Row, Dumbbell Row"
        ),
        ExerciseEntity(
            id = "pec_deck_fly",
            name = "Pec Deck Fly",
            primaryMuscle = "Chest",
            secondaryMuscles = "Front Delts",
            equipment = "Pec Deck Machine",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Chest high, slight elbow bend, sweep arms cleanly across chest, hold peak squeeze 1s.",
            commonMistakes = "Slouching shoulders forward.",
            safetyNotes = "Keep seat height aligned so wrists stay below shoulder level.",
            alternatives = "Cable Chest Fly, Dumbbell Fly"
        ),
        ExerciseEntity(
            id = "cable_lateral_raise",
            name = "Cable Lateral Raise",
            primaryMuscle = "Lateral Delts",
            secondaryMuscles = "Upper Traps",
            equipment = "Single Cable",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Set pulley at wrist height, stand sideways, raise arm smoothly in scapular plane to shoulder height.",
            commonMistakes = "Jerking cable from hip, leaning away excessively.",
            safetyNotes = "Constant tension across the entire arc for Greek God delt width.",
            alternatives = "Dumbbell Lateral Raise, Machine Lateral Raise"
        ),
        ExerciseEntity(
            id = "preacher_curl",
            name = "Preacher Curl",
            primaryMuscle = "Biceps",
            secondaryMuscles = "Brachialis, Forearms",
            equipment = "Preacher Bench / Machine",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Upper arms flat on pad, curl smoothly, lower slowly stopping just shy of violent elbow snap.",
            commonMistakes = "Lifting elbows off pad or dropping weight fast at bottom.",
            safetyNotes = "Control the bottom 20% strictly to protect distal biceps tendon.",
            alternatives = "EZ-Bar Curl, Spider Curl"
        ),
        ExerciseEntity(
            id = "hip_thrust",
            name = "Hip Thrust",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Hamstrings, Core",
            equipment = "Barbell / Machine",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Upper back on bench, shins vertical at top, chin tucked, drive hips to full horizontal extension squeezing glutes.",
            commonMistakes = "Hyperextending lower back instead of posterior pelvic tilt.",
            safetyNotes = "Use a thick bar pad for hip comfort.",
            alternatives = "Glute Bridge, Bulgarian Split Squat"
        ),
        ExerciseEntity(
            id = "seated_calf_raise",
            name = "Seated Calf Raise",
            primaryMuscle = "Calves",
            secondaryMuscles = "Soleus",
            equipment = "Seated Calf Machine",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Deep bottom stretch pause 2s, full rise and 1s hold at peak.",
            commonMistakes = "Bouncing reps too fast.",
            safetyNotes = "Targets soleus muscle for fuller lower-leg look.",
            alternatives = "Standing Calf Raise"
        ),
        ExerciseEntity(
            id = "reverse_crunch",
            name = "Reverse Crunch",
            primaryMuscle = "Abs",
            secondaryMuscles = "Hip Flexors",
            equipment = "Bench / Mat",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Grip bench behind head, curl pelvis and lower back smoothly off bench toward ribs, lower slowly without swinging legs.",
            commonMistakes = "Just swinging legs up and down without curling pelvis.",
            safetyNotes = "Keep lower back pressed down on descent.",
            alternatives = "Hanging Knee Raise, Captain's Chair Leg Raise"
        )
    ) + UniversalExerciseCatalog.additional69Exercises()).map { ex ->
        val m = com.example.core.ExerciseTrackingTypes.manifestById[ex.id]
        val resolvedType = m?.trackingType ?: com.example.core.ExerciseTrackingTypes.resolveForExercise(ex)
        ex.copy(
            trackingType = resolvedType.key,
            defaultDurationSec = m?.defaultDurationSec ?: com.example.core.ExerciseTrackingTypes.defaultDurationFor(ex.id, resolvedType),
            isUnilateral = m?.isUnilateral ?: com.example.core.ExerciseTrackingTypes.defaultUnilateralFor(ex.id, resolvedType)
        )
    }

    fun programs(): List<WorkoutProgramEntity> = listOf(
        WorkoutProgramEntity(
            id = "greek_god_5day",
            name = "Greek God 5-Day Hybrid",
            daysPerWeek = 5,
            description = "Primary blueprint: Mon Push, Tue Pull, Wed Legs/Core, Thu Optional Cardio/Mobility, Fri Upper, Sat Lower/Aesthetics, Sun Rest."
        ),
        WorkoutProgramEntity(
            id = "full_body_3day",
            name = "3-Day Full Body Fallback",
            daysPerWeek = 3,
            description = "Busy corporate weeks fallback: Mon, Wed, Fri high-efficiency full-body sessions covering every major muscle."
        ),
        WorkoutProgramEntity(
            id = "upper_lower_4day",
            name = "4-Day Upper / Lower",
            daysPerWeek = 4,
            description = "Balanced 4-day split: Mon Upper, Tue Lower, Thu Upper, Fri Lower with extra recovery days."
        ),
        WorkoutProgramEntity(
            id = "ppl_6day",
            name = "6-Day Push / Pull / Legs",
            daysPerWeek = 6,
            description = "High-ambition 6-day PPL when sleep, protein, and recovery are consistently strong."
        )
    )

    private fun exJson(vararg items: TupleEx): String {
        return items.joinToString(prefix = "[", postfix = "]") { t ->
            """{"exerciseId":"${t.id}","sets":${t.sets},"repMin":${t.repMin},"repMax":${t.repMax},"restSec":${t.restSec},"priority":${t.priority}}"""
        }
    }

    private data class TupleEx(
        val id: String,
        val sets: Int,
        val repMin: Int,
        val repMax: Int,
        val restSec: Int,
        val priority: Int // 1 = core compound (Survival/Busy), 2 = Busy included, 3 = Beast full
    )

    fun templates(): List<WorkoutTemplateEntity> = listOf(
        // 5-DAY GREEK GOD HYBRID (Exact Section 9 Table)
        WorkoutTemplateEntity(
            id = "gg_mon_push",
            programId = "greek_god_5day",
            dayOfWeek = 1,
            title = "Monday — Push",
            subtitle = "Upper Chest, Shoulders, Lateral Delts & Triceps",
            exercisesJson = exJson(
                TupleEx("incline_db_press", 3, 8, 12, 150, 1),
                TupleEx("flat_machine_chest_press", 3, 8, 12, 150, 1),
                TupleEx("seated_shoulder_press", 2, 8, 12, 150, 2),
                TupleEx("cable_chest_fly", 2, 12, 15, 75, 3),
                TupleEx("db_lateral_raise", 3, 12, 20, 75, 1),
                TupleEx("triceps_rope_pushdown", 2, 10, 15, 75, 2),
                TupleEx("overhead_triceps_ext", 2, 10, 15, 75, 3)
            )
        ),
        WorkoutTemplateEntity(
            id = "gg_tue_pull",
            programId = "greek_god_5day",
            dayOfWeek = 2,
            title = "Tuesday — Pull",
            subtitle = "Wide Lats (V-Taper), Upper Back, Rear Delts & Biceps",
            exercisesJson = exJson(
                TupleEx("lat_pulldown", 3, 8, 12, 150, 1),
                TupleEx("chest_supported_row", 3, 8, 12, 150, 1),
                TupleEx("single_arm_cable_pulldown", 2, 10, 15, 90, 3),
                TupleEx("reverse_pec_deck", 3, 12, 20, 75, 1),
                TupleEx("incline_db_curl", 2, 10, 15, 75, 2),
                TupleEx("hammer_curl", 2, 10, 15, 75, 3)
            )
        ),
        WorkoutTemplateEntity(
            id = "gg_wed_legs",
            programId = "greek_god_5day",
            dayOfWeek = 3,
            title = "Wednesday — Legs & Core",
            subtitle = "Quads, Hamstrings, Calves & Abs",
            exercisesJson = exJson(
                TupleEx("leg_press_hack_squat", 3, 8, 12, 180, 1),
                TupleEx("romanian_deadlift", 3, 8, 12, 180, 1),
                TupleEx("leg_extension", 2, 12, 15, 75, 2),
                TupleEx("seated_leg_curl", 2, 10, 15, 75, 2),
                TupleEx("standing_calf_raise", 3, 12, 20, 60, 3),
                TupleEx("cable_crunch", 3, 12, 15, 60, 1)
            )
        ),
        WorkoutTemplateEntity(
            id = "gg_thu_cardio",
            programId = "greek_god_5day",
            dayOfWeek = 4,
            title = "Thursday — Optional Cardio & Mobility",
            subtitle = "Incline Walk 15–20m, Cycling 10m, Hip 5m & Shoulder Mobility 5m (or full Rest if needed)",
            isOptionalCardio = true,
            exercisesJson = "[]"
        ),
        WorkoutTemplateEntity(
            id = "gg_fri_upper",
            programId = "greek_god_5day",
            dayOfWeek = 5,
            title = "Friday — Upper",
            subtitle = "Upper Chest, Lats, Mid Back, Lateral Delts & Arms",
            exercisesJson = exJson(
                TupleEx("incline_machine_press", 3, 8, 12, 150, 1),
                TupleEx("lat_pulldown", 3, 8, 12, 150, 1),
                TupleEx("seated_cable_row", 3, 8, 12, 150, 2),
                TupleEx("pec_deck_fly", 2, 12, 15, 75, 3),
                TupleEx("cable_lateral_raise", 3, 12, 20, 75, 1),
                TupleEx("preacher_curl", 2, 10, 15, 75, 2),
                TupleEx("overhead_triceps_ext", 2, 10, 15, 75, 3)
            )
        ),
        WorkoutTemplateEntity(
            id = "gg_sat_lower_aesthetics",
            programId = "greek_god_5day",
            dayOfWeek = 6,
            title = "Saturday — Lower & Aesthetics",
            subtitle = "Quads, Glutes, Hamstrings, Calves, Delts, Arms & Core",
            exercisesJson = exJson(
                TupleEx("leg_press_hack_squat", 3, 8, 12, 180, 1),
                TupleEx("hip_thrust", 2, 10, 12, 150, 2),
                TupleEx("seated_leg_curl", 3, 10, 15, 75, 1),
                TupleEx("seated_calf_raise", 3, 12, 20, 60, 3),
                TupleEx("db_lateral_raise", 3, 12, 20, 75, 1),
                TupleEx("reverse_pec_deck", 2, 12, 20, 75, 2),
                TupleEx("hammer_curl", 2, 10, 15, 75, 3),
                TupleEx("triceps_rope_pushdown", 2, 10, 15, 75, 3),
                TupleEx("reverse_crunch", 2, 12, 15, 60, 2)
            )
        ),
        WorkoutTemplateEntity(
            id = "gg_sun_rest",
            programId = "greek_god_5day",
            dayOfWeek = 7,
            title = "Sunday — Rest, Meal Prep & Review",
            subtitle = "Leisure walking, Sunday chana/dal/soya prep, weekly discipline & trend review",
            isRestDay = true,
            exercisesJson = "[]"
        ),
        // 3-DAY FULL BODY FALLBACK
        WorkoutTemplateEntity(
            id = "fb_mon",
            programId = "full_body_3day",
            dayOfWeek = 1,
            title = "Full Body A",
            subtitle = "Incline Press, Lat Pulldown, Leg Press, Lateral Raise & Cable Crunch",
            exercisesJson = exJson(
                TupleEx("incline_db_press", 3, 8, 12, 150, 1),
                TupleEx("lat_pulldown", 3, 8, 12, 150, 1),
                TupleEx("leg_press_hack_squat", 3, 8, 12, 180, 1),
                TupleEx("db_lateral_raise", 3, 12, 20, 75, 2),
                TupleEx("cable_crunch", 2, 12, 15, 60, 3)
            )
        ),
        WorkoutTemplateEntity(
            id = "fb_wed",
            programId = "full_body_3day",
            dayOfWeek = 3,
            title = "Full Body B",
            subtitle = "Flat Press, Chest-Supported Row, RDL, Reverse Pec Deck & Arms",
            exercisesJson = exJson(
                TupleEx("flat_machine_chest_press", 3, 8, 12, 150, 1),
                TupleEx("chest_supported_row", 3, 8, 12, 150, 1),
                TupleEx("romanian_deadlift", 3, 8, 12, 180, 1),
                TupleEx("reverse_pec_deck", 3, 12, 20, 75, 2),
                TupleEx("hammer_curl", 2, 10, 15, 75, 3),
                TupleEx("triceps_rope_pushdown", 2, 10, 15, 75, 3)
            )
        ),
        WorkoutTemplateEntity(
            id = "fb_fri",
            programId = "full_body_3day",
            dayOfWeek = 5,
            title = "Full Body C",
            subtitle = "Shoulder Press, Seated Row, Hip Thrust, Leg Curl & Cable Lateral",
            exercisesJson = exJson(
                TupleEx("seated_shoulder_press", 3, 8, 12, 150, 1),
                TupleEx("seated_cable_row", 3, 8, 12, 150, 1),
                TupleEx("hip_thrust", 3, 10, 12, 150, 1),
                TupleEx("seated_leg_curl", 2, 10, 15, 75, 2),
                TupleEx("cable_lateral_raise", 3, 12, 20, 75, 2)
            )
        ),
        // 4-DAY UPPER / LOWER
        WorkoutTemplateEntity(
            id = "ul_mon_upper1",
            programId = "upper_lower_4day",
            dayOfWeek = 1,
            title = "Upper A",
            subtitle = "Pressing, Vertical Pull, Row, Lateral Delts & Arms",
            exercisesJson = exJson(
                TupleEx("incline_db_press", 3, 8, 12, 150, 1),
                TupleEx("lat_pulldown", 3, 8, 12, 150, 1),
                TupleEx("seated_cable_row", 3, 8, 12, 150, 2),
                TupleEx("db_lateral_raise", 3, 12, 20, 75, 1),
                TupleEx("triceps_rope_pushdown", 2, 10, 15, 75, 3),
                TupleEx("incline_db_curl", 2, 10, 15, 75, 3)
            )
        ),
        WorkoutTemplateEntity(
            id = "ul_tue_lower1",
            programId = "upper_lower_4day",
            dayOfWeek = 2,
            title = "Lower A",
            subtitle = "Quads, Hamstrings, Calves & Abs",
            exercisesJson = exJson(
                TupleEx("leg_press_hack_squat", 3, 8, 12, 180, 1),
                TupleEx("romanian_deadlift", 3, 8, 12, 180, 1),
                TupleEx("leg_extension", 2, 12, 15, 75, 2),
                TupleEx("standing_calf_raise", 3, 12, 20, 60, 2),
                TupleEx("cable_crunch", 3, 12, 15, 60, 1)
            )
        ),
        WorkoutTemplateEntity(
            id = "ul_thu_upper2",
            programId = "upper_lower_4day",
            dayOfWeek = 4,
            title = "Upper B",
            subtitle = "Machine Press, Chest-Supported Row, Rear Delts & Arms",
            exercisesJson = exJson(
                TupleEx("flat_machine_chest_press", 3, 8, 12, 150, 1),
                TupleEx("chest_supported_row", 3, 8, 12, 150, 1),
                TupleEx("seated_shoulder_press", 2, 8, 12, 150, 2),
                TupleEx("reverse_pec_deck", 3, 12, 20, 75, 1),
                TupleEx("hammer_curl", 2, 10, 15, 75, 3),
                TupleEx("overhead_triceps_ext", 2, 10, 15, 75, 3)
            )
        ),
        WorkoutTemplateEntity(
            id = "ul_fri_lower2",
            programId = "upper_lower_4day",
            dayOfWeek = 5,
            title = "Lower B",
            subtitle = "Hip Thrust, Leg Curl, Quads, Calves & Reverse Crunch",
            exercisesJson = exJson(
                TupleEx("hip_thrust", 3, 10, 12, 150, 1),
                TupleEx("seated_leg_curl", 3, 10, 15, 75, 1),
                TupleEx("leg_press_hack_squat", 2, 8, 12, 180, 2),
                TupleEx("seated_calf_raise", 3, 12, 20, 60, 2),
                TupleEx("reverse_crunch", 3, 12, 15, 60, 1)
            )
        ),
        // 6-DAY PPL
        WorkoutTemplateEntity(
            id = "ppl_push1", programId = "ppl_6day", dayOfWeek = 1, title = "Push A",
            subtitle = "Upper Chest, Shoulders & Triceps",
            exercisesJson = exJson(
                TupleEx("incline_db_press", 3, 8, 12, 150, 1),
                TupleEx("flat_machine_chest_press", 3, 8, 12, 150, 1),
                TupleEx("db_lateral_raise", 3, 12, 20, 75, 1),
                TupleEx("triceps_rope_pushdown", 3, 10, 15, 75, 2)
            )
        ),
        WorkoutTemplateEntity(
            id = "ppl_pull1", programId = "ppl_6day", dayOfWeek = 2, title = "Pull A",
            subtitle = "Lats, Mid Back, Rear Delts & Biceps",
            exercisesJson = exJson(
                TupleEx("lat_pulldown", 3, 8, 12, 150, 1),
                TupleEx("chest_supported_row", 3, 8, 12, 150, 1),
                TupleEx("reverse_pec_deck", 3, 12, 20, 75, 1),
                TupleEx("incline_db_curl", 3, 10, 15, 75, 2)
            )
        ),
        WorkoutTemplateEntity(
            id = "ppl_legs1", programId = "ppl_6day", dayOfWeek = 3, title = "Legs A",
            subtitle = "Quads, Hamstrings, Calves & Abs",
            exercisesJson = exJson(
                TupleEx("leg_press_hack_squat", 3, 8, 12, 180, 1),
                TupleEx("romanian_deadlift", 3, 8, 12, 180, 1),
                TupleEx("standing_calf_raise", 3, 12, 20, 60, 2),
                TupleEx("cable_crunch", 3, 12, 15, 60, 2)
            )
        ),
        WorkoutTemplateEntity(
            id = "ppl_push2", programId = "ppl_6day", dayOfWeek = 4, title = "Push B",
            subtitle = "Incline Machine, Shoulder Press, Cable Fly & Triceps",
            exercisesJson = exJson(
                TupleEx("incline_machine_press", 3, 8, 12, 150, 1),
                TupleEx("seated_shoulder_press", 3, 8, 12, 150, 1),
                TupleEx("cable_lateral_raise", 3, 12, 20, 75, 1),
                TupleEx("overhead_triceps_ext", 3, 10, 15, 75, 2)
            )
        ),
        WorkoutTemplateEntity(
            id = "ppl_pull2", programId = "ppl_6day", dayOfWeek = 5, title = "Pull B",
            subtitle = "Seated Row, Single-Arm Pulldown, Rear Delts & Hammer Curl",
            exercisesJson = exJson(
                TupleEx("seated_cable_row", 3, 8, 12, 150, 1),
                TupleEx("single_arm_cable_pulldown", 3, 10, 15, 90, 1),
                TupleEx("reverse_pec_deck", 3, 12, 20, 75, 2),
                TupleEx("hammer_curl", 3, 10, 15, 75, 2)
            )
        ),
        WorkoutTemplateEntity(
            id = "ppl_legs2", programId = "ppl_6day", dayOfWeek = 6, title = "Legs B",
            subtitle = "Hip Thrust, Leg Curl, Leg Extension & Reverse Crunch",
            exercisesJson = exJson(
                TupleEx("hip_thrust", 3, 10, 12, 150, 1),
                TupleEx("seated_leg_curl", 3, 10, 15, 75, 1),
                TupleEx("leg_extension", 3, 12, 15, 75, 2),
                TupleEx("reverse_crunch", 3, 12, 15, 60, 2)
            )
        )
    )

    /** Indian Household Food Database with exact Section 14 anchors + IFCT/USDA estimates */
    fun foods(): List<FoodItemEntity> = listOf(
        // Exact Section 14 Anchors (all editable by user)
        FoodItemEntity("large_egg", "Large Whole Egg (Boiled/Raw)", "Protein", true, "FAMILY", "piece", 50.0, false, 1.0, 144.0, 12.6, 0.7, 9.6, 0.0, 150.0, "Spec Ref (72 kcal, 6.3g P/egg)", true),
        FoodItemEntity("egg_white", "Egg White (Large)", "Protein", true, "FAMILY", "piece", 33.0, false, 1.0, 52.0, 10.9, 0.7, 0.2, 0.0, 220.0, "USDA Est (17 kcal, 3.6g P/white)"),
        FoodItemEntity("dry_soya_chunks", "Soya Chunks (Dry)", "Protein", true, "FAMILY", "g", 1.0, true, 3.0, 345.0, 52.0, 33.0, 0.5, 13.0, 180.0, "Spec Ref (345 kcal, 52g P/100g)", true),
        FoodItemEntity("milk_toned", "Milk (Toned / Standard)", "Dairy", true, "FAMILY", "ml", 1.0, false, 1.0, 60.0, 3.2, 4.8, 3.0, 0.0, 66.0, "Spec Ref (60 kcal, 3.2g P/100ml)", true),
        FoodItemEntity("dry_dal_mixed", "Dal — Toor / Moong / Masoor (Dry)", "Pulses", true, "FAMILY", "g", 1.0, true, 2.8, 350.0, 24.0, 60.0, 1.5, 11.0, 150.0, "Spec Ref (350 kcal, 24g P/100g)", true),
        FoodItemEntity("curd_dahi", "Curd / Dahi (Homemade)", "Dairy", true, "FAMILY", "g", 1.0, false, 1.0, 60.0, 3.5, 4.7, 3.1, 0.0, 80.0, "Spec Ref (60 kcal, 3.5g P/100g)", true),
        FoodItemEntity("cooked_chana", "Chana / Chickpeas (Cooked)", "Pulses", true, "FAMILY", "g", 1.0, false, 2.2, 164.0, 8.9, 27.4, 2.6, 7.6, 110.0, "Spec Ref (164 kcal, 8.9g P/100g)", true),
        FoodItemEntity("cooked_rice", "White Rice (Cooked)", "Carbs", true, "FAMILY", "g", 1.0, false, 2.7, 130.0, 2.7, 28.2, 0.3, 0.4, 60.0, "Spec Ref (130 kcal, 2.7g P/100g)", true),
        FoodItemEntity("peanuts_raw", "Peanuts (Raw / Dry Roasted)", "Fats & Nuts", true, "FAMILY", "g", 1.0, true, 1.0, 570.0, 26.0, 16.0, 49.0, 8.5, 160.0, "Spec Ref (570 kcal, 26g P/100g)", true),
        FoodItemEntity("banana", "Banana (Peeled)", "Fruit", true, "FAMILY", "g", 1.0, false, 1.0, 89.0, 1.1, 22.8, 0.3, 2.6, 60.0, "Spec Ref (89 kcal, 1.1g P/100g)", true),
        FoodItemEntity("cooking_oil", "Cooking Oil (Measured)", "Fats", true, "FAMILY", "g", 1.0, false, 1.0, 900.0, 0.0, 0.0, 100.0, 0.0, 160.0, "Spec Ref (9 kcal/1g)"),

        // Additional Household & Indian Foods (IFCT / USDA Labelled Estimates)
        FoodItemEntity("roasted_chana", "Roasted Chana (Bhuna Chana)", "Protein Snack", true, "FAMILY", "g", 1.0, false, 1.0, 369.0, 22.0, 58.0, 5.2, 12.5, 140.0, "IFCT Est", true),
        FoodItemEntity("chana_sattu", "Chana Sattu (Roasted Gram Flour)", "Protein Snack", false, "PERSONAL", "g", 1.0, true, 1.0, 380.0, 22.0, 60.0, 5.5, 11.0, 160.0, "IFCT Est"),
        FoodItemEntity("roti_wheat", "Wheat Roti / Chapati (1 medium ~35g)", "Carbs", true, "FAMILY", "piece", 35.0, false, 1.0, 297.0, 9.6, 56.0, 3.7, 9.0, 55.0, "IFCT Est (~104 kcal/roti)"),
        FoodItemEntity("cooked_dal_katori", "Cooked Dal (Medium Thick)", "Pulses", true, "FAMILY", "g", 1.0, false, 1.0, 125.0, 8.5, 21.0, 1.2, 3.9, 60.0, "IFCT Est"),
        FoodItemEntity("rajma_cooked", "Rajma / Kidney Beans (Cooked)", "Pulses", false, "FAMILY", "g", 1.0, false, 2.3, 127.0, 8.7, 22.8, 0.5, 6.4, 150.0, "USDA Est"),
        FoodItemEntity("urad_dal_dry", "Urad Dal (Dry)", "Pulses", false, "FAMILY", "g", 1.0, true, 2.7, 341.0, 25.0, 59.0, 1.6, 11.8, 170.0, "IFCT Est"),
        FoodItemEntity("paneer_lowfat", "Paneer (Standard Homemade/Dairy)", "Protein", false, "PERSONAL", "g", 1.0, false, 1.0, 265.0, 18.3, 3.4, 20.8, 0.0, 420.0, "IFCT Est"),
        FoodItemEntity("tofu_firm", "Tofu (Firm Soya Paneer)", "Protein", false, "PERSONAL", "g", 1.0, false, 1.0, 120.0, 14.0, 2.5, 6.0, 1.0, 320.0, "USDA Est"),
        FoodItemEntity("chicken_breast_raw", "Chicken Breast (Boneless, Raw)", "Protein", false, "PERSONAL", "g", 1.0, true, 0.75, 120.0, 23.0, 0.0, 2.6, 0.0, 300.0, "USDA Est"),
        FoodItemEntity("fish_rohu_raw", "Rohu / Lean Fish (Raw)", "Protein", false, "PERSONAL", "g", 1.0, true, 0.8, 115.0, 20.0, 0.0, 3.5, 0.0, 280.0, "IFCT Est"),
        FoodItemEntity("oats_rolled", "Rolled Oats (Dry)", "Carbs", false, "PERSONAL", "g", 1.0, true, 2.5, 389.0, 16.9, 66.3, 6.9, 10.6, 180.0, "USDA Est"),
        FoodItemEntity("poha_cooked", "Kanda Poha (Cooked)", "Breakfast", false, "FAMILY", "g", 1.0, false, 1.0, 158.0, 3.2, 28.5, 3.5, 2.2, 70.0, "IFCT Est"),
        FoodItemEntity("upma_cooked", "Suji Upma (Cooked)", "Breakfast", false, "FAMILY", "g", 1.0, false, 1.0, 165.0, 4.0, 27.0, 4.5, 2.0, 70.0, "IFCT Est"),
        FoodItemEntity("idli_steamed", "Idli (Steamed, 1 piece ~45g)", "Breakfast", false, "FAMILY", "piece", 45.0, false, 1.0, 146.0, 4.2, 30.0, 0.6, 1.5, 80.0, "IFCT Est (~66 kcal/idli)"),
        FoodItemEntity("dosa_plain", "Plain Dosa (1 medium ~80g)", "Breakfast", false, "FAMILY", "piece", 80.0, false, 1.0, 185.0, 4.5, 32.0, 4.2, 1.4, 90.0, "IFCT Est (~148 kcal/dosa)"),
        FoodItemEntity("sambar", "Vegetable Sambar", "Pulses", false, "FAMILY", "g", 1.0, false, 1.0, 75.0, 3.2, 11.0, 1.8, 2.5, 60.0, "IFCT Est"),
        FoodItemEntity("mixed_veg_sabzi", "Mixed Household Veg Sabzi (Light Oil)", "Vegetables", true, "FAMILY", "g", 1.0, false, 1.0, 82.0, 2.5, 10.0, 3.4, 3.6, 70.0, "IFCT Est"),
        FoodItemEntity("cucumber_salad", "Cucumber / Carrot / Onion Salad", "Vegetables", true, "FAMILY", "g", 1.0, false, 1.0, 28.0, 1.0, 5.5, 0.2, 1.8, 50.0, "IFCT Est"),
        FoodItemEntity("apple_fresh", "Apple / Seasonal Fruit", "Fruit", false, "FAMILY", "g", 1.0, false, 1.0, 52.0, 0.3, 13.8, 0.2, 2.4, 150.0, "USDA Est"),
        FoodItemEntity("potato_boiled", "Potato (Boiled)", "Carbs", true, "FAMILY", "g", 1.0, false, 1.0, 87.0, 1.9, 20.1, 0.1, 1.8, 40.0, "USDA Est"),
        FoodItemEntity("sweet_potato_boiled", "Sweet Potato (Boiled)", "Carbs", false, "FAMILY", "g", 1.0, false, 1.0, 86.0, 1.6, 20.1, 0.1, 3.0, 60.0, "USDA Est"),
        FoodItemEntity("buttermilk_chaas", "Buttermilk / Chaas (Homemade)", "Dairy", true, "FAMILY", "ml", 1.0, false, 1.0, 30.0, 1.8, 2.5, 1.2, 0.0, 30.0, "IFCT Est"),
        FoodItemEntity("ghee", "Desi Ghee (Measured)", "Fats", true, "FAMILY", "g", 1.0, false, 1.0, 900.0, 0.0, 0.0, 100.0, 0.0, 650.0, "IFCT Est"),
        FoodItemEntity("whey_concentrate", "Whey Protein Concentrate (Editable Label)", "Supplement", false, "PERSONAL", "scoop", 33.0, false, 1.0, 390.0, 75.0, 8.0, 6.0, 0.0, 2200.0, "Avg Label (~24.8g P/scoop)"),
        FoodItemEntity("whey_isolate", "Whey Protein Isolate (Editable Label)", "Supplement", false, "PERSONAL", "scoop", 30.0, false, 1.0, 370.0, 85.0, 3.0, 1.5, 0.0, 3100.0, "Avg Label (~25.5g P/scoop)")
    )

    fun mealTemplates(): List<MealTemplateEntity> = listOf(
        MealTemplateEntity(
            id = "tpl_preworkout",
            name = "Pre-Workout Quick Fuel (5:40 AM)",
            mealCategory = "Pre-Workout",
            dietType = "Veg",
            prepTimeMin = 2,
            isHouseholdOnly = true,
            isNoCook = true,
            isOfficeFriendly = false,
            itemsJson = """[{"foodId":"banana","foodName":"Banana","qty":120,"unit":"g","kcal":107,"protein":1.3,"carbs":27.4,"fat":0.4,"fibre":3.1}]""",
            totalKcal = 107.0, totalProteinG = 1.3, totalCarbsG = 27.4, totalFatG = 0.4, totalFibreG = 3.1,
            estExtraCostInr = 0.0,
            notes = "1 medium banana + 400ml water + optional black coffee before 6:00 AM gym."
        ),
        MealTemplateEntity(
            id = "tpl_postworkout_eggs",
            name = "Post-Workout Boiled Eggs + Milk Banana",
            mealCategory = "Breakfast",
            dietType = "Eggetarian",
            prepTimeMin = 8,
            isHouseholdOnly = true,
            isNoCook = false,
            isOfficeFriendly = false,
            itemsJson = """[{"foodId":"large_egg","foodName":"Boiled Eggs (4)","qty":4,"unit":"piece","kcal":288,"protein":25.2,"carbs":1.4,"fat":19.2,"fibre":0},{"foodId":"milk_toned","foodName":"Milk (300ml)","qty":300,"unit":"ml","kcal":180,"protein":9.6,"carbs":14.4,"fat":9.0,"fibre":0},{"foodId":"banana","foodName":"Banana (100g)","qty":100,"unit":"g","kcal":89,"protein":1.1,"carbs":22.8,"fat":0.3,"fibre":2.6}]""",
            totalKcal = 557.0, totalProteinG = 35.9, totalCarbsG = 38.6, totalFatG = 28.5, totalFibreG = 2.6,
            estExtraCostInr = 30.0,
            notes = "Quick 8-minute high-protein morning meal."
        ),
        MealTemplateEntity(
            id = "tpl_office_soya_rice",
            name = "Portable Box — Soya Chunks Curry + Rice + Salad",
            mealCategory = "Lunch",
            dietType = "Veg",
            prepTimeMin = 15,
            isHouseholdOnly = true,
            isNoCook = false,
            isOfficeFriendly = true,
            itemsJson = """[{"foodId":"dry_soya_chunks","foodName":"Dry Soya Chunks (65g)","qty":65,"unit":"g","kcal":224,"protein":33.8,"carbs":21.5,"fat":0.3,"fibre":8.5},{"foodId":"cooked_rice","foodName":"Cooked Rice (250g)","qty":250,"unit":"g","kcal":325,"protein":6.8,"carbs":70.5,"fat":0.8,"fibre":1.0},{"foodId":"cooking_oil","foodName":"Oil (8g)","qty":8,"unit":"g","kcal":72,"protein":0,"carbs":0,"fat":8.0,"fibre":0},{"foodId":"cucumber_salad","foodName":"Salad (120g)","qty":120,"unit":"g","kcal":34,"protein":1.2,"carbs":6.6,"fat":0.2,"fibre":2.2}]""",
            totalKcal = 655.0, totalProteinG = 41.8, totalCarbsG = 98.6, totalFatG = 9.3, totalFibreG = 11.7,
            estExtraCostInr = 12.0,
            notes = "High-protein vegetarian packed lunch; pair with a 10–15 min post-lunch walk."
        ),
        MealTemplateEntity(
            id = "tpl_office_chana_curd",
            name = "Midday Snack — Chana Chaat & Curd / Roasted Chana",
            mealCategory = "Evening Snack",
            dietType = "Veg",
            prepTimeMin = 3,
            isHouseholdOnly = true,
            isNoCook = true,
            isOfficeFriendly = true,
            itemsJson = """[{"foodId":"roasted_chana","foodName":"Roasted Chana (60g)","qty":60,"unit":"g","kcal":221,"protein":13.2,"carbs":34.8,"fat":3.1,"fibre":7.5},{"foodId":"curd_dahi","foodName":"Curd (200g)","qty":200,"unit":"g","kcal":120,"protein":7.0,"carbs":9.4,"fat":6.2,"fibre":0}]""",
            totalKcal = 341.0, totalProteinG = 20.2, totalCarbsG = 44.2, totalFatG = 9.3, totalFibreG = 7.5,
            estExtraCostInr = 10.0,
            notes = "Quick portable afternoon snack — keeps evening hunger steady."
        ),
        MealTemplateEntity(
            id = "tpl_dinner_dal_egg",
            name = "Quick Dinner — Dal Rice + Egg Bhurji (3 Eggs)",
            mealCategory = "Dinner",
            dietType = "Eggetarian",
            prepTimeMin = 12,
            isHouseholdOnly = true,
            isNoCook = false,
            isOfficeFriendly = false,
            itemsJson = """[{"foodId":"dry_dal_mixed","foodName":"Dal (50g dry)","qty":50,"unit":"g","kcal":175,"protein":12.0,"carbs":30.0,"fat":0.8,"fibre":5.5},{"foodId":"cooked_rice","foodName":"Cooked Rice (200g)","qty":200,"unit":"g","kcal":260,"protein":5.4,"carbs":56.4,"fat":0.6,"fibre":0.8},{"foodId":"large_egg","foodName":"Egg Bhurji (3 eggs)","qty":3,"unit":"piece","kcal":216,"protein":18.9,"carbs":1.0,"fat":14.4,"fibre":0},{"foodId":"mixed_veg_sabzi","foodName":"Veg Sabzi (120g)","qty":120,"unit":"g","kcal":98,"protein":3.0,"carbs":12.0,"fat":4.1,"fibre":4.3}]""",
            totalKcal = 749.0, totalProteinG = 39.3, totalCarbsG = 99.4, totalFatG = 19.9, totalFibreG = 10.6,
            estExtraCostInr = 22.5,
            notes = "Ready in 10 mins at 9 PM using family dal & rice + quick egg bhurji."
        ),
        MealTemplateEntity(
            id = "tpl_airfried_soya",
            name = "Air-Fried Spiced Soya Chunks + Curd Bowl",
            mealCategory = "Dinner",
            dietType = "Veg",
            prepTimeMin = 14,
            isHouseholdOnly = true,
            isNoCook = false,
            isOfficeFriendly = true,
            itemsJson = """[{"foodId":"dry_soya_chunks","foodName":"Dry Soya Chunks (60g)","qty":60,"unit":"g","kcal":207,"protein":31.2,"carbs":19.8,"fat":0.3,"fibre":7.8},{"foodId":"curd_dahi","foodName":"Curd (200g)","qty":200,"unit":"g","kcal":120,"protein":7.0,"carbs":9.4,"fat":6.2,"fibre":0},{"foodId":"cooking_oil","foodName":"Oil Spray (4g)","qty":4,"unit":"g","kcal":36,"protein":0,"carbs":0,"fat":4.0,"fibre":0}]""",
            totalKcal = 363.0, totalProteinG = 38.2, totalCarbsG = 29.2, totalFatG = 10.5, totalFibreG = 7.8,
            estExtraCostInr = 11.0,
            notes = "Boil soya, squeeze dry, coat with spices + 1 tsp curd + 4g oil, air fry 180°C for 10 min."
        ),
        MealTemplateEntity(
            id = "tpl_emergency_nocook",
            name = "Emergency Zero-Cook Meal (Busy Late Night)",
            mealCategory = "Dinner",
            dietType = "Veg",
            prepTimeMin = 3,
            isHouseholdOnly = true,
            isNoCook = true,
            isOfficeFriendly = true,
            itemsJson = """[{"foodId":"milk_toned","foodName":"Milk (350ml)","qty":350,"unit":"ml","kcal":210,"protein":11.2,"carbs":16.8,"fat":10.5,"fibre":0},{"foodId":"roasted_chana","foodName":"Roasted Chana (70g)","qty":70,"unit":"g","kcal":258,"protein":15.4,"carbs":40.6,"fat":3.6,"fibre":8.8},{"foodId":"peanuts_raw","foodName":"Peanuts (20g)","qty":20,"unit":"g","kcal":114,"protein":5.2,"carbs":3.2,"fat":9.8,"fibre":1.7}]""",
            totalKcal = 582.0, totalProteinG = 31.8, totalCarbsG = 60.6, totalFatG = 23.9, totalFibreG = 10.5,
            estExtraCostInr = 12.0,
            notes = "When returning at 9:30 PM exhausted — zero cooking, 32g protein, prevents junk food ordering."
        )
    )

    fun habits(): List<HabitDefinitionEntity> = listOf(
        HabitDefinitionEntity("workout_or_recovery", "Planned Workout or Active Recovery", "Training", true, 1),
        HabitDefinitionEntity("protein_floor", "Hit Daily Practical Protein Floor", "Nutrition", true, 2),
        HabitDefinitionEntity("calorie_logging", "Logged All Meals Honestly", "Nutrition", true, 3),
        HabitDefinitionEntity("hydration", "Hit Hydration Target (~3L Fluids)", "Recovery", true, 4),
        HabitDefinitionEntity("steps_target", "Hit Daily Steps (6000–8000+)", "Activity", true, 5),
        HabitDefinitionEntity("sleep_target", "Slept 7+ Hours (Lights Out ~10 PM)", "Recovery", true, 6),
        HabitDefinitionEntity("creatine", "Took Creatine Monohydrate (3–5g)", "Supplements", true, 7),
        HabitDefinitionEntity("homemade_meals", "Prioritized Homemade / Family Meals", "Nutrition", true, 8),
        HabitDefinitionEntity("meal_prep", "Prepped Next Day Food / Lunch Boxes", "Prep", true, 9),
        HabitDefinitionEntity("gym_clothes", "Laid Out Gym Clothes Night Before", "Discipline", true, 10),
        HabitDefinitionEntity("budget_discipline", "Zero Impulse / Unplanned Fitness Spend", "Finance", true, 11)
    )

    fun appliances(): List<KitchenApplianceEntity> = listOf(
        KitchenApplianceEntity("Mixer Grinder", true, "Fast banana-milk-sattu/oats shakes & spice pastes."),
        KitchenApplianceEntity("Pressure Cooker", true, "Sunday batch-boiling chana, rajma, and household dal."),
        KitchenApplianceEntity("Egg Boiler", true, "Hands-free 4–6 boiled eggs in 8 mins while showering."),
        KitchenApplianceEntity("Body Scale", true, "Morning fasted weigh-in for 7-day rolling trend."),
        KitchenApplianceEntity("Lunch Boxes", true, "Pack daytime lunch + evening roasted chana or household snack."),
        KitchenApplianceEntity("Refrigerator", true, "Store batch-cooked legumes/dal (up to 3 days) and chilled proteins safely."),
        KitchenApplianceEntity("Air Fryer", true, "Crispy spiced chickpeas, tofu/soya, or low-oil roasted veggies."),
        KitchenApplianceEntity("Kitchen Scale", true, "Measure dry legumes, grains, seeds, and cooking oil accurately."),
        KitchenApplianceEntity("Microwave", true, "Reheat packed meals safely until steaming hot."),
        KitchenApplianceEntity("Electric Kettle", true, "Instant hot water for oats, soaking legumes/soya, or tea.")
    )

    fun defaultGroceries(): List<GroceryItemEntity> = listOf(
        GroceryItemEntity(name = "Eggs (30 tray)", category = "Protein", quantityText = "1 tray (30 pcs)", estimatedCostInr = 225.0, availability = "FAMILY", inStock = true, onShoppingList = false),
        GroceryItemEntity(name = "Dry Soya Chunks", category = "Protein", quantityText = "1 kg pack", estimatedCostInr = 180.0, availability = "FAMILY", inStock = true, onShoppingList = false),
        GroceryItemEntity(name = "Toor / Moong Dal", category = "Pulses", quantityText = "2 kg", estimatedCostInr = 300.0, availability = "FAMILY", inStock = true, onShoppingList = false),
        GroceryItemEntity(name = "Kala / Kabuli Chana", category = "Pulses", quantityText = "1 kg", estimatedCostInr = 110.0, availability = "FAMILY", inStock = true, onShoppingList = false),
        GroceryItemEntity(name = "Roasted Chana (Bhuna)", category = "Snack", quantityText = "500 g", estimatedCostInr = 75.0, availability = "PERSONAL", inStock = false, onShoppingList = true),
        GroceryItemEntity(name = "Milk (Daily)", category = "Dairy", quantityText = "500 ml/day", estimatedCostInr = 990.0, availability = "FAMILY", inStock = true, onShoppingList = false),
        GroceryItemEntity(name = "Curd / Dahi", category = "Dairy", quantityText = "250 g/day", estimatedCostInr = 600.0, availability = "FAMILY", inStock = true, onShoppingList = false),
        GroceryItemEntity(name = "Peanuts (Raw)", category = "Fats", quantityText = "500 g", estimatedCostInr = 85.0, availability = "FAMILY", inStock = true, onShoppingList = false),
        GroceryItemEntity(name = "Bananas (Weekly)", category = "Fruit", quantityText = "1 dozen", estimatedCostInr = 70.0, availability = "FAMILY", inStock = true, onShoppingList = false),
        GroceryItemEntity(name = "Seasonal Vegetables & Salad", category = "Produce", quantityText = "Weekly family basket", estimatedCostInr = 400.0, availability = "FAMILY", inStock = true, onShoppingList = false)
    )

    fun defaultSupplements(): List<SupplementEntity> = listOf(
        SupplementEntity(
            name = "Creatine Monohydrate",
            doseText = "3–5 g daily",
            priceInr = 650.0,
            totalServings = 83,
            remainingServings = 83,
            evidenceTier = "Strong Evidence (Conditional)",
            isActive = true,
            notes = "Already owned/used. Typical healthy adult dose 3–5g/day any time with water. No loading phase required; stay hydrated."
        ),
        SupplementEntity(
            name = "Whey Protein Concentrate",
            doseText = "1 scoop (33 g) when protein gap persists",
            priceInr = 2200.0,
            totalServings = 30,
            remainingServings = 0,
            evidenceTier = "Optional Convenience",
            isActive = false,
            notes = "Food convenience only—not mandatory. Buy only after preferred household protein staples and essential bills are covered."
        ),
        SupplementEntity(
            name = "Vitamin D3",
            doseText = "Per doctor / blood test",
            priceInr = 120.0,
            totalServings = 8,
            remainingServings = 0,
            evidenceTier = "Individual / Medical",
            isActive = false,
            notes = "Common deficiency with limited sunlight exposure; test blood levels and consult a clinician before dosing."
        ),
        SupplementEntity(
            name = "Omega-3 Fish Oil",
            doseText = "Optional if low fatty fish intake",
            priceInr = 600.0,
            totalServings = 60,
            remainingServings = 0,
            evidenceTier = "Conditional",
            isActive = false,
            notes = "Optional cardiovascular/joint support if fish is absent from diet."
        )
    )

    fun defaultChallenges(): List<ChallengeEntity> = listOf(
        ChallengeEntity("ch_7day_kickstart", "7-Day Consistency Kickstart", "Log meals, hit your practical protein floor, train/walk, and complete Sunday review.", 7, isActive = true),
        ChallengeEntity("ch_30day_foundation", "30-Day Consistency Foundation", "Build a reliable training rhythm: follow your weekly split or Busy/Survival fallback, 7h+ sleep, steady habits.", 30),
        ChallengeEntity("ch_90day_recomp", "90-Day Transformation Block 1", "Sustained healthy progress trend, progressive overload on key movements, and consistent body measurements.", 90),
        ChallengeEntity("ch_protein_14", "14-Day Household Protein Streak", "Hit your protein floor using preferred household staples without unnecessary supplement spending.", 14),
        ChallengeEntity("ch_sleep_14", "14-Day 7-Hour Sleep Shield", "Protect consistent lights-out on busy nights to unlock recovery and strength.", 14),
        ChallengeEntity("ch_steps_21", "21-Day Daily Steps Discipline", "Post-meal walks + evening strolls to consistently hit your daily movement target.", 21),
        ChallengeEntity("ch_no_junk_supp", "Zero Unnecessary Supplements (30d)", "Resist BCAAs, fat burners, and mass gainers. Spend on real food and essentials only.", 30)
    )

    fun defaultAchievements(): List<AchievementEntity> = listOf(
        AchievementEntity("ach_first_workout", "First Workout", "Complete your very first tracked workout session.", 50, rarity = "Common", category = "Training"),
        AchievementEntity("ach_first_week", "First Week", "Log 7 days of tracking and complete your first weekly review.", 100, rarity = "Common", category = "Consistency"),
        AchievementEntity("ach_10_workouts", "10 Workouts", "Complete 10 logged lifting sessions.", 150, rarity = "Common", category = "Training"),
        AchievementEntity("ach_25_workouts", "25 Workouts", "Complete 25 logged lifting sessions.", 250, rarity = "Uncommon", category = "Training"),
        AchievementEntity("ach_50_workouts", "50 Workouts", "Complete 50 logged lifting sessions.", 400, rarity = "Rare", category = "Training"),
        AchievementEntity("ach_100_workouts", "100 Workouts", "Complete 100 logged lifting sessions.", 750, rarity = "Epic", category = "Training"),
        AchievementEntity("ach_250_workouts", "250 Workouts", "Complete 250 logged lifting sessions.", 1500, rarity = "Legendary", category = "Training"),
        AchievementEntity("ach_500_workouts", "500 Workouts", "Complete 500 logged lifting sessions across your transformation.", 2500, rarity = "Legendary", category = "Training"),
        AchievementEntity("ach_iron_warrior", "Iron Warrior", "Complete 5 lifting sessions inside a single calendar week.", 200, rarity = "Uncommon", category = "Training"),
        AchievementEntity("ach_first_pr", "First PR", "Set your first legitimate strength or volume Personal Record.", 75, rarity = "Common", category = "Training"),
        AchievementEntity("ach_protein_7", "Protein Champion", "Hit your protein floor on 7 distinct days using real food.", 150, rarity = "Uncommon", category = "Nutrition"),
        AchievementEntity("ach_meal_prep_master", "Meal Prep Master", "Log 14+ household/prepped meals or recipes.", 150, rarity = "Uncommon", category = "Nutrition"),
        AchievementEntity("ach_sleep_7", "Recovery Master", "Log 7+ hours of quality sleep on 7 distinct nights.", 150, rarity = "Uncommon", category = "Recovery"),
        AchievementEntity("ach_budget_smart", "Budget Warrior", "Stay within your monthly fitness budget with tracked spending.", 150, rarity = "Uncommon", category = "Finance"),
        AchievementEntity("ach_comeback", "The Comeback", "Return cleanly after a break using the Comeback Protocol.", 50, rarity = "Rare", category = "Consistency"),
        AchievementEntity("ach_consistency_champ", "Consistency Champion", "Hold a 14-day active consistency streak (planned rest respected).", 300, rarity = "Rare", category = "Consistency"),
        AchievementEntity("ach_30_days", "30-Day Foundation", "Stay committed through Day 30 of your transformation.", 300, rarity = "Rare", category = "Milestone"),
        AchievementEntity("ach_90_days", "90-Day Ascension", "Reach Day 90 of your transformation with active logs.", 600, rarity = "Epic", category = "Milestone"),
        AchievementEntity("ach_180_days", "6-Month Commitment", "Reach Day 180 of steady natural progression.", 1000, rarity = "Epic", category = "Milestone"),
        AchievementEntity("ach_365_days", "1-Year Legacy", "Complete 365 days on your personal transformation path.", 2000, rarity = "Legendary", category = "Milestone"),
        AchievementEntity("ach_730_days", "2-Year Transformation", "Reach 730 days of sustainable health, strength, and discipline.", 3500, rarity = "Legendary", category = "Milestone"),
        // Cult Command Centre — Gym-Specific Achievements
        AchievementEntity("ach_first_gym_visit", "First Gym Visit", "Record your first local gym attendance visit in Cult Command Centre.", 50, rarity = "Common", category = "Gym"),
        AchievementEntity("ach_gym_10", "Iron Initiate", "Log 10 completed local gym visits.", 120, rarity = "Common", category = "Gym"),
        AchievementEntity("ach_gym_25", "Iron Recruit", "Log 25 completed local gym visits.", 225, rarity = "Uncommon", category = "Gym"),
        AchievementEntity("ach_gym_50", "Spartan Discipline", "Log 50 completed local gym visits.", 400, rarity = "Rare", category = "Gym"),
        AchievementEntity("ach_gym_100", "Century Warrior", "Log 100 completed local gym visits.", 750, rarity = "Epic", category = "Gym"),
        AchievementEntity("ach_gym_250", "Titan of Iron", "Log 250 completed local gym visits.", 1500, rarity = "Legendary", category = "Gym"),
        AchievementEntity("ach_gym_500", "Living Legend", "Log 500 completed local gym visits.", 2500, rarity = "Legendary", category = "Gym"),
        AchievementEntity("ach_first_month_consistency", "First Month of Consistency", "Complete 12+ gym visits within a single 30-day period.", 250, rarity = "Uncommon", category = "Gym"),
        AchievementEntity("ach_six_month_commitment", "Six-Month Commitment", "Record consistent gym attendance across 6 distinct calendar months.", 900, rarity = "Epic", category = "Gym"),
        AchievementEntity("ach_one_year_commitment", "One-Year Commitment", "Record consistent gym attendance across 12 distinct calendar months.", 1800, rarity = "Legendary", category = "Gym"),
        AchievementEntity("ach_equipment_mastery", "Equipment Mastery", "Configure a Cult gym equipment profile and log workouts using 8+ distinct exercises.", 150, rarity = "Uncommon", category = "Gym"),
        AchievementEntity("ach_strength_progression", "Strength Progression", "Achieve 5+ verified Personal Records across your gym sessions.", 300, rarity = "Rare", category = "Gym"),
        // Phase 5.8F — Prime, Train, Recover & Beast Guardian Achievements (zero pain-override rewards)
        AchievementEntity("ach_preparation_protocol", "Preparation Protocol", "Complete a structured PRIME warm-up before training.", 50, rarity = "Common", category = "Training"),
        AchievementEntity("ach_mobility_master", "Mobility Master", "Complete 3+ mobility or active recovery sessions across distinct days.", 150, rarity = "Uncommon", category = "Recovery"),
        AchievementEntity("ach_recovery_discipline", "Recovery Discipline", "Complete 3+ RESET cooldowns or safety-protected rest days across distinct days.", 150, rarity = "Uncommon", category = "Recovery"),
        AchievementEntity("ach_smart_training", "Smart Training", "Follow a Beast Guardian conservative modification or safety stop without pushing through pain.", 100, rarity = "Rare", category = "Recovery"),
        AchievementEntity("ach_consistent_preparation", "Consistent Preparation", "Complete the PRIME preparation protocol across 5 distinct training days.", 250, rarity = "Rare", category = "Consistency")
    )

    fun defaultGymBagItems(): List<GymBagItemEntity> = listOf(
        GymBagItemEntity(label = "Phone (charged)", isChecked = false, isDefault = true, sortOrder = 1),
        GymBagItemEntity(label = "Earphones / Buds", isChecked = false, isDefault = true, sortOrder = 2),
        GymBagItemEntity(label = "Water bottle (750ml–1L)", isChecked = false, isDefault = true, sortOrder = 3),
        GymBagItemEntity(label = "Gym towel", isChecked = false, isDefault = true, sortOrder = 4),
        GymBagItemEntity(label = "Gym shoes (clean indoor pair)", isChecked = false, isDefault = true, sortOrder = 5),
        GymBagItemEntity(label = "Workout clothes", isChecked = false, isDefault = true, sortOrder = 6),
        GymBagItemEntity(label = "Cult.fit app / membership access", isChecked = false, isDefault = true, sortOrder = 7)
    )

    fun defaultSchedule(): List<ScheduleBlockEntity> = listOf(
        ScheduleBlockEntity(timeLabel = "06:00 AM", title = "Wake Up & Optional Morning Check-In", category = "Recovery", durationMin = 10, notes = "Optional fasted weigh-in (3–4x/wk) + hydrate.", sortOrder = 1),
        ScheduleBlockEntity(timeLabel = "06:10 AM", title = "Hydrate + Light Pre-Workout Fuel", category = "Fuel", durationMin = 10, notes = "400ml water + optional light fruit/carb snack.", sortOrder = 2),
        ScheduleBlockEntity(timeLabel = "06:20 AM", title = "Warm-Up / Travel to Training Space", category = "Train", durationMin = 10, notes = "Workout clothes laid out the night before.", sortOrder = 3),
        ScheduleBlockEntity(timeLabel = "06:30 AM", title = "Scheduled Training Session", category = "Train", durationMin = 60, notes = "Beast (45–60m), Busy (30m), or Survival (15m).", sortOrder = 4),
        ScheduleBlockEntity(timeLabel = "07:35 AM", title = "Post-Workout Shower & Kitchen Prep", category = "Prep", durationMin = 15, notes = "Start breakfast prep cleanly right after training.", sortOrder = 5),
        ScheduleBlockEntity(timeLabel = "07:50 AM", title = "High-Protein Breakfast & Hydration", category = "Fuel", durationMin = 20, notes = "Preferred dietary protein staple + optional daily creatine.", sortOrder = 6),
        ScheduleBlockEntity(timeLabel = "08:15 AM", title = "Pack Meals & Water Bottle", category = "Prep", durationMin = 15, notes = "Grab prepped lunch box and high-protein snack.", sortOrder = 7),
        ScheduleBlockEntity(timeLabel = "08:30 AM", title = "Start Work / Study Block", category = "Work", durationMin = 60, notes = "Carry 1L water bottle to stay hydrated.", sortOrder = 8),
        ScheduleBlockEntity(timeLabel = "10:45 AM", title = "Mid-Morning Hydration & Light Snack", category = "Fuel", durationMin = 10, notes = "Water check + fruit or preferred light snack.", sortOrder = 9),
        ScheduleBlockEntity(timeLabel = "01:00 PM", title = "Balanced Lunch + 15-Min Walk", category = "Fuel", durationMin = 45, notes = "Protein-anchored lunch + salad, then walk for 1,500+ steps.", sortOrder = 10),
        ScheduleBlockEntity(timeLabel = "04:30 PM", title = "Afternoon Protein Snack", category = "Fuel", durationMin = 15, notes = "Preferred household snack to stay on track before dinner.", sortOrder = 11),
        ScheduleBlockEntity(timeLabel = "07:30 PM", title = "Wrap Up Day & Evening Decompress", category = "Work", durationMin = 30, notes = "Transition cleanly out of work/study mode.", sortOrder = 12),
        ScheduleBlockEntity(timeLabel = "08:30 PM", title = "Dinner + Next-Day Prep & Clothes", category = "Prep", durationMin = 30, notes = "Family/household dinner + close remaining protein + lay out workout gear.", sortOrder = 13),
        ScheduleBlockEntity(timeLabel = "10:15 PM", title = "Lights Out — Sleep Shield (7.5h+)", category = "Sleep", durationMin = 450, notes = "Non-negotiable recovery window for strength, energy, and health.", sortOrder = 14)
    )

    fun defaultActionPlanTasks(): List<ActionPlanTaskEntity> = listOf(
        // Next 24h
        ActionPlanTaskEntity("ap_24_1", "NEXT_24H", "Log fresh baseline weight (optional)", "Record your true starting weight if tracking scale trends.", false, 1),
        ActionPlanTaskEntity("ap_24_2", "NEXT_24H", "Measure waist & hips at consistent landmarks", "Circumference measurements often show recomposition faster than the scale.", false, 2),
        ActionPlanTaskEntity("ap_24_3", "NEXT_24H", "Optional private Day-1 progress photos", "Stored locally on device only; consistent lighting and distance.", false, 3),
        ActionPlanTaskEntity("ap_24_4", "NEXT_24H", "Customize your daily training & sleep schedule", "Edit Daily Schedule blocks to match your work, study, or family routine.", false, 4),
        ActionPlanTaskEntity("ap_24_5", "NEXT_24H", "Lay out tomorrow's workout clothes tonight", "Eliminates decision friction before your next session.", false, 5),
        ActionPlanTaskEntity("ap_24_6", "NEXT_24H", "Audit household protein staples", "Check your preferred protein sources matching your diet, allergies, and budget.", false, 6),
        ActionPlanTaskEntity("ap_24_7", "NEXT_24H", "Plan tomorrow's midday meal & snack", "Prevents impulse junk calories during demanding work or study blocks.", false, 7),
        ActionPlanTaskEntity("ap_24_8", "NEXT_24H", "Avoid unnecessary fitness purchases today", "Protect essentials first; start with the gear and kitchen tools you already own.", false, 8),
        // 7-Day Challenge
        ActionPlanTaskEntity("ap_7d_1", "WEEK_1", "Complete your planned Week-1 workouts (max 2 working sets/exercise)", "Ramp-up rule for Weeks 1–2 prevents excessive soreness while learning clean form.", false, 9),
        ActionPlanTaskEntity("ap_7d_2", "WEEK_1", "Log meals honestly all 7 days", "Track cooking oils & snacks accurately against your personalized calorie & protein targets.", false, 10),
        ActionPlanTaskEntity("ap_7d_3", "WEEK_1", "Hit your daily step & hydration baseline", "Use a 10–15 min post-meal walk to accumulate effortless daily movement.", false, 11),
        ActionPlanTaskEntity("ap_7d_4", "WEEK_1", "Protect 7+ hours sleep on 5+ nights", "If sleep drops <7h, switch to Busy Mode (30 min) instead of skipping momentum.", false, 12),
        ActionPlanTaskEntity("ap_7d_5", "WEEK_1", "Run your first Sunday Automatic Weekly Review", "Review real 7-day averages—never panic over single-day scale fluctuations.", false, 13),
        // 30-Day Foundation
        ActionPlanTaskEntity("ap_30d_1", "DAY_30", "Stay consistent across your first 30 days of training", "Use Survival (15m) or a shorter split during demanding work or family weeks.", false, 14),
        ActionPlanTaskEntity("ap_30d_2", "DAY_30", "Establish a consistent daily protein floor", "Rotate preferred dietary protein staples that match your household budget and allergies.", false, 15),
        ActionPlanTaskEntity("ap_30d_3", "DAY_30", "Track 4 weekly rolling weight & waist trends", "Focus on sustainable multi-week body-composition and strength trends.", false, 16),
        ActionPlanTaskEntity("ap_30d_4", "DAY_30", "Stay strictly inside your personal fitness budget", "Log fitness expenses transparently while keeping essential living costs protected.", false, 17)
    )

    fun defaultRoadmapMilestones(): List<RoadmapMilestoneEntity> = listOf(
        RoadmapMilestoneEntity("rm_d1", "Day 1", "Phase 1: Foundation", "Baseline Locked & System Live", null, "Personal profile, baseline measurements, schedule, and first training session.", false, "", 1),
        RoadmapMilestoneEntity("rm_d7", "Day 7", "Phase 1: Foundation", "First Full Week Completed", null, "2-set ramp-up complete, honest meal logging, first weekly review.", false, "", 2),
        RoadmapMilestoneEntity("rm_d30", "Day 30", "Phase 1: Foundation", "Unbreakable Training Rhythm", null, "Consistent attendance, reliable daily protein floor, clean lifting form, 7h+ sleep.", false, "", 3),
        RoadmapMilestoneEntity("rm_d60", "Day 60", "Phase 1: Foundation", "Progressive Overload Groove", null, "Full working volume tolerated, first strength PRs, measurable consistency.", false, "", 4),
        RoadmapMilestoneEntity("rm_d90", "Day 90", "Phase 2: Athletic Development", "Quarter 1 Transformation Check", null, "Noticeable posture, stamina, cardio capacity, and sustainable meal habits.", false, "", 5),
        RoadmapMilestoneEntity("rm_m6", "Month 6", "Phase 2: Athletic Development", "Athletic Frame Emerging", null, "Meaningful body-composition progress, stronger key lifts, resilient discipline.", false, "", 6),
        RoadmapMilestoneEntity("rm_m9", "Month 9", "Phase 3: Peak Physique & Strength", "Balanced Muscular Development", null, "Progressive strength and physique symmetry across your chosen priority muscle groups.", false, "", 7),
        RoadmapMilestoneEntity("rm_m12", "Month 12", "Phase 3: Peak Physique & Strength", "Year One Milestone", null, "Major natural fitness transformation; reassess goals and maintenance targets.", false, "", 8),
        RoadmapMilestoneEntity("rm_m18", "Month 18", "Phase 3: Peak Physique & Strength", "Elite Natural Sculpting", null, "Visible athletic conditioning, strong strength-to-weight ratio, sustainable energy.", false, "", 9),
        RoadmapMilestoneEntity("rm_m24", "Month 24", "Phase 4: Refinement & Legacy", "Natural Lifestyle Mastery", null, "Lifelong health, strength, sustainable physique, and self-directed training mastery.", false, "", 10)
    )

    fun defaultRecipes(): List<RecipeEntity> = listOf(
        RecipeEntity(
            id = "rcp_soya_rice_bowl",
            name = "Household High-Protein Soya & Rice Bowl",
            servings = 1,
            mealCategory = "Lunch",
            ingredientsJson = """[{"foodId":"dry_soya_chunks","foodName":"Soya Chunks (Dry)","grams":60,"kcal":207.0,"protein":31.2,"carbs":19.8,"fat":0.3,"fibre":7.8,"costInr":10.8},{"foodId":"cooked_rice","foodName":"White Rice (Cooked)","grams":250,"kcal":325.0,"protein":6.8,"carbs":70.5,"fat":0.8,"fibre":1.0,"costInr":15.0},{"foodId":"cooking_oil","foodName":"Cooking Oil (Measured)","grams":8,"kcal":72.0,"protein":0.0,"carbs":0.0,"fat":8.0,"fibre":0.0,"costInr":1.3},{"foodId":"cucumber_salad","foodName":"Cucumber / Carrot / Onion Salad","grams":120,"kcal":33.6,"protein":1.2,"carbs":6.6,"fat":0.2,"fibre":2.2,"costInr":6.0}]""",
            totalKcal = 637.6,
            totalProteinG = 39.2,
            totalCarbsG = 96.9,
            totalFatG = 9.3,
            totalFibreG = 11.0,
            totalCostInr = 33.1,
            notes = "Boil soya chunks 5 min, squeeze water, toss with household spices and measured 8g oil."
        ),
        RecipeEntity(
            id = "rcp_egg_bhurji_roti",
            name = "3-Egg Household Bhurji + 2 Rotis + Curd",
            servings = 1,
            mealCategory = "Dinner",
            ingredientsJson = """[{"foodId":"large_egg","foodName":"Large Whole Egg (Boiled/Raw)","grams":150,"kcal":216.0,"protein":18.9,"carbs":1.1,"fat":14.4,"fibre":0.0,"costInr":22.5},{"foodId":"roti_wheat","foodName":"Wheat Roti / Chapati (1 medium ~35g)","grams":70,"kcal":207.9,"protein":6.7,"carbs":39.2,"fat":2.6,"fibre":6.3,"costInr":3.9},{"foodId":"curd_dahi","foodName":"Curd / Dahi (Homemade)","grams":150,"kcal":90.0,"protein":5.3,"carbs":7.1,"fat":4.7,"fibre":0.0,"costInr":12.0},{"foodId":"cooking_oil","foodName":"Cooking Oil (Measured)","grams":6,"kcal":54.0,"protein":0.0,"carbs":0.0,"fat":6.0,"fibre":0.0,"costInr":1.0}]""",
            totalKcal = 567.9,
            totalProteinG = 30.9,
            totalCarbsG = 47.4,
            totalFatG = 27.7,
            totalFibreG = 6.3,
            totalCostInr = 39.4,
            notes = "10-minute high-protein dinner for busy evenings."
        ),
        RecipeEntity(
            id = "rcp_dal_chana_rice_bowl",
            name = "Plant-Power Dal, Chana & Rice Bowl",
            servings = 1,
            mealCategory = "Lunch",
            ingredientsJson = """[{"foodId":"dry_dal_mixed","foodName":"Mixed Dal / Lentils (Dry)","grams":60,"kcal":210.0,"protein":14.4,"carbs":36.0,"fat":1.0,"fibre":6.6,"costInr":9.0},{"foodId":"roasted_chana","foodName":"Roasted Chana (Bhuna)","grams":50,"kcal":184.5,"protein":11.0,"carbs":29.0,"fat":2.6,"fibre":6.3,"costInr":7.5},{"foodId":"cooked_rice","foodName":"White Rice (Cooked)","grams":200,"kcal":260.0,"protein":5.4,"carbs":56.4,"fat":0.6,"fibre":0.8,"costInr":12.0},{"foodId":"cucumber_salad","foodName":"Cucumber / Carrot / Onion Salad","grams":120,"kcal":33.6,"protein":1.2,"carbs":6.6,"fat":0.2,"fibre":2.2,"costInr":6.0}]""",
            totalKcal = 688.1,
            totalProteinG = 32.0,
            totalCarbsG = 128.0,
            totalFatG = 4.4,
            totalFibreG = 15.9,
            totalCostInr = 34.5,
            notes = "Naturally vegan, soy-free, nut-free, dairy-free, and gluten-free everyday household bowl."
        )
    )

    fun defaultReminders(): List<ReminderConfigEntity> = listOf(
        ReminderConfigEntity(
            key = "morning_motivation",
            title = "Morning Briefing & Motivation",
            message = "Open your Morning Briefing to lock in today's workout mode, protein target, and primary missions.",
            hourOfDay = 5,
            minute = 30,
            frequency = "DAILY",
            enabled = false
        ),
        ReminderConfigEntity(
            key = "morning_workout",
            title = "Workout Reminder",
            message = "Hydrate + pre-workout fuel. Gym clothes ready—Beast, Busy, or Survival Mode!",
            hourOfDay = 5,
            minute = 45,
            frequency = "DAILY",
            enabled = false
        ),
        ReminderConfigEntity(
            key = "creatine",
            title = "Creatine & Breakfast Check",
            message = "Take your daily creatine dose (if active) and lock in post-workout protein.",
            hourOfDay = 7,
            minute = 30,
            frequency = "DAILY",
            enabled = false
        ),
        ReminderConfigEntity(
            key = "meal_reminder",
            title = "Midday Meal & Post-Meal Walk",
            message = "Fuel your midday protein target and bank a 10–15 minute walk.",
            hourOfDay = 13,
            minute = 0,
            frequency = "DAILY",
            enabled = false
        ),
        ReminderConfigEntity(
            key = "hydration",
            title = "Hydration Reminder",
            message = "Drink 500 ml water to stay sharp and support training performance.",
            hourOfDay = 15,
            minute = 0,
            frequency = "DAILY",
            enabled = false
        ),
        ReminderConfigEntity(
            key = "protein_gap",
            title = "Evening Protein Gap Check",
            message = "Check remaining protein before dinner and close the gap using your preferred household staples.",
            hourOfDay = 17,
            minute = 30,
            frequency = "DAILY",
            enabled = false
        ),
        ReminderConfigEntity(
            key = "meal_prep",
            title = "Evening Briefing & Next-Day Prep",
            message = "Review your Evening Briefing, prep tomorrow's meals, and lay out workout clothes.",
            hourOfDay = 21,
            minute = 0,
            frequency = "DAILY",
            enabled = false
        ),
        ReminderConfigEntity(
            key = "bedtime",
            title = "Bedtime — Sleep Shield",
            message = "Screens off soon. Protect 7.5+ hours of sleep for recovery, hormones, and strength.",
            hourOfDay = 22,
            minute = 0,
            frequency = "DAILY",
            enabled = false
        ),
        ReminderConfigEntity(
            key = "weekly_review",
            title = "Weekly Review Reminder",
            message = "Review your real 7-day averages, discipline score, and next week's priorities.",
            hourOfDay = 18,
            minute = 0,
            frequency = "WEEKLY",
            dayOfWeekOrMonth = 7, // Sunday
            enabled = false
        ),
        ReminderConfigEntity(
            key = "data_backup",
            title = "Backup Reminder",
            message = "Export an encrypted backup to your Downloads or Drive so your data stays safe.",
            hourOfDay = 20,
            minute = 0,
            frequency = "WEEKLY",
            dayOfWeekOrMonth = 7, // Sunday
            enabled = false
        ),
        ReminderConfigEntity(
            key = "monthly_recap",
            title = "Monthly Beast Mode Wrapped",
            message = "Your monthly real-data transformation recap is ready to review.",
            hourOfDay = 9,
            minute = 0,
            frequency = "MONTHLY",
            dayOfWeekOrMonth = 1,
            enabled = false
        ),
        ReminderConfigEntity(
            key = "monthly_photos",
            title = "Monthly Progress Photos & Measurements",
            message = "Take consistent private monthly photos and log waist, hips, chest, and shoulders.",
            hourOfDay = 7,
            minute = 0,
            frequency = "MONTHLY",
            dayOfWeekOrMonth = 1,
            enabled = false
        ),
        ReminderConfigEntity(
            key = "milestone_alert",
            title = "Milestone & Achievement Check",
            message = "Check your Trophy Room and next transformation milestone.",
            hourOfDay = 19,
            minute = 0,
            frequency = "WEEKLY",
            dayOfWeekOrMonth = 6,
            enabled = false
        ),
        ReminderConfigEntity(
            key = "cult_renewal",
            title = "Cult Membership Renewal & Class Check",
            message = "Review your Cult membership remaining days, renewal savings, and upcoming planned classes.",
            hourOfDay = 9,
            minute = 30,
            frequency = "WEEKLY",
            dayOfWeekOrMonth = 1,
            enabled = false
        )
    )

    fun defaultPackagedBarcodes(): List<PackagedFoodBarcodeEntity> = listOf(
        PackagedFoodBarcodeEntity(
            barcode = "8901262010023",
            productName = "Amul Taaza Toned Milk",
            brand = "Amul",
            servingSizeG = 250.0,
            kcalPer100g = 58.0,
            proteinPer100g = 3.0,
            carbsPer100g = 4.7,
            fatPer100g = 3.0,
            fibrePer100g = 0.0,
            ingredientsText = "Toned milk (contains milk/dairy)",
            sourceLabel = "Indian Pack Ref (Editable)"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8901262150101",
            productName = "Amul Masti Dahi (Curd)",
            brand = "Amul",
            servingSizeG = 200.0,
            kcalPer100g = 62.0,
            proteinPer100g = 3.5,
            carbsPer100g = 4.6,
            fatPer100g = 3.2,
            fibrePer100g = 0.0,
            ingredientsText = "Pasteurized toned milk, active culture (contains dairy)",
            sourceLabel = "Indian Pack Ref (Editable)"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8901491101837",
            productName = "Quaker Rolled Oats",
            brand = "Quaker",
            servingSizeG = 40.0,
            kcalPer100g = 407.0,
            proteinPer100g = 11.8,
            carbsPer100g = 68.5,
            fatPer100g = 9.5,
            fibrePer100g = 10.0,
            ingredientsText = "100% wholegrain oats",
            sourceLabel = "Indian Pack Ref (Editable)"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8901725111113",
            productName = "Nutrela Soya Chunks",
            brand = "Nutrela",
            servingSizeG = 50.0,
            kcalPer100g = 345.0,
            proteinPer100g = 52.0,
            carbsPer100g = 33.0,
            fatPer100g = 0.5,
            fibrePer100g = 13.0,
            ingredientsText = "Defatted soya flour (contains soy)",
            sourceLabel = "Indian Pack Ref (Editable)"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8906067020015",
            productName = "Unsweetened Natural Peanut Butter",
            brand = "Pintola / Reference",
            servingSizeG = 32.0,
            kcalPer100g = 625.0,
            proteinPer100g = 30.0,
            carbsPer100g = 19.0,
            fatPer100g = 49.0,
            fibrePer100g = 9.0,
            ingredientsText = "100% roasted peanuts (contains peanuts)",
            sourceLabel = "Indian Pack Ref (Editable)"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8904256021234",
            productName = "Whey Protein Concentrate (Unflavoured Ref)",
            brand = "Reference Pack",
            servingSizeG = 33.0,
            kcalPer100g = 390.0,
            proteinPer100g = 75.0,
            carbsPer100g = 8.0,
            fatPer100g = 6.0,
            fibrePer100g = 0.0,
            ingredientsText = "Whey protein concentrate, sunflower lecithin (contains milk/dairy)",
            sourceLabel = "Label Ref (Verify Pack)"
        )
    )
}

