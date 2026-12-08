package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.core.FitnessCalculators
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.character.AchievementUnlockCoordinator
import com.example.ui.character.HallOfLegendsItem
import com.example.ui.character.TrophyHallCatalog
import com.example.ui.character.TrophyHallSortOption
import com.example.ui.components.AscensionPrimaryButton
import com.example.ui.components.AscensionSecondaryButton
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.components.BeastBadge
import com.example.ui.components.ShareCardExporter
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

/**
 * Phase 5 Stage C — Hall of Legends (Redesigned Trophy Room).
 *
 * Preserves 100% of the 33 seeded Room achievements, existing unlock criteria, XP rewards,
 * and opt-in Share Card workflow while elevating presentation to a museum-grade obsidian
 * and forged-metal Greek RPG achievement hall.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrophyRoomScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit = {}
) {
    val colors = AscensionTheme.colors
    val context = LocalContext.current
    val today = remember { DateUtils.todayIso() }
    val streak = remember(state.sessions, state.foodLogs, state.waterLogs, state.habitLogs, state.recoveryLogs, today) {
        val activeDates = (
            state.sessions.filter { it.isCompleted }.map { it.localDate } +
                state.foodLogs.map { it.localDate } +
                state.waterLogs.map { it.localDate } +
                state.habitLogs.filter { it.isCompleted }.map { it.localDate }
            ).toSet()
        val plannedRestDates = state.recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()
        FitnessCalculators.computeConsistencyStreak(activeDates, plannedRestDates, today)
    }
    val transformationDay = remember(state.profile.transformationStartDate) {
        if (state.profile.transformationStartDate.isBlank()) 1
        else DateUtils.transformationDayNumber(state.profile.transformationStartDate)
    }

    val hallItems = remember(
        state.achievements,
        state.sessions,
        state.personalRecords,
        state.foodLogs,
        state.sleepLogs,
        state.weeklyReviews,
        state.expenses,
        state.comebackEvents,
        state.goals,
        state.profile,
        streak,
        transformationDay,
        state.gymAttendance,
        state.gymEquipmentProfiles,
        state.allSets
    ) {
        val baseEvaluated = AscensionEngine.evaluateAchievements(
            catalog = state.achievements,
            sessions = state.sessions,
            prs = state.personalRecords,
            foodLogs = state.foodLogs,
            sleepLogs = state.sleepLogs,
            weeklyReviews = state.weeklyReviews,
            expenses = state.expenses,
            comebackEvents = state.comebackEvents,
            goals = state.goals,
            profile = state.profile,
            streakDays = streak,
            transformationDay = transformationDay,
            todayIso = today
        )
        TrophyHallCatalog.buildHallItems(
            baseEvaluated = baseEvaluated,
            gymAttendance = state.gymAttendance,
            equipmentProfiles = state.gymEquipmentProfiles,
            workoutSets = state.allSets,
            prs = state.personalRecords
        )
    }

    var selectedStatus by remember { mutableStateOf("All") } // All, Earned, Locked
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedSort by remember { mutableStateOf(TrophyHallSortOption.EARNED_FIRST) }
    var inspectedItem by remember { mutableStateOf<HallOfLegendsItem?>(null) }

    val statusFilters = remember { listOf("All", "Earned", "Locked") }
    val categories = TrophyHallCatalog.allCategories

    val unlockedItems = remember(hallItems) { hallItems.filter { it.progress.entity.isUnlocked } }
    val unlockedCount = unlockedItems.size
    val totalCount = hallItems.size
    val completionPct = if (totalCount == 0) 0 else ((unlockedCount * 100f) / totalCount).roundToInt()
    val earnedXp = remember(unlockedItems) { unlockedItems.sumOf { it.progress.entity.xpReward } }
    val totalAvailableXp = remember(hallItems) { hallItems.sumOf { it.progress.entity.xpReward } }
    val mostRecentUnlocked = remember(unlockedItems) {
        unlockedItems.maxByOrNull { it.progress.entity.unlockedDate }
    }

    val filtered = remember(hallItems, selectedStatus, selectedCategory, selectedSort) {
        val base = hallItems.filter { item ->
            val matchesStatus = when (selectedStatus) {
                "Earned" -> item.progress.entity.isUnlocked
                "Locked" -> !item.progress.entity.isUnlocked
                else -> true
            }
            val matchesCat = selectedCategory == "All" ||
                item.progress.entity.category.equals(selectedCategory, ignoreCase = true)
            matchesStatus && matchesCat
        }
        TrophyHallCatalog.sortItems(base, selectedSort)
    }

    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("trophy_room_screen")
    ) {
        val columnCount = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            fontScale >= 1.3f -> 1
            else -> 2
        }
        val rows = remember(filtered, columnCount) { filtered.chunked(columnCount) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Obsidian & Metallic Gold Hall of Legends Overview Banner
            item(key = "hall_summary_header") {
                HallOfLegendsSummaryBanner(
                    unlockedCount = unlockedCount,
                    totalCount = totalCount,
                    completionPct = completionPct,
                    earnedXp = earnedXp,
                    totalAvailableXp = totalAvailableXp,
                    mostRecentUnlocked = mostRecentUnlocked,
                    onPreviewReveal = {
                        val sample = mostRecentUnlocked?.progress?.entity
                            ?: hallItems.firstOrNull { it.progress.entity.rarity.equals("Legendary", ignoreCase = true) }?.progress?.entity
                            ?: hallItems.firstOrNull()?.progress?.entity
                        if (sample != null) {
                            viewModel.previewAchievementUnlock(sample)
                        }
                    }
                )
            }

            // 2. Status Filter Segmented Bar (All / Earned / Locked)
            item(key = "hall_status_filter") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardBg)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                        .testTag("hall_status_filter_row"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    statusFilters.forEach { status ->
                        val active = selectedStatus == status
                        val countForTab = when (status) {
                            "Earned" -> unlockedCount
                            "Locked" -> (totalCount - unlockedCount).coerceAtLeast(0)
                            else -> totalCount
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) colors.spartanGold.copy(alpha = 0.20f) else Color.Transparent)
                                .border(
                                    width = if (active) 1.dp else 0.dp,
                                    color = if (active) colors.spartanGold.copy(alpha = 0.70f) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable(role = Role.Tab) { selectedStatus = status }
                                .testTag("hall_status_${status.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$status ($countForTab)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) colors.champagneGold else colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3. Compact Category Filter Chips (All + Training, Gym, Nutrition, Consistency, Recovery, Finance, Milestone)
            item(key = "hall_category_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("hall_category_filter_row")
                ) {
                    items(categories, key = { it }) { category ->
                        val active = selectedCategory == category
                        FilterChip(
                            selected = active,
                            onClick = { selectedCategory = category },
                            label = {
                                Text(
                                    text = category,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.spartanGold.copy(alpha = 0.22f),
                                selectedLabelColor = colors.champagneGold
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = colors.border,
                                selectedBorderColor = colors.spartanGold.copy(alpha = 0.72f)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("hall_category_${category.lowercase()}")
                        )
                    }
                }
            }

            // 3B. Presentation-only Sort Chips (Catalog / Earned First / Closest / Rarity)
            item(key = "hall_sort_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("hall_sort_row")
                ) {
                    items(TrophyHallSortOption.entries, key = { it.name }) { option ->
                        val active = selectedSort == option
                        FilterChip(
                            selected = active,
                            onClick = { selectedSort = option },
                            label = {
                                Text(
                                    text = "Sort: ${option.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.systemBlue.copy(alpha = 0.22f),
                                selectedLabelColor = colors.systemBlue
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("hall_sort_${option.name.lowercase()}")
                        )
                    }
                }
            }

            // 4. Empty state when filter yields no matches
            if (rows.isEmpty()) {
                item(key = "hall_empty_filter") {
                    AscensionSurfaceCard(
                        accentColor = colors.border,
                        modifier = Modifier.testTag("hall_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No achievements match this filter",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Switch status or category to inspect all $totalCount real transformation trophies.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // 5. Adaptive Responsive Trophy Grid
            items(rows.size, key = { idx -> "trophy_row_$idx" }) { rowIdx ->
                val rowItems = rows[rowIdx]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        HallOfLegendsTrophyCard(
                            item = item,
                            onClick = { inspectedItem = item },
                            onShare = {
                                val ach = item.progress.entity
                                val ok = ShareCardExporter.shareCardPng(
                                    context = context,
                                    title = "${ach.rarity.uppercase()} ACHIEVEMENT",
                                    headline = ach.title,
                                    lines = listOf(
                                        ach.description,
                                        "+${ach.xpReward} XP EARNED",
                                        "Unlocked ${ach.unlockedDate.ifBlank { today }}"
                                    )
                                )
                                if (!ok) viewModel.notify("Unable to export share card on this device.")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    repeat(columnCount - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    // Achievement Detail Modal Bottom Sheet
    inspectedItem?.let { item ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectedItem = null },
            sheetState = sheetState,
            containerColor = Color(0xFF0E1118),
            contentColor = colors.textPrimary,
            modifier = Modifier.testTag("achievement_detail_sheet")
        ) {
            AchievementDetailSheetContent(
                item = item,
                todayIso = today,
                onShare = {
                    val ach = item.progress.entity
                    inspectedItem = null
                    val ok = ShareCardExporter.shareCardPng(
                        context = context,
                        title = "${ach.rarity.uppercase()} ACHIEVEMENT",
                        headline = ach.title,
                        lines = listOf(
                            ach.description,
                            "+${ach.xpReward} XP EARNED",
                            "Unlocked ${ach.unlockedDate.ifBlank { today }}"
                        )
                    )
                    if (!ok) viewModel.notify("Unable to export share card on this device.")
                },
                onNavigateAction = {
                    val target = item.actionRoute
                    inspectedItem = null
                    onNavigate(target)
                },
                onPreviewReveal = {
                    viewModel.previewAchievementUnlock(item.progress.entity)
                    inspectedItem = null
                }
            )
        }
    }
}

@Composable
private fun HallOfLegendsSummaryBanner(
    unlockedCount: Int,
    totalCount: Int,
    completionPct: Int,
    earnedXp: Int,
    totalAvailableXp: Int,
    mostRecentUnlocked: HallOfLegendsItem?,
    onPreviewReveal: () -> Unit
) {
    val colors = AscensionTheme.colors
    val progress = if (totalCount == 0) 0f else (unlockedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

    AscensionSurfaceCard(
        elevated = true,
        accentColor = colors.spartanGold.copy(alpha = 0.72f),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("hall_summary_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "HALL OF LEGENDS",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.champagneGold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$unlockedCount / $totalCount",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            modifier = Modifier.testTag("hall_unlocked_count")
                        )
                        Text(
                            text = "$completionPct% COMPLETE",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.lime,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "+$earnedXp XP",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.champagneGold
                    )
                    Text(
                        text = "of $totalAvailableXp XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = colors.spartanGold,
                trackColor = colors.background
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (mostRecentUnlocked != null) {
                        Text(
                            text = "Latest Earned: ${mostRecentUnlocked.progress.entity.title}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "Every trophy unlocks exclusively through verified logged effort.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            maxLines = 2
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onPreviewReveal,
                    shape = RoundedCornerShape(10.dp),
                    color = colors.spartanGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, colors.spartanGold.copy(alpha = 0.48f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("preview_achievement_reveal_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.champagneGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.champagneGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HallOfLegendsTrophyCard(
    item: HallOfLegendsItem,
    onClick: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val ach = item.progress.entity
    val rarityAccent = Color(item.raritySpec.accentHex)
    val rarityBorder = Color(item.raritySpec.borderHex)
    val unlocked = ach.isUnlocked

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (unlocked) Color(0xFF141822) else colors.cardBg,
        border = BorderStroke(
            width = if (unlocked) 1.25.dp else 1.dp,
            color = if (unlocked) rarityBorder.copy(alpha = 0.78f) else colors.border.copy(alpha = 0.75f)
        ),
        modifier = modifier.testTag("trophy_card_${ach.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            rarityBorder.copy(alpha = if (unlocked) 0.16f else 0.05f),
                            Color.Transparent
                        )
                    )
                )
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Top Row: Rarity + Earned/Locked state
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BeastBadge(
                        text = ach.rarity.uppercase(),
                        color = if (unlocked) rarityAccent else rarityAccent.copy(alpha = 0.75f)
                    )
                    if (unlocked) {
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("share_trophy_${ach.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share ${ach.title} achievement",
                                tint = colors.champagneGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked",
                            tint = colors.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Studio Metallic Medallion + Achievement Emblem + Milestone Sigil
                TrophyMedallionArtwork(
                    drawableRes = item.raritySpec.drawableRes,
                    icon = item.icon,
                    sigil = item.milestoneSigil,
                    accentColor = rarityAccent,
                    unlocked = unlocked,
                    size = 86.dp
                )

                // Title (full wrapping, never clipped awkwardly)
                Text(
                    text = ach.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (unlocked) colors.textPrimary else colors.textPrimary.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = ach.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(8.dp))

            // Footer: Real Progress Bar + Progress Label + XP Reward
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                LinearProgressIndicator(
                    progress = { item.progress.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = if (unlocked) colors.emerald else rarityAccent,
                    trackColor = colors.background
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (unlocked) "Earned" else item.progress.progressLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unlocked) colors.emerald else colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "+${ach.xpReward} XP",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (unlocked) colors.lime else colors.champagneGold.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrophyMedallionArtwork(
    drawableRes: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    sigil: String,
    accentColor: Color,
    unlocked: Boolean,
    size: Dp
) {
    val context = LocalContext.current
    val decodePx = if (size >= 110.dp) 384 else 256
    val request = remember(context, drawableRes, decodePx) {
        ImageRequest.Builder(context)
            .data(drawableRes)
            .size(decodePx, decodePx)
            .crossfade(false)
            .memoryCacheKey("trophy_med_${drawableRes}_$decodePx")
            .build()
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF08090D)),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = if (unlocked) 1f else 0.78f,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (unlocked) accentColor else Color(0xFFA1A1AA),
                modifier = Modifier.size(size * 0.30f)
            )
            if (sigil.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC08090D))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = sigil,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (unlocked) accentColor else Color(0xFFD4D8E1)
                    )
                }
            }
        }
        if (unlocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(size * 0.06f)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF08090D)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Earned",
                    tint = AscensionTheme.colors.emerald,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun AchievementDetailSheetContent(
    item: HallOfLegendsItem,
    todayIso: String,
    onShare: () -> Unit,
    onNavigateAction: () -> Unit,
    onPreviewReveal: () -> Unit
) {
    val colors = AscensionTheme.colors
    val ach = item.progress.entity
    val rarityAccent = Color(item.raritySpec.accentHex)
    val rarityBorder = Color(item.raritySpec.borderHex)
    val unlocked = ach.isUnlocked

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TrophyMedallionArtwork(
            drawableRes = item.raritySpec.drawableRes,
            icon = item.icon,
            sigil = item.milestoneSigil,
            accentColor = rarityAccent,
            unlocked = unlocked,
            size = 132.dp
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BeastBadge("${ach.rarity.uppercase()} · ${item.raritySpec.materialLabel.uppercase()}", rarityAccent)
            BeastBadge(ach.category.uppercase(), colors.systemBlue)
            BeastBadge("+${ach.xpReward} XP", if (unlocked) colors.lime else colors.champagneGold)
        }

        Text(
            text = ach.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("achievement_detail_title")
        )

        Text(
            text = ach.description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary.copy(alpha = 0.86f),
            textAlign = TextAlign.Center
        )

        // Real Progress & Unlock Status Card
        AscensionSurfaceCard(
            accentColor = if (unlocked) colors.emerald.copy(alpha = 0.6f) else rarityBorder.copy(alpha = 0.55f),
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (unlocked) "UNLOCKED" else "PROGRESS TOWARD UNLOCK",
                    style = AscensionTextStyles.sectionKicker,
                    color = if (unlocked) colors.emerald else rarityAccent
                )
                Text(
                    text = if (unlocked) {
                        ach.unlockedDate.ifBlank { todayIso }
                    } else {
                        "${(item.progress.progressFraction * 100f).roundToInt()}%"
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (unlocked) colors.emerald else colors.champagneGold
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { item.progress.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = if (unlocked) colors.emerald else rarityAccent,
                trackColor = colors.background
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.progress.progressLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                modifier = Modifier.testTag("achievement_detail_progress")
            )
        }

        // Primary & Secondary Actions
        AscensionPrimaryButton(
            text = item.actionLabel,
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            onClick = onNavigateAction,
            containerColor = colors.spartanGold,
            contentColor = Color(0xFF08090D),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("achievement_detail_navigate_btn")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (unlocked) {
                AscensionSecondaryButton(
                    text = "Share Card",
                    icon = Icons.Default.Share,
                    onClick = onShare,
                    borderColor = colors.champagneGold.copy(alpha = 0.6f),
                    contentColor = colors.champagneGold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("achievement_detail_share_btn")
                )
            }
            AscensionSecondaryButton(
                text = "Preview Reveal",
                icon = Icons.Default.AutoAwesome,
                onClick = onPreviewReveal,
                borderColor = colors.systemBlue.copy(alpha = 0.5f),
                contentColor = colors.systemBlue,
                modifier = Modifier
                    .weight(1f)
                    .testTag("achievement_detail_preview_btn")
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}
