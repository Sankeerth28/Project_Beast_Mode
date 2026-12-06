package com.example.ui.character

import com.example.data.db.AchievementEntity
import com.example.ui.theme.AscensionGraphicsQuality

/**
 * Immutable UI event representing a genuinely newly unlocked achievement (or an isolated
 * read-only preview triggered from Hall of Legends).
 *
 * Strict preservation guarantee: this event NEVER mutates XP or Room records; it only
 * reflects an achievement that was already persisted as unlocked by [com.example.data.BeastRepository].
 */
data class AchievementUnlockEvent(
    val eventId: String,
    val achievementKey: String,
    val title: String,
    val description: String,
    val rarity: String,
    val category: String,
    val xpReward: Int,
    val unlockedDate: String,
    val isPreview: Boolean = false
) {
    val isHighPrestige: Boolean
        get() = rarity.equals("Rare", ignoreCase = true) ||
            rarity.equals("Epic", ignoreCase = true) ||
            rarity.equals("Legendary", ignoreCase = true)
}

/**
 * Pure JVM-testable session coordinator that watches [AchievementEntity] list updates
 * and emits [AchievementUnlockEvent]s ONLY when an achievement genuinely transitions
 * from locked -> unlocked during the active session.
 *
 * Guarantees:
 * - Cold-start baseline absorption: already-unlocked achievements on launch NEVER replay.
 * - Deduplication: each achievement key emits at most once per session (recomposition-safe).
 * - Gamification toggle compliance: suppresses live unlock banners if gamification is disabled.
 * - FIFO queue support when multiple achievements unlock simultaneously (e.g., completing a workout).
 */
class AchievementUnlockCoordinator {
    private var baselineInitialized: Boolean = false
    private val knownUnlockedKeys = mutableSetOf<String>()
    private val emittedEventIds = mutableSetOf<String>()
    private val consumedEventIds = mutableSetOf<String>()
    private val pendingQueue = ArrayDeque<AchievementUnlockEvent>()

    fun evaluate(
        achievements: List<AchievementEntity>,
        gamificationEnabled: Boolean
    ): AchievementUnlockEvent? {
        if (achievements.isEmpty()) return currentPending()

        val unlockedNow = achievements.filter { it.isUnlocked }
        if (!baselineInitialized) {
            baselineInitialized = true
            unlockedNow.forEach { knownUnlockedKeys.add(it.key) }
            return null
        }

        val newlyUnlocked = unlockedNow.filter { it.key !in knownUnlockedKeys }
        newlyUnlocked.forEach { knownUnlockedKeys.add(it.key) }

        if (!gamificationEnabled) {
            return currentPending()
        }

        // Order higher-prestige achievements first when multiple unlock together
        val orderedNew = newlyUnlocked.sortedByDescending { rarityPriority(it.rarity) }
        orderedNew.forEach { ach ->
            val eventId = "ach_unlock_${ach.key}_${ach.unlockedDate.ifBlank { "live" }}"
            if (eventId !in emittedEventIds && eventId !in consumedEventIds) {
                emittedEventIds.add(eventId)
                pendingQueue.addLast(
                    AchievementUnlockEvent(
                        eventId = eventId,
                        achievementKey = ach.key,
                        title = ach.title,
                        description = ach.description,
                        rarity = ach.rarity,
                        category = ach.category,
                        xpReward = ach.xpReward,
                        unlockedDate = ach.unlockedDate,
                        isPreview = false
                    )
                )
            }
        }
        return currentPending()
    }

    fun currentPending(): AchievementUnlockEvent? {
        while (pendingQueue.isNotEmpty() && pendingQueue.first().eventId in consumedEventIds) {
            pendingQueue.removeFirst()
        }
        return pendingQueue.firstOrNull()
    }

    fun markConsumed(eventId: String): AchievementUnlockEvent? {
        consumedEventIds.add(eventId)
        while (pendingQueue.isNotEmpty() && pendingQueue.first().eventId in consumedEventIds) {
            pendingQueue.removeFirst()
        }
        return pendingQueue.firstOrNull()
    }

    fun pendingCount(): Int = pendingQueue.count { it.eventId !in consumedEventIds }

    companion object {
        fun rarityPriority(rarity: String): Int = when (rarity.lowercase()) {
            "legendary" -> 5
            "epic" -> 4
            "rare" -> 3
            "uncommon" -> 2
            else -> 1
        }

        fun buildPreviewEvent(achievement: AchievementEntity): AchievementUnlockEvent {
            return AchievementUnlockEvent(
                eventId = "preview_${achievement.key}_${System.nanoTime()}",
                achievementKey = achievement.key,
                title = achievement.title,
                description = achievement.description,
                rarity = achievement.rarity,
                category = achievement.category,
                xpReward = achievement.xpReward,
                unlockedDate = achievement.unlockedDate.ifBlank { "Preview Only" },
                isPreview = true
            )
        }
    }
}

/**
 * Restrained ceremonial haptics gate for Phase 5 Stage C.
 *
 * Ensures haptics are:
 * - Respectful of user settings (`rankUpHapticsEnabled` & `!reducedMotion`)
 * - Respectful of Performance Mode (`graphicsQuality != PERFORMANCE`)
 * - Deduplicated by unique event ID so recompositions never fire repeated buzzes
 * - Reserved exclusively for genuinely meaningful milestones (rank advancement,
 *   significant achievement unlocks, or confirmed mission completions).
 */
class AscensionHapticsGate {
    enum class MilestoneKind {
        RANK_ADVANCEMENT,
        SIGNIFICANT_ACHIEVEMENT,
        MISSION_COMPLETED
    }

    private val firedEventIds = mutableSetOf<String>()

    fun shouldTrigger(
        eventId: String,
        kind: MilestoneKind,
        hapticsEnabled: Boolean,
        reducedMotion: Boolean,
        graphicsQuality: AscensionGraphicsQuality,
        isPreview: Boolean = false
    ): Boolean {
        if (isPreview) return false
        if (!hapticsEnabled || reducedMotion) return false
        if (graphicsQuality == AscensionGraphicsQuality.PERFORMANCE) return false
        if (eventId.isBlank() || eventId in firedEventIds) return false

        // Keep haptics genuinely restrained & meaningful
        val allowed = when (kind) {
            MilestoneKind.RANK_ADVANCEMENT -> true
            MilestoneKind.SIGNIFICANT_ACHIEVEMENT -> true
            MilestoneKind.MISSION_COMPLETED -> true
        }
        if (allowed) {
            firedEventIds.add(eventId)
        }
        return allowed
    }
}
