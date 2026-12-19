package com.example.ui.character

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalDining
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.data.db.GymAttendanceEntity
import com.example.data.db.GymEquipmentProfileEntity
import com.example.data.db.PersonalRecordEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.BeastRoute
import kotlin.math.max
import kotlin.math.min

/**
 * Asset metadata manifest for the 5 reusable metallic Greek-mythology trophy medallions
 * generated for Phase 5 Stage C Hall of Legends.
 */
data class TrophyMedallionAssetSpec(
    val rarityKey: String,
    val materialLabel: String,
    @DrawableRes val drawableRes: Int,
    val accentHex: Long,
    val borderHex: Long,
    val widthPx: Int,
    val heightPx: Int,
    val packagedBytes: Int,
    val assetType: String = "Pre-rendered 2D metallic medallion",
    val deviceVerified: Boolean = false
)

/**
 * Enriched presentation item for a single real Room [com.example.data.db.AchievementEntity].
 * Never modifies unlock rules or XP values; adds genuine Cult gym progress tracking
 * (matching [com.example.core.CultCommandEngine.evaluateGymAchievementKeys]) and
 * navigation/icon metadata for Hall of Legends.
 */
enum class TrophyHallSortOption(val label: String) {
    DEFAULT("Catalog"),
    EARNED_FIRST("Earned First"),
    CLOSEST("Closest"),
    RARITY("Rarity")
}

data class HallOfLegendsItem(
    val progress: AscensionEngine.AchievementProgress,
    val raritySpec: TrophyMedallionAssetSpec,
    val icon: ImageVector,
    val milestoneSigil: String,
    val actionRoute: BeastRoute,
    val actionLabel: String
)

object TrophyHallCatalog {

    val medallionAssets: List<TrophyMedallionAssetSpec> = listOf(
        TrophyMedallionAssetSpec(
            rarityKey = "Common",
            materialLabel = "Forged Iron",
            drawableRes = R.drawable.img_trophy_common_1796563118627,
            accentHex = 0xFFD4D8E1,
            borderHex = 0xFF71717A,
            widthPx = 512,
            heightPx = 512,
            packagedBytes = 40_742
        ),
        TrophyMedallionAssetSpec(
            rarityKey = "Uncommon",
            materialLabel = "Spartan Bronze",
            drawableRes = R.drawable.img_trophy_uncommon_1796563117941,
            accentHex = 0xFF34D399,
            borderHex = 0xFFB88644,
            widthPx = 512,
            heightPx = 512,
            packagedBytes = 56_567
        ),
        TrophyMedallionAssetSpec(
            rarityKey = "Rare",
            materialLabel = "Platinum Aegean",
            drawableRes = R.drawable.img_trophy_rare_1796563118624,
            accentHex = 0xFF38BDF8,
            borderHex = 0xFF60A5FA,
            widthPx = 512,
            heightPx = 512,
            packagedBytes = 54_863
        ),
        TrophyMedallionAssetSpec(
            rarityKey = "Epic",
            materialLabel = "Amethyst Gold",
            drawableRes = R.drawable.img_trophy_epic_1796563119208,
            accentHex = 0xFFC084FC,
            borderHex = 0xFFA855F7,
            widthPx = 512,
            heightPx = 512,
            packagedBytes = 54_155
        ),
        TrophyMedallionAssetSpec(
            rarityKey = "Legendary",
            materialLabel = "Champagne Gold",
            drawableRes = R.drawable.img_trophy_legendary_1796563094920,
            accentHex = 0xFFF4E5B8,
            borderHex = 0xFFD4AF37,
            widthPx = 512,
            heightPx = 512,
            packagedBytes = 55_264
        )
    )

    val allCategories: List<String> = listOf(
        "All",
        "Training",
        "Gym",
        "Nutrition",
        "Consistency",
        "Recovery",
        "Finance",
        "Milestone"
    )

    fun raritySpec(rarity: String): TrophyMedallionAssetSpec {
        return medallionAssets.firstOrNull { it.rarityKey.equals(rarity, ignoreCase = true) }
            ?: medallionAssets.first()
    }

    fun rarityAccentColor(rarity: String): Color = Color(raritySpec(rarity).accentHex)
    fun rarityBorderColor(rarity: String): Color = Color(raritySpec(rarity).borderHex)

    fun iconForAchievement(key: String, category: String): ImageVector = when (key) {
        "ach_first_workout", "ach_10_workouts", "ach_25_workouts", "ach_50_workouts" -> Icons.Default.FitnessCenter
        "ach_100_workouts", "ach_250_workouts", "ach_500_workouts" -> Icons.Default.WorkspacePremium
        "ach_iron_warrior" -> Icons.Default.Shield
        "ach_first_pr", "ach_strength_progression" -> Icons.AutoMirrored.Filled.TrendingUp
        "ach_protein_7" -> Icons.Default.Restaurant
        "ach_meal_prep_master" -> Icons.Default.LocalDining
        "ach_sleep_7" -> Icons.Default.Bedtime
        "ach_budget_smart" -> Icons.Default.AccountBalanceWallet
        "ach_comeback" -> Icons.Default.Replay
        "ach_first_week", "ach_consistency_champ" -> Icons.Default.LocalFireDepartment
        "ach_30_days", "ach_90_days", "ach_180_days" -> Icons.Default.MilitaryTech
        "ach_365_days", "ach_730_days" -> Icons.Default.EmojiEvents
        "ach_first_gym_visit", "ach_gym_10", "ach_gym_25", "ach_gym_50" -> Icons.Default.Storefront
        "ach_gym_100", "ach_gym_250", "ach_gym_500" -> Icons.Default.Star
        "ach_first_month_consistency", "ach_six_month_commitment", "ach_one_year_commitment" -> Icons.Default.CalendarMonth
        "ach_equipment_mastery" -> Icons.Default.Build
        "ach_preparation_protocol", "ach_consistent_preparation" -> Icons.Default.FitnessCenter
        "ach_mobility_master", "ach_recovery_discipline" -> Icons.Default.Bedtime
        "ach_smart_training" -> Icons.Default.Shield
        else -> when (category) {
            "Training" -> Icons.Default.FitnessCenter
            "Gym" -> Icons.Default.Storefront
            "Nutrition" -> Icons.Default.Restaurant
            "Recovery" -> Icons.Default.Bedtime
            "Finance" -> Icons.Default.AccountBalanceWallet
            "Consistency" -> Icons.Default.LocalFireDepartment
            "Milestone" -> Icons.Default.EmojiEvents
            else -> Icons.Default.Verified
        }
    }

    fun destinationForAchievement(category: String, key: String): Pair<BeastRoute, String> = when {
        key == "ach_comeback" -> BeastRoute.BRIEFINGS to "Open Comeback Protocol"
        key == "ach_first_week" -> BeastRoute.REPORTS to "Open Weekly Review"
        category == "Training" -> BeastRoute.TRAIN to "Go to Training"
        category == "Gym" -> BeastRoute.CULT_HUB to "Open Cult Command Centre"
        category == "Nutrition" -> BeastRoute.NUTRITION to "Open Nutrition Log"
        category == "Recovery" -> BeastRoute.RECOVERY to "Open Sleep & Recovery"
        category == "Finance" -> BeastRoute.FINANCE to "Open Fitness Finance"
        category == "Consistency" -> BeastRoute.HABITS to "Open Weekly Discipline"
        category == "Milestone" -> BeastRoute.ROADMAP to "View Transformation Roadmap"
        else -> BeastRoute.HOME to "Return to Dashboard"
    }

    /**
     * Combines [AscensionEngine.evaluateAchievements] with exact real progress calculations
     * for all 12 Cult (`Gym`) achievements (mirroring [com.example.core.CultCommandEngine.evaluateGymAchievementKeys])
     * so every single one of the 33 achievements displays genuine, accurate progress without
     * altering any unlock rules or Room schema.
     */
    fun sigilForAchievement(key: String, category: String): String = when (key) {
        "ach_first_workout" -> "1"
        "ach_10_workouts" -> "10"
        "ach_25_workouts" -> "25"
        "ach_50_workouts" -> "50"
        "ach_100_workouts" -> "100"
        "ach_250_workouts" -> "250"
        "ach_500_workouts" -> "500"
        "ach_iron_warrior" -> "IRON"
        "ach_first_pr" -> "PR"
        "ach_strength_progression" -> "5 PR"
        "ach_protein_7" -> "7D"
        "ach_meal_prep_master" -> "PREP"
        "ach_sleep_7" -> "7N"
        "ach_budget_smart" -> "₹"
        "ach_comeback" -> "RISE"
        "ach_first_week" -> "WK1"
        "ach_consistency_champ" -> "30S"
        "ach_30_days" -> "30D"
        "ach_90_days" -> "90D"
        "ach_180_days" -> "180D"
        "ach_365_days" -> "1Y"
        "ach_730_days" -> "2Y"
        "ach_first_gym_visit" -> "G1"
        "ach_gym_10" -> "G10"
        "ach_gym_25" -> "G25"
        "ach_gym_50" -> "G50"
        "ach_gym_100" -> "G100"
        "ach_gym_250" -> "G250"
        "ach_gym_500" -> "G500"
        "ach_first_month_consistency" -> "1M"
        "ach_six_month_commitment" -> "6M"
        "ach_one_year_commitment" -> "12M"
        "ach_equipment_mastery" -> "EQ"
        "ach_preparation_protocol" -> "PRM"
        "ach_mobility_master" -> "MOB"
        "ach_recovery_discipline" -> "RST"
        "ach_smart_training" -> "GRD"
        "ach_consistent_preparation" -> "5P"
        else -> category.take(3).uppercase()
    }

    fun sortItems(items: List<HallOfLegendsItem>, sort: TrophyHallSortOption): List<HallOfLegendsItem> = when (sort) {
        TrophyHallSortOption.DEFAULT -> items
        TrophyHallSortOption.EARNED_FIRST -> items.sortedWith(
            compareByDescending<HallOfLegendsItem> { it.progress.entity.isUnlocked }
                .thenByDescending { it.progress.progressFraction }
                .thenByDescending { AchievementUnlockCoordinator.rarityPriority(it.progress.entity.rarity) }
        )
        TrophyHallSortOption.CLOSEST -> items.sortedWith(
            compareBy<HallOfLegendsItem> { it.progress.entity.isUnlocked }
                .thenByDescending { it.progress.progressFraction }
                .thenByDescending { AchievementUnlockCoordinator.rarityPriority(it.progress.entity.rarity) }
        )
        TrophyHallSortOption.RARITY -> items.sortedWith(
            compareByDescending<HallOfLegendsItem> { AchievementUnlockCoordinator.rarityPriority(it.progress.entity.rarity) }
                .thenByDescending { it.progress.entity.isUnlocked }
                .thenByDescending { it.progress.progressFraction }
        )
    }

    fun buildHallItems(
        baseEvaluated: List<AscensionEngine.AchievementProgress>,
        gymAttendance: List<GymAttendanceEntity>,
        equipmentProfiles: List<GymEquipmentProfileEntity>,
        workoutSets: List<WorkoutSetEntity>,
        prs: List<PersonalRecordEntity>
    ): List<HallOfLegendsItem> {
        val totalVisits = gymAttendance.size
        val visitsByMonth = gymAttendance.groupingBy { DateUtils.monthKey(it.localDate) }.eachCount()
        val bestMonthVisits = visitsByMonth.values.maxOrNull() ?: 0
        val consistentMonths = visitsByMonth.count { it.value >= 4 }
        val hasEquipmentProfile = equipmentProfiles.any { it.equipmentCsv.isNotBlank() }
        val distinctExercises = workoutSets.filter { it.isCompleted }.map { it.exerciseId }.distinct().size

        return baseEvaluated.map { base ->
            val ach = base.entity
            val enrichedProgress = when (ach.key) {
                "ach_first_gym_visit" -> buildGymProgress(ach, totalVisits, 1, "$totalVisits / 1 gym visit")
                "ach_gym_10" -> buildGymProgress(ach, totalVisits, 10, "$totalVisits / 10 gym visits")
                "ach_gym_25" -> buildGymProgress(ach, totalVisits, 25, "$totalVisits / 25 gym visits")
                "ach_gym_50" -> buildGymProgress(ach, totalVisits, 50, "$totalVisits / 50 gym visits")
                "ach_gym_100" -> buildGymProgress(ach, totalVisits, 100, "$totalVisits / 100 gym visits")
                "ach_gym_250" -> buildGymProgress(ach, totalVisits, 250, "$totalVisits / 250 gym visits")
                "ach_gym_500" -> buildGymProgress(ach, totalVisits, 500, "$totalVisits / 500 gym visits")
                "ach_first_month_consistency" -> buildGymProgress(ach, bestMonthVisits, 12, "$bestMonthVisits / 12 visits in 1 month")
                "ach_six_month_commitment" -> buildGymProgress(ach, consistentMonths, 6, "$consistentMonths / 6 active months (4+ visits/mo)")
                "ach_one_year_commitment" -> buildGymProgress(ach, consistentMonths, 12, "$consistentMonths / 12 active months (4+ visits/mo)")
                "ach_equipment_mastery" -> {
                    val cur = min(distinctExercises, 8) + if (hasEquipmentProfile) 1 else 0
                    val profileText = if (hasEquipmentProfile) "Profile set" else "Set gym profile"
                    buildGymProgress(ach, cur, 9, "$profileText · $distinctExercises / 8 exercises")
                }
                "ach_strength_progression" -> buildGymProgress(ach, prs.size, 5, "${prs.size} / 5 verified PRs")
                else -> base
            }
            val (route, actionLabel) = destinationForAchievement(ach.category, ach.key)
            HallOfLegendsItem(
                progress = enrichedProgress,
                raritySpec = raritySpec(ach.rarity),
                icon = iconForAchievement(ach.key, ach.category),
                milestoneSigil = sigilForAchievement(ach.key, ach.category),
                actionRoute = route,
                actionLabel = actionLabel
            )
        }
    }

    private fun buildGymProgress(
        entity: com.example.data.db.AchievementEntity,
        current: Int,
        target: Int,
        label: String
    ): AscensionEngine.AchievementProgress {
        val clamped = min(max(0, current), target)
        val frac = if (entity.isUnlocked) 1f else (clamped.toFloat() / max(1, target).toFloat()).coerceIn(0f, 1f)
        return AscensionEngine.AchievementProgress(
            entity = entity,
            currentValue = clamped,
            targetValue = target,
            progressFraction = frac,
            progressLabel = label,
            meetsUnlockCriteria = clamped >= target
        )
    }
}
