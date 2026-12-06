package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.core.FitnessCalculators
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.AchievementMedallionCanvas
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastSectionHeader
import com.example.ui.components.ShareCardExporter
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors

@Composable
fun TrophyRoomScreen(
    state: BeastAppState,
    viewModel: BeastViewModel
) {
    val beast = LocalBeastColors.current
    val context = LocalContext.current
    val today = remember { DateUtils.todayIso() }
    val dayNum = remember(state.profile.transformationStartDate) {
        DateUtils.transformationDayNumber(state.profile.transformationStartDate)
    }
    val streak = remember(state.sessions, state.foodLogs, state.waterLogs, state.habitLogs, state.recoveryLogs) {
        val active = (
            state.sessions.filter { it.isCompleted }.map { it.localDate } +
                state.foodLogs.map { it.localDate } +
                state.waterLogs.map { it.localDate } +
                state.habitLogs.filter { it.isCompleted }.map { it.localDate }
            ).toSet()
        val rest = state.recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()
        FitnessCalculators.computeConsistencyStreak(active, rest, today)
    }

    val evaluated = remember(
        state.achievements, state.sessions, state.personalRecords, state.foodLogs,
        state.sleepLogs, state.weeklyReviews, state.expenses, state.comebackEvents,
        state.goals, state.profile, streak, dayNum
    ) {
        AscensionEngine.evaluateAchievements(
            catalog = state.achievements, sessions = state.sessions, prs = state.personalRecords,
            foodLogs = state.foodLogs, sleepLogs = state.sleepLogs, weeklyReviews = state.weeklyReviews,
            expenses = state.expenses, comebackEvents = state.comebackEvents,
            goals = state.goals, profile = state.profile,
            streakDays = streak, transformationDay = dayNum, todayIso = today
        )
    }

    val categories = listOf("All", "Unlocked", "Training", "Nutrition", "Consistency", "Recovery", "Finance", "Milestone")
    var selectedFilter by remember { mutableStateOf("All") }

    val filtered = remember(evaluated, selectedFilter) {
        when (selectedFilter) {
            "All" -> evaluated
            "Unlocked" -> evaluated.filter { it.entity.isUnlocked }
            else -> evaluated.filter { it.entity.category.equals(selectedFilter, ignoreCase = true) }
        }
    }

    val unlockedCount = evaluated.count { it.entity.isUnlocked }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("trophy_room_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BeastCard(accentBorder = beast.gold.copy(alpha = 0.65f)) {
                BeastSectionHeader(
                    title = "Trophy Room",
                    subtitle = "$unlockedCount / ${evaluated.size} achievements unlocked"
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { if (evaluated.isEmpty()) 0f else unlockedCount.toFloat() / evaluated.size },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = beast.gold,
                    trackColor = beast.border
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Difficulty tiers (Common → Legendary) reflect predefined milestone effort — never fabricated global player percentages. Sharing is strictly opt-in and never includes private body or financial data.",
                    style = MaterialTheme.typography.labelSmall,
                    color = beast.textMuted
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedFilter == cat,
                        onClick = { selectedFilter = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        items(filtered, key = { it.entity.key }) { item ->
            val ach = item.entity
            val rarityColor = when (ach.rarity) {
                "Legendary" -> beast.gold
                "Epic" -> Color(0xFFA78BFA)
                "Rare" -> beast.hydration
                "Uncommon" -> beast.lime
                else -> beast.textMuted
            }
            BeastCard(
                accentBorder = if (ach.isUnlocked) rarityColor.copy(alpha = 0.7f) else null,
                modifier = Modifier.alpha(if (ach.isUnlocked) 1f else 0.78f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AchievementMedallionCanvas(
                        rarity = ach.rarity,
                        isUnlocked = ach.isUnlocked,
                        accentColor = beast.lime,
                        goldColor = beast.gold,
                        size = 58.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ach.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            BeastBadge(ach.rarity.uppercase(), rarityColor)
                        }
                        Text(ach.description, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        LinearProgressIndicator(
                            progress = { item.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (ach.isUnlocked) rarityColor else beast.textMuted,
                            trackColor = beast.border
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (ach.isUnlocked) "Unlocked ${ach.unlockedDate.ifBlank { "✓" }}" else item.progressLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ach.isUnlocked) rarityColor else beast.textMuted
                            )
                            Text(
                                "+${ach.xpReward} XP",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.gold
                            )
                        }
                    }
                    if (ach.isUnlocked) {
                        IconButton(
                            onClick = {
                                val ok = ShareCardExporter.shareCardPng(
                                    context = context,
                                    title = "Trophy Unlocked · ${ach.rarity}",
                                    headline = ach.title,
                                    lines = listOf(
                                        ach.description,
                                        "Earned on: ${ach.unlockedDate.ifBlank { today }}",
                                        "XP Reward: +${ach.xpReward} XP",
                                        "Category: ${ach.category}"
                                    )
                                )
                                if (!ok) viewModel.notify("Could not prepare share card.")
                            },
                            modifier = Modifier.testTag("share_trophy_${ach.key}")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share ${ach.title} card", tint = beast.lime)
                        }
                    }
                }
            }
        }
    }
}
