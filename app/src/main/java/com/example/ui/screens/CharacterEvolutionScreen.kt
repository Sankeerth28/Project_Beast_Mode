package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AscensionRpgEngine
import com.example.ui.character.AscensionCharacterChamberStage
import com.example.ui.character.AscensionRankUpCeremony
import com.example.ui.character.AscensionSkillTreeSection
import com.example.ui.character.Character3DAnimationClip
import com.example.ui.character.CharacterAttributeRadarCanvas
import com.example.ui.character.CharacterChamberRenderMode
import com.example.ui.character.CharacterCosmeticLoadout
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.character.CharacterHeroStage
import com.example.ui.character.CharacterInspectionDialog
import com.example.ui.character.CharacterStageRenderPlan
import com.example.ui.character.FullscreenCharacter3DChamberDialog
import com.example.ui.character.Live3DCosmeticWardrobeSection
import com.example.ui.character.RankUpEventCoordinator
import com.example.ui.character.RankUpTransitionEvent
import com.example.ui.character.RpgQuestsAndCampaignsSection
import com.example.ui.character.VirtualRpgAttributesCard
import com.example.ui.components.AscensionPrimaryButton
import com.example.ui.components.AscensionSecondaryButton
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.components.BeastBadge
import com.example.ui.components.CharacterRankEmblem
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.BeastThemeCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

/**
 * Phase 5 Stage A — Character Command Centre.
 *
 * Transforms the Character Evolution screen into an immersive AAA-inspired player status
 * environment anchored by the original Stage 1 Initiate warrior pilot illustration.
 *
 * Preservation guarantees:
 * - Uses 100% existing XP ledger (`state.xpTransactions`), rank thresholds (`AscensionEngine`),
 *   6 real-data attributes, 7 unlockable theme IDs, and equipped title persistence.
 * - Zero new Room tables/columns or invented progression formulas.
 * - Previewing locked ranks never unlocks rewards or mutates XP.
 * - Zero native Filament 3D renderer initialization until verified artist-sculpted 3D character
 *   assets exist (preserving Phase 4.1/4.1.1 single-renderer safety).
 */
@Composable
fun CharacterEvolutionScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit
) {
    val colors = AscensionTheme.colors
    val graphics = AscensionTheme.graphics
    val today = remember { DateUtils.todayIso() }
    val totalXp = remember(state.xpTransactions) { state.xpTransactions.sumOf { it.xpAmount } }
    val rankState = remember(totalXp, state.settings.customRankThresholdsCsv) {
        AscensionEngine.computeCharacterRank(totalXp, state.settings.customRankThresholdsCsv)
    }
    val transformationDay = remember(state.profile.transformationStartDate) {
        if (state.profile.transformationStartDate.isBlank()) null
        else DateUtils.transformationDayNumber(state.profile.transformationStartDate)
    }
    val appearanceStyle = remember(state.personalizationProfile?.characterAppearanceStyle) {
        AscensionEngine.resolveAppearanceStyle(state.personalizationProfile)
    }
    val phaseLabel = remember(transformationDay, appearanceStyle) {
        AscensionEngine.transformationPhase(transformationDay ?: 1, appearanceStyle)
    }
    val styleDefaultTitle = remember(rankState.currentRank.index, appearanceStyle) {
        AscensionEngine.rankDisplayTitle(rankState.currentRank.index, appearanceStyle)
    }
    val equippedTitle = remember(state.settings.selectedTitleOverride, styleDefaultTitle) {
        state.settings.selectedTitleOverride.ifBlank { styleDefaultTitle }
    }
    val attributes = remember(
        state.sessions, state.personalRecords, state.foodLogs, state.waterLogs,
        state.sleepLogs, state.stepLogs, state.cardioSessions, state.recoveryLogs,
        state.habitLogs, state.expenses, state.goals, state.profile
    ) {
        AscensionEngine.computeCharacterAttributes(
            sessions = state.sessions, prs = state.personalRecords, foodLogs = state.foodLogs,
            waterLogs = state.waterLogs, sleepLogs = state.sleepLogs, stepLogs = state.stepLogs,
            cardioSessions = state.cardioSessions, recoveryLogs = state.recoveryLogs,
            habitLogs = state.habitLogs, expenses = state.expenses,
            goals = state.goals, profile = state.profile, todayIso = today
        )
    }

    val activeReactionClip by viewModel.activeCharacterReactionClip.collectAsStateWithLifecycle()
    val cosmeticLoadout = remember(state.characterLoadout, state.warriorHelmetEnabled) {
        CharacterCosmeticLoadout(
            armorFinishId = state.characterLoadout.armorFinishId,
            crownStyleId = state.characterLoadout.crownStyleId,
            capeStyleId = state.characterLoadout.capeStyleId,
            auraColorId = state.characterLoadout.auraColorId,
            pedestalStyleId = state.characterLoadout.pedestalStyleId,
            idleClipName = state.characterLoadout.idlePoseId,
            renderModeKey = state.characterLoadout.renderModePreference,
            helmetEnabled = state.warriorHelmetEnabled
        )
    }
    val unlockedSkillNodeIds = remember(state.skillTreeNodes) {
        state.skillTreeNodes.filter { it.unlocked }.map { it.nodeId }.toSet()
    }
    val unlockedCosmeticIds = remember(rankState.currentRank.index, state.unlockedCosmetics, unlockedSkillNodeIds) {
        AscensionRpgEngine.resolveUnlockedCosmeticIds(
            currentRankIndex = rankState.currentRank.index,
            persistedUnlocked = state.unlockedCosmetics,
            unlockedSkillNodeIds = unlockedSkillNodeIds
        )
    }
    val (virtualAttributes, restProtectionReason) = remember(
        state.sessions, state.personalRecords, state.foodLogs, state.waterLogs,
        state.sleepLogs, state.stepLogs, state.cardioSessions, state.recoveryLogs,
        state.habitLogs, state.workoutLifecycleLogs, state.bodyDiscomfortReports,
        state.womensWellnessPreferences, state.personalizationProfile, state.goals, today
    ) {
        AscensionRpgEngine.computeVirtualAttributes(
            sessions = state.sessions,
            prs = state.personalRecords,
            foodLogs = state.foodLogs,
            waterLogs = state.waterLogs,
            sleepLogs = state.sleepLogs,
            stepLogs = state.stepLogs,
            cardioSessions = state.cardioSessions,
            recoveryLogs = state.recoveryLogs,
            habitLogs = state.habitLogs,
            lifecycleLogs = state.workoutLifecycleLogs,
            activeDiscomfortReports = state.bodyDiscomfortReports.filter { it.isActive },
            womensPrefs = state.womensWellnessPreferences,
            personalization = state.personalizationProfile,
            goals = state.goals,
            todayIso = today
        )
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Status, 1=Loadout, 2=Ranks, 3=RPG
    var previewRankIndex by remember { mutableStateOf<Int?>(null) }
    var showInspectDialog by remember { mutableStateOf(false) }
    var showThresholdEditor by remember { mutableStateOf(false) }
    var previewCeremonyEvent by remember { mutableStateOf<RankUpTransitionEvent?>(null) }

    val displayedRankIndex = previewRankIndex ?: rankState.currentRank.index
    val displayedRankSpec = AscensionEngine.defaultRankSpecs.getOrElse(displayedRankIndex) { rankState.currentRank }
    val renderPlan = remember(displayedRankIndex, graphics.quality, graphics.reducedMotion, appearanceStyle) {
        CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = displayedRankIndex,
            graphicsQuality = graphics.quality,
            reducedMotion = graphics.reducedMotion,
            appearanceStyle = appearanceStyle
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("character_evolution_screen")
    ) {
        val isExpandedWidth = maxWidth >= 740.dp
        val expandedStageHeight = (maxHeight - 24.dp).coerceIn(420.dp, 680.dp)
        val adaptiveStageHeight = when {
            maxWidth < 360.dp -> 420.dp
            maxWidth < 420.dp -> 456.dp
            else -> 482.dp
        }

        if (isExpandedWidth) {
            // Canonical Two-Pane Expanded Layout (Tablets / Foldables): Living 3D Chamber Left | Command Right
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                AscensionCharacterChamberStage(
                    playerName = state.profile.name,
                    transformationDay = transformationDay,
                    phaseLabel = phaseLabel,
                    rankState = rankState,
                    previewRankIndex = previewRankIndex,
                    equippedTitle = equippedTitle,
                    renderPlan = renderPlan,
                    cosmeticLoadout = cosmeticLoadout,
                    activeReactionClip = activeReactionClip,
                    onClearReactionClip = { viewModel.clearCharacterReaction() },
                    onRenderModeChange = { viewModel.setCharacterChamberRenderMode(it) },
                    onToggleHelmet = { viewModel.setWarriorHelmetEnabled(it) },
                    onInspectCharacter = { showInspectDialog = true },
                    onEditThresholds = { showThresholdEditor = true },
                    onClearPreview = { previewRankIndex = null },
                    stageHeight = expandedStageHeight,
                    appearanceStyle = appearanceStyle,
                    modifier = Modifier
                        .weight(0.46f)
                        .clip(RoundedCornerShape(24.dp))
                )
                Box(modifier = Modifier.weight(0.54f)) {
                    CharacterCommandContentColumn(
                        includeHeroHeader = false,
                        state = state,
                        viewModel = viewModel,
                        rankState = rankState,
                        attributes = attributes,
                        virtualAttributes = virtualAttributes,
                        restProtectionReason = restProtectionReason,
                        cosmeticLoadout = cosmeticLoadout,
                        unlockedCosmeticIds = unlockedCosmeticIds,
                        activeReactionClip = activeReactionClip,
                        equippedTitle = equippedTitle,
                        transformationDay = transformationDay,
                        phaseLabel = phaseLabel,
                        renderPlan = renderPlan,
                        stageHeight = adaptiveStageHeight,
                        selectedTab = selectedTab,
                        previewRankIndex = previewRankIndex,
                        onSelectTab = { selectedTab = it },
                        onPreviewRank = { previewRankIndex = it },
                        onClearPreview = { previewRankIndex = null },
                        onInspectCharacter = { showInspectDialog = true },
                        onEditThresholds = { showThresholdEditor = true },
                        onSelectTheme = { optionId, optionName ->
                            viewModel.saveSettings(state.settings.copy(selectedThemeId = optionId))
                            viewModel.notify("Theme switched to $optionName.")
                        },
                        onSelectTitle = { title ->
                            viewModel.saveSettings(state.settings.copy(selectedTitleOverride = title))
                            viewModel.notify("Character title set to $title.")
                        },
                        onSelectAppearanceStyle = { style ->
                            viewModel.setCharacterAppearanceStyle(style.key)
                        },
                        onLockedNotice = { msg -> viewModel.notify(msg) },
                        onPreviewCeremony = {
                            val fromIdx = rankState.currentRank.index.coerceAtMost(AscensionEngine.defaultRankSpecs.lastIndex - 1)
                            val toIdx = (previewRankIndex ?: (fromIdx + 1))
                                .coerceIn(fromIdx + 1, AscensionEngine.defaultRankSpecs.lastIndex)
                            previewCeremonyEvent = RankUpEventCoordinator.buildPreviewEvent(
                                fromRankIndex = fromIdx,
                                toRankIndex = toIdx,
                                thresholds = rankState.thresholds,
                                appearanceStyle = appearanceStyle
                            )
                        },
                        onNavigate = onNavigate
                    )
                }
            }
        } else {
            // Mobile-First Vertical Command Centre with full-bleed Living 3D Chamber Stage
            CharacterCommandContentColumn(
                includeHeroHeader = true,
                state = state,
                viewModel = viewModel,
                rankState = rankState,
                attributes = attributes,
                virtualAttributes = virtualAttributes,
                restProtectionReason = restProtectionReason,
                cosmeticLoadout = cosmeticLoadout,
                unlockedCosmeticIds = unlockedCosmeticIds,
                activeReactionClip = activeReactionClip,
                equippedTitle = equippedTitle,
                transformationDay = transformationDay,
                phaseLabel = phaseLabel,
                renderPlan = renderPlan,
                stageHeight = adaptiveStageHeight,
                selectedTab = selectedTab,
                previewRankIndex = previewRankIndex,
                onSelectTab = { selectedTab = it },
                onPreviewRank = { previewRankIndex = it },
                onClearPreview = { previewRankIndex = null },
                onInspectCharacter = { showInspectDialog = true },
                onEditThresholds = { showThresholdEditor = true },
                onSelectTheme = { optionId, optionName ->
                    viewModel.saveSettings(state.settings.copy(selectedThemeId = optionId))
                    viewModel.notify("Theme switched to $optionName.")
                },
                onSelectTitle = { title ->
                    viewModel.saveSettings(state.settings.copy(selectedTitleOverride = title))
                    viewModel.notify("Character title set to $title.")
                },
                onSelectAppearanceStyle = { style ->
                    viewModel.setCharacterAppearanceStyle(style.key)
                },
                onLockedNotice = { msg -> viewModel.notify(msg) },
                onPreviewCeremony = {
                    val fromIdx = rankState.currentRank.index.coerceAtMost(AscensionEngine.defaultRankSpecs.lastIndex - 1)
                    val toIdx = (previewRankIndex ?: (fromIdx + 1))
                        .coerceIn(fromIdx + 1, AscensionEngine.defaultRankSpecs.lastIndex)
                    previewCeremonyEvent = RankUpEventCoordinator.buildPreviewEvent(
                        fromRankIndex = fromIdx,
                        toRankIndex = toIdx,
                        thresholds = rankState.thresholds,
                        appearanceStyle = appearanceStyle
                    )
                },
                onNavigate = onNavigate
            )
        }
    }

    if (showInspectDialog) {
        FullscreenCharacter3DChamberDialog(
            rankSpec = displayedRankSpec,
            renderPlan = renderPlan,
            cosmeticLoadout = cosmeticLoadout,
            appearanceStyle = appearanceStyle,
            onToggleHelmet = { viewModel.setWarriorHelmetEnabled(it) },
            onDismiss = { showInspectDialog = false }
        )
    }

    previewCeremonyEvent?.let { ceremonyPreview ->
        AscensionRankUpCeremony(
            event = ceremonyPreview,
            onInspectEvolution = { previewCeremonyEvent = null },
            onContinue = { previewCeremonyEvent = null }
        )
    }

    if (showThresholdEditor) {
        RankThresholdEditorDialog(
            initialCsv = state.settings.customRankThresholdsCsv,
            onDismiss = { showThresholdEditor = false },
            onSave = { sanitized ->
                viewModel.saveSettings(state.settings.copy(customRankThresholdsCsv = sanitized))
                viewModel.notify("Rank XP thresholds updated.")
                showThresholdEditor = false
            }
        )
    }
}

@Composable
private fun CharacterCommandContentColumn(
    includeHeroHeader: Boolean,
    state: BeastAppState,
    viewModel: BeastViewModel,
    rankState: AscensionEngine.CharacterRankState,
    attributes: List<AscensionEngine.CharacterAttribute>,
    virtualAttributes: List<AscensionRpgEngine.VirtualRpgAttribute>,
    restProtectionReason: String?,
    cosmeticLoadout: CharacterCosmeticLoadout,
    unlockedCosmeticIds: Set<String>,
    activeReactionClip: Character3DAnimationClip?,
    equippedTitle: String,
    transformationDay: Int?,
    phaseLabel: String,
    renderPlan: CharacterStageRenderPlan,
    stageHeight: androidx.compose.ui.unit.Dp,
    selectedTab: Int,
    previewRankIndex: Int?,
    onSelectTab: (Int) -> Unit,
    onPreviewRank: (Int) -> Unit,
    onClearPreview: () -> Unit,
    onInspectCharacter: () -> Unit,
    onEditThresholds: () -> Unit,
    onSelectTheme: (String, String) -> Unit,
    onSelectTitle: (String) -> Unit,
    onSelectAppearanceStyle: (AscensionEngine.CharacterAppearanceStyle) -> Unit,
    onLockedNotice: (String) -> Unit,
    onPreviewCeremony: () -> Unit,
    onNavigate: (BeastRoute) -> Unit
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val tabLabels = listOf("Status", "Loadout", "Ranks", "RPG")

    val previewAndFocus: (Int) -> Unit = { idx ->
        onPreviewRank(idx)
        if (includeHeroHeader) {
            scope.launch {
                if (motion.reducedMotion) listState.scrollToItem(0)
                else listState.animateScrollToItem(0)
            }
        }
    }

    val activeStyle = remember(state.personalizationProfile?.characterAppearanceStyle) {
        AscensionEngine.resolveAppearanceStyle(state.personalizationProfile)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("character_command_list"),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (includeHeroHeader) {
            item(key = "hero_stage") {
                AscensionCharacterChamberStage(
                    playerName = state.profile.name,
                    transformationDay = transformationDay,
                    phaseLabel = phaseLabel,
                    rankState = rankState,
                    previewRankIndex = previewRankIndex,
                    equippedTitle = equippedTitle,
                    renderPlan = renderPlan,
                    cosmeticLoadout = cosmeticLoadout,
                    activeReactionClip = activeReactionClip,
                    onClearReactionClip = { viewModel.clearCharacterReaction() },
                    onRenderModeChange = { viewModel.setCharacterChamberRenderMode(it) },
                    onToggleHelmet = { viewModel.setWarriorHelmetEnabled(it) },
                    onInspectCharacter = onInspectCharacter,
                    onEditThresholds = onEditThresholds,
                    onClearPreview = onClearPreview,
                    stageHeight = stageHeight,
                    appearanceStyle = activeStyle
                )
            }
        }

        // Responsive 3-Mode Command Bar (48dp touch targets, never clips)
        item(key = "command_tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.cardBg)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabLabels.forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.spartanGold.copy(alpha = 0.20f) else Color.Transparent)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) colors.spartanGold.copy(alpha = 0.7f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(role = Role.Tab) { onSelectTab(idx) }
                            .testTag("character_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) colors.champagneGold else colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                // Quick Destination Bar: Hall of Trophies + Muscle Map
                item(key = "status_destinations") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AscensionPrimaryButton(
                            text = "Trophy Room",
                            icon = Icons.Default.EmojiEvents,
                            onClick = { onNavigate(BeastRoute.TROPHIES) },
                            containerColor = colors.spartanGold,
                            contentColor = Color(0xFF08090D),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_trophies_from_character")
                        )
                        AscensionSecondaryButton(
                            text = "Muscle Map",
                            icon = Icons.Default.AccessibilityNew,
                            onClick = { onNavigate(BeastRoute.MUSCLE_MAP) },
                            borderColor = colors.systemBlue.copy(alpha = 0.55f),
                            contentColor = colors.systemBlue,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_muscle_map_from_character")
                        )
                    }
                }

                // Next Rank Unlock & Upcoming Rewards Panel
                item(key = "next_milestone_panel") {
                    NextRankRewardBanner(
                        rankState = rankState,
                        appearanceStyle = activeStyle,
                        onPreviewNext = {
                            rankState.nextRank?.let { next ->
                                previewAndFocus(next.index)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // 6 Real-Data Character Attributes (Hex Radar + Clean Optical Bars)
                item(key = "attributes_panel") {
                    CharacterAttributesSection(
                        attributes = attributes,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Phase 7B — 7 Rest-Protected Virtual RPG Attributes (hideable, non-clinical)
                item(key = "virtual_rpg_attributes_panel") {
                    VirtualRpgAttributesCard(
                        attributes = virtualAttributes,
                        restProtectionReason = restProtectionReason,
                        hidden = state.characterLoadout.hideVirtualAttributes,
                        onToggleHidden = { viewModel.setHideVirtualAttributes(it) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            1 -> {
                // Phase 7A/7B — Live 3D Cosmetic Wardrobe (equips immediately onto 3D Character)
                item(key = "live_3d_cosmetic_wardrobe") {
                    Live3DCosmeticWardrobeSection(
                        loadout = state.characterLoadout,
                        unlockedCosmeticIds = unlockedCosmeticIds,
                        onEquipCosmetic = { slot, id, name -> viewModel.equipCosmetic(slot, id, name) },
                        onLockedTap = onLockedNotice,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                // Inclusive Character Evolution Style Selector (independent of gender identity)
                item(key = "character_appearance_style_card") {
                    val activeStyle = AscensionEngine.resolveAppearanceStyle(state.personalizationProfile)
                    AscensionSurfaceCard(
                        accentColor = colors.spartanGold.copy(alpha = 0.45f),
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .testTag("character_appearance_style_card")
                    ) {
                        Text(
                            text = "ASCENSION IDENTITY STYLE (ALL RANKS EQUAL XP)",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Choose how rank names and titles appear (e.g. ${AscensionEngine.rankDisplayName(3, activeStyle)} -> ${AscensionEngine.rankDisplayName(8, activeStyle)} -> ${AscensionEngine.rankDisplayName(9, activeStyle)}). Switching style never changes XP, unlocks, or history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AscensionEngine.CharacterAppearanceStyle.entries.forEach { style ->
                                val selected = style == activeStyle
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectAppearanceStyle(style) },
                                    label = {
                                        Text(
                                            text = style.label.replace(" Ascension", "").replace(" Warrior", ""),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("character_style_${style.key.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Prominent Equipped Title Showcase
                item(key = "equipped_title_showcase") {
                    com.example.ui.character.EquippedTitleShowcaseCard(
                        equippedTitle = equippedTitle,
                        rankState = rankState,
                        appearanceStyle = activeStyle,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Collectible Character Titles Grid (Earned Equippable + Locked Preview)
                item(key = "titles_loadout") {
                    com.example.ui.character.CollectibleTitlesGridSection(
                        rankState = rankState,
                        equippedTitle = equippedTitle,
                        onSelectTitle = onSelectTitle,
                        onLockedTitleTap = { spec, thresholdXp ->
                            val locTitle = AscensionEngine.rankDisplayTitle(spec.index, activeStyle)
                            val locRank = AscensionEngine.rankDisplayName(spec.index, activeStyle)
                            onLockedNotice("Locked title '$locTitle' unlocks at Level ${spec.level} $locRank ($thresholdXp XP).")
                        },
                        appearanceStyle = activeStyle,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // All 7 Unlockable Themes with Live Miniature Visual Theme Previews
                item(key = "themes_loadout") {
                    com.example.ui.character.MiniatureThemePreviewSection(
                        rankState = rankState,
                        selectedThemeId = state.settings.selectedThemeId,
                        onSelectTheme = onSelectTheme,
                        onLockedThemeTap = { option ->
                            val reqRank = AscensionEngine.rankDisplayName(
                                (option.requiredRankLevel - 1).coerceIn(0, AscensionEngine.defaultRankSpecs.lastIndex),
                                activeStyle
                            )
                            onLockedNotice("Locked theme '${option.name}' unlocks at Level ${option.requiredRankLevel} $reqRank.")
                        },
                        appearanceStyle = activeStyle,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // 10-Rank Cosmetic Evolution Gallery (Honest artwork-only disclosure, tap to preview)
                item(key = "cosmetics_roadmap_note") {
                    com.example.ui.character.CosmeticEvolutionGalleryCard(
                        rankState = rankState,
                        previewRankIndex = previewRankIndex,
                        onPreviewRank = { idx -> previewAndFocus(idx) },
                        appearanceStyle = activeStyle,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            2 -> {
                // Cinematic 10-Rank Ascension Path Header + Non-Mutating Ceremony Preview
                item(key = "ranks_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CINEMATIC ASCENSION PATH",
                                    style = AscensionTextStyles.sectionKicker,
                                    color = colors.champagneGold
                                )
                                Text(
                                    text = "Ten evolution stages from ${AscensionEngine.rankDisplayName(0, activeStyle)} to ${AscensionEngine.rankDisplayName(9, activeStyle)}. Tap any rank to preview without unlocking.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            TextButton(
                                onClick = onEditThresholds,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Edit Tiers", color = colors.systemBlue, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // Isolated non-mutating Rank-Up Ceremony Preview trigger for testing
                        AscensionSecondaryButton(
                            text = "Preview Rank-Up Ceremony (No XP Change)",
                            icon = Icons.Default.AutoAwesome,
                            onClick = onPreviewCeremony,
                            borderColor = colors.spartanGold.copy(alpha = 0.55f),
                            contentColor = colors.champagneGold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_rankup_ceremony_btn")
                        )
                    }
                }

                itemsIndexed(AscensionEngine.defaultRankSpecs, key = { _, spec -> spec.index }) { idx, spec ->
                    val threshold = rankState.thresholds.getOrElse(idx) { spec.defaultXp }
                    val reached = rankState.totalXp >= threshold
                    val isCurrent = idx == rankState.currentRank.index
                    val isPreviewed = previewRankIndex == idx
                    val visualSpec = CharacterEvolutionAssetManifest.specForRankIndex(idx, activeStyle)

                    AscensionPathRankCard(
                        spec = spec,
                        visualSpec = visualSpec,
                        appearanceStyle = activeStyle,
                        thresholdXp = threshold,
                        isReached = reached,
                        isCurrent = isCurrent,
                        isPreviewed = isPreviewed,
                        isLast = idx == AscensionEngine.defaultRankSpecs.lastIndex,
                        onPreview = { previewAndFocus(idx) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            3 -> {
                // Phase 7B — 6-Branch Skill Tree, Dynamic Quests & Optional Pausable Boss Campaigns
                item(key = "rpg_skill_tree") {
                    AscensionSkillTreeSection(
                        nodes = state.skillTreeNodes,
                        onSyncSkills = { viewModel.refreshSkillTreeUnlocks() },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                item(key = "rpg_quests_and_campaigns") {
                    RpgQuestsAndCampaignsSection(
                        quests = state.rpgQuests,
                        campaigns = state.rpgCampaigns,
                        onCompleteQuest = { viewModel.completeRpgQuest(it) },
                        onReplaceQuest = { viewModel.replaceRpgQuest(it) },
                        onToggleCampaign = { viewModel.toggleBossCampaign(it) },
                        onAdvanceCampaign = { viewModel.advanceBossCampaignMilestone(it) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NextRankRewardBanner(
    rankState: AscensionEngine.CharacterRankState,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle,
    onPreviewNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val next = rankState.nextRank
    AscensionSurfaceCard(
        modifier = modifier.testTag("character_next_milestone_card"),
        elevated = true,
        accentColor = colors.spartanGold
    ) {
        if (next != null) {
            val nextVisual = CharacterEvolutionAssetManifest.specForRankIndex(next.index, appearanceStyle)
            val nextRankName = AscensionEngine.rankDisplayName(next.index, appearanceStyle)
            val nextRankTitle = AscensionEngine.rankDisplayTitle(next.index, appearanceStyle)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CharacterRankEmblem(
                        rankIndex = next.index,
                        accentColor = colors.systemBlue,
                        goldColor = colors.spartanGold,
                        size = 48.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "NEXT ASCENSION • LVL ${next.level} ${nextRankName.uppercase()}",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold,
                            maxLines = 2,
                            modifier = Modifier.testTag("next_ascension_heading")
                        )
                        Text(
                            text = nextVisual.equipmentTierLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 2
                        )
                        Text(
                            text = next.unlockSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            maxLines = 2
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${rankState.xpNeededForNext} XP remaining · $nextRankTitle",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.systemBlue,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onPreviewNext,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("preview_next_rank_btn")
                    ) {
                        Text("Preview", color = colors.champagneGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            val apexName = AscensionEngine.rankDisplayName(rankState.currentRank.index, appearanceStyle).uppercase()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = colors.champagneGold,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "APEX RANK ACHIEVED — $apexName",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.champagneGold
                    )
                    Text(
                        text = "All 10 evolution ranks, 7 accent themes, and earned character titles unlocked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun CharacterAttributesSection(
    attributes: List<AscensionEngine.CharacterAttribute>,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "PLAYER ATTRIBUTES",
                style = AscensionTextStyles.sectionKicker,
                color = colors.champagneGold,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Derived from your actual logged sessions, nutrition, sleep, steps & budget",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }

        AscensionSurfaceCard(
            accentColor = colors.systemBlue.copy(alpha = 0.35f),
            contentPadding = PaddingValues(16.dp)
        ) {
            CharacterAttributeRadarCanvas(attributes = attributes)
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                attributes.forEach { attr ->
                    val barColor = when (attr.key) {
                        "strength" -> colors.lime
                        "nutrition" -> colors.spartanGold
                        "discipline" -> colors.emerald
                        "endurance" -> colors.systemBlue
                        "recovery" -> colors.violet
                        else -> colors.champagneGold
                    }
                    val isBaseline = attr.score == 0
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.testTag("character_attr_${attr.key}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = attr.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (isBaseline) "BASELINE (0)" else "${attr.score} / 100",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isBaseline) colors.textMuted else barColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (attr.score / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = barColor,
                            trackColor = colors.cardElevated
                        )
                        Text(
                            text = if (isBaseline) "${attr.basisSummary} · Log records to calibrate" else attr.basisSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }
                HorizontalDivider(color = colors.border)
                Text(
                    text = "Gameplay consistency metrics calculated transparently from your logged history — not clinical assessments or physical appearance predictions.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
        }
    }
}


@Composable
private fun AscensionPathRankCard(
    spec: AscensionEngine.CharacterRankSpec,
    visualSpec: com.example.ui.character.CharacterStageVisualSpec,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle,
    thresholdXp: Int,
    isReached: Boolean,
    isCurrent: Boolean,
    isPreviewed: Boolean,
    isLast: Boolean,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val context = LocalContext.current
    val stageAccent = Color(visualSpec.accentHex)
    val localizedRankName = remember(spec.index, appearanceStyle) {
        AscensionEngine.rankDisplayName(spec.index, appearanceStyle)
    }
    val localizedTitle = remember(spec.index, appearanceStyle) {
        AscensionEngine.rankDisplayTitle(spec.index, appearanceStyle)
    }
    val themeOption = remember(spec.unlockedThemeId) {
        spec.unlockedThemeId?.let { id -> BeastThemeCatalog.firstOrNull { it.id == id } }
    }
    val thumbRes = visualSpec.dedicatedDrawableRes ?: com.example.R.drawable.img_warrior_initiate_1796556954491
    val thumbRequest = remember(context, thumbRes) {
        ImageRequest.Builder(context)
            .data(thumbRes)
            .size(180, 240)
            .crossfade(false)
            .memoryCacheKey("char_path_thumb_$thumbRes")
            .build()
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rank_stage_row_${spec.index}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Vertical Progression Connector Rail
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(20.dp)
        ) {
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .size(if (isCurrent) 14.dp else 10.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isCurrent -> colors.lime
                            isReached -> stageAccent
                            else -> colors.border
                        }
                    )
                    .border(
                        width = if (isCurrent || isPreviewed) 2.dp else 0.dp,
                        color = if (isPreviewed) colors.systemBlue else colors.champagneGold,
                        shape = CircleShape
                    )
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(146.dp)
                        .background(
                            if (isReached) stageAccent.copy(alpha = 0.62f)
                            else colors.border.copy(alpha = 0.55f)
                        )
                )
            }
        }

        // Cinematic Visual Rank Milestone Card
        AscensionSurfaceCard(
            modifier = Modifier.weight(1f),
            elevated = isCurrent || isPreviewed,
            accentColor = when {
                isPreviewed -> colors.systemBlue
                isCurrent -> colors.lime
                isReached -> stageAccent.copy(alpha = 0.65f)
                else -> colors.border.copy(alpha = 0.70f)
            },
            onClick = onPreview,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Actual Character Artwork Thumbnail (3:4, asynchronously downsampled via Coil; locked remains visible!)
                Box(
                    modifier = Modifier
                        .width(78.dp)
                        .height(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF08090D))
                        .border(
                            width = if (isCurrent || isPreviewed) 1.5.dp else 1.dp,
                            color = when {
                                isPreviewed -> colors.systemBlue
                                isCurrent -> colors.lime
                                isReached -> stageAccent.copy(alpha = 0.65f)
                                else -> colors.border
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                        .testTag("rank_stage_thumb_${spec.index}")
                ) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = "Level ${spec.level} $localizedRankName character thumbnail",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        alpha = if (isReached || isPreviewed) 1f else 0.84f,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle top/bottom vignette keeping locked artwork clearly recognizable
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.65f to Color.Transparent,
                                    1.0f to Color(0xCC08090D)
                                )
                            )
                    )
                    if (!isReached) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC08090D)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked rank",
                                tint = Color(0xFFD4D8E1),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                    // Compact emblem anchored cleanly at bottom-left of thumbnail
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                    ) {
                        CharacterRankEmblem(
                            rankIndex = spec.index,
                            accentColor = if (isReached) colors.lime else colors.textMuted,
                            goldColor = if (isReached) stageAccent else Color(0xFF94A3B8),
                            size = 24.dp
                        )
                    }
                }

                // Responsive Details Column (zero badge clipping even for Level 10 Living Legacy!)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Header Row 1: Level + Status Badge (isolated so long rank names NEVER push badge offscreen)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LVL ${spec.level}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isReached) stageAccent else colors.textMuted
                            )
                            when {
                                isCurrent -> BeastBadge("CURRENT", colors.lime)
                                isReached -> BeastBadge("EARNED", stageAccent)
                                else -> BeastBadge("LOCKED", colors.textMuted)
                            }
                        }
                        Text(
                            text = "$thresholdXp XP",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isReached) colors.champagneGold else colors.textMuted,
                            modifier = Modifier.testTag("rank_stage_xp_${spec.index}")
                        )
                    }

                    // Full Rank Name wraps naturally
                    Text(
                        text = localizedRankName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        modifier = Modifier.testTag("rank_stage_name_${spec.index}")
                    )

                    // Cosmetic Rank Artwork (explicitly visual-only vs functional title/theme unlocks below)
                    Text(
                        text = "Cosmetic Artwork: ${visualSpec.equipmentTierLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.champagneGold.copy(alpha = 0.92f),
                        maxLines = 2
                    )

                    // Real Rank Rewards: Title + Theme (if applicable)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Title: $localizedTitle",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            maxLines = 2
                        )
                        if (themeOption != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(themeOption.previewAccent)
                                        .border(1.dp, themeOption.previewSecondary, CircleShape)
                                )
                                Text(
                                    text = "Theme: ${themeOption.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.systemBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Footer Action Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPreviewed) "Viewing on Stage" else "Tap to Preview →",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPreviewed) colors.systemBlue else colors.champagneGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankThresholdEditorDialog(
    initialCsv: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var csvInput by remember { mutableStateOf(initialCsv) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize 10 Rank XP Thresholds") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter 10 comma-separated XP thresholds (Initiate through Living Legacy). Must start at 0 and increase.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = csvInput,
                    onValueChange = { csvInput = it },
                    label = { Text("XP Thresholds CSV") },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = {
                    csvInput = "0,500,1500,2500,5000,10000,20000,35000,50000,100000"
                }) {
                    Text("Reset to Default Thresholds")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val sanitized = AscensionEngine.parseRankThresholds(csvInput).joinToString(",")
                onSave(sanitized)
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
