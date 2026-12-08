package com.example.ui.character

import com.example.core.AscensionEngine

/**
 * Immutable event payload representing a real or preview-only rank ascension transition.
 * Strictly read-only: displaying or dismissing this event NEVER mutates XP, titles, themes,
 * achievements, rank thresholds, or workout data.
 */
data class RankUpTransitionEvent(
    val eventId: String,
    val previousRank: AscensionEngine.CharacterRankSpec,
    val newRank: AscensionEngine.CharacterRankSpec,
    val crossedRanks: List<AscensionEngine.CharacterRankSpec>,
    val newlyUnlockedTitles: List<String>,
    val newlyUnlockedThemeIds: List<String>,
    val totalXp: Int,
    val isPreviewOnly: Boolean = false,
    val appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
) {
    val isMultiRankJump: Boolean
        get() = crossedRanks.size > 1
}

/**
 * Pure, deterministic coordinator preventing duplicate rank-up celebrations across:
 * - Initial cold-start Room stream emissions / historical XP replay
 * - Compose recompositions & navigation transitions
 * - Configuration changes (rotation / foldable resize)
 * - Duplicate identical XP updates
 *
 * Also supports multi-rank jumps when a single XP award crosses multiple thresholds.
 */
class RankUpEventCoordinator {

    private var lastObservedRankIndex: Int = -1
    private val consumedEventIds = LinkedHashSet<String>()

    /**
     * Evaluates an updated XP total against [customThresholdsCsv].
     * Returns a [RankUpTransitionEvent] ONLY when the user genuinely advances above
     * a previously observed baseline rank while [gamificationEnabled] is true and this
     * transition has not already been emitted/consumed.
     */
    fun evaluate(
        totalXp: Int,
        customThresholdsCsv: String,
        gamificationEnabled: Boolean,
        appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
    ): RankUpTransitionEvent? {
        val rankState = AscensionEngine.computeCharacterRank(totalXp, customThresholdsCsv)
        val currentIndex = rankState.currentRank.index

        // First observation establishes baseline silently — never replays historical XP as a new rank-up
        if (lastObservedRankIndex < 0) {
            lastObservedRankIndex = currentIndex
            return null
        }

        if (currentIndex <= lastObservedRankIndex) {
            lastObservedRankIndex = currentIndex
            return null
        }

        val previousIndex = lastObservedRankIndex
        lastObservedRankIndex = currentIndex

        if (!gamificationEnabled) {
            return null
        }

        val eventId = "rankup_${previousIndex}_to_${currentIndex}_xp_${totalXp}"
        if (eventId in consumedEventIds) {
            return null
        }
        consumedEventIds.add(eventId)

        return buildTransitionEvent(
            eventId = eventId,
            previousRankIndex = previousIndex,
            newRankIndex = currentIndex,
            totalXp = totalXp,
            isPreviewOnly = false,
            appearanceStyle = appearanceStyle
        )
    }

    fun markConsumed(eventId: String) {
        consumedEventIds.add(eventId)
    }

    fun isConsumed(eventId: String): Boolean = eventId in consumedEventIds

    companion object {
        /**
         * Builds a read-only [RankUpTransitionEvent] from [previousRankIndex] to [newRankIndex].
         * Collects ONLY actual newly unlocked titles and theme IDs localized for [appearanceStyle].
         */
        fun buildTransitionEvent(
            eventId: String,
            previousRankIndex: Int,
            newRankIndex: Int,
            totalXp: Int,
            isPreviewOnly: Boolean,
            appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
        ): RankUpTransitionEvent {
            val specs = AscensionEngine.defaultRankSpecs
            val clampedPrev = previousRankIndex.coerceIn(0, specs.lastIndex)
            val clampedNew = newRankIndex.coerceIn(clampedPrev, specs.lastIndex)

            val prevSpec = specs[clampedPrev]
            val newSpec = specs[clampedNew]
            val crossed = if (clampedNew > clampedPrev) {
                specs.subList(clampedPrev + 1, clampedNew + 1)
            } else {
                listOf(newSpec)
            }

            val prevTitles = specs.take(clampedPrev + 1)
                .map { AscensionEngine.rankDisplayTitle(it.index, appearanceStyle) }
                .toSet()
            val newTitles = crossed
                .map { AscensionEngine.rankDisplayTitle(it.index, appearanceStyle) }
                .filter { it !in prevTitles }
                .distinct()

            val prevThemes = specs.take(clampedPrev + 1).mapNotNull { it.unlockedThemeId }.toSet()
            val newThemes = crossed.mapNotNull { it.unlockedThemeId }.filter { it !in prevThemes }.distinct()

            return RankUpTransitionEvent(
                eventId = eventId,
                previousRank = prevSpec,
                newRank = newSpec,
                crossedRanks = crossed,
                newlyUnlockedTitles = newTitles,
                newlyUnlockedThemeIds = newThemes,
                totalXp = totalXp,
                isPreviewOnly = isPreviewOnly,
                appearanceStyle = appearanceStyle
            )
        }

        /**
         * Creates an isolated preview-only ceremony transition that NEVER modifies real XP or state.
         */
        fun buildPreviewEvent(
            fromRankIndex: Int,
            toRankIndex: Int,
            thresholds: List<Int> = AscensionEngine.defaultRankSpecs.map { it.defaultXp },
            appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
        ): RankUpTransitionEvent {
            val safeFrom = fromRankIndex.coerceIn(0, AscensionEngine.defaultRankSpecs.lastIndex - 1)
            val safeTo = toRankIndex.coerceIn(safeFrom + 1, AscensionEngine.defaultRankSpecs.lastIndex)
            val previewXp = thresholds.getOrElse(safeTo) { AscensionEngine.defaultRankSpecs[safeTo].defaultXp }
            return buildTransitionEvent(
                eventId = "preview_${safeFrom}_to_${safeTo}_${appearanceStyle.key}",
                previousRankIndex = safeFrom,
                newRankIndex = safeTo,
                totalXp = previewXp,
                isPreviewOnly = true,
                appearanceStyle = appearanceStyle
            )
        }
    }
}
