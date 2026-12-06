package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastSectionHeader
import com.example.ui.components.ShareCardExporter
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import kotlin.math.roundToInt

private data class WrappedSlide(
    val badge: String,
    val title: String,
    val heroMetric: String,
    val bullets: List<String>
)

@Composable
fun WrappedRecapScreen(
    state: BeastAppState,
    viewModel: BeastViewModel
) {
    val beast = LocalBeastColors.current
    val context = LocalContext.current
    val today = remember { DateUtils.todayIso() }
    val monthKey = remember(today) { today.take(7) }
    val yearKey = remember(today) { today.take(4) }

    var periodType by remember { mutableStateOf("MONTHLY") } // MONTHLY, YEARLY, ANNIVERSARY
    var staticMode by remember { mutableStateOf(state.settings.reducedMotion) }
    var slideIndex by remember { mutableIntStateOf(0) }

    val recap = remember(
        periodType, state.sessions, state.personalRecords, state.measurements,
        state.foodLogs, state.sleepLogs, state.stepLogs, state.waterLogs,
        state.xpTransactions, state.achievements, state.expenses, state.progressPhotos, state.goals
    ) {
        val (prefix, label) = when (periodType) {
            "YEARLY" -> yearKey to "Year $yearKey Recap"
            "ANNIVERSARY" -> "" to "Full Transformation Recap"
            else -> monthKey to "Monthly Wrapped ($monthKey)"
        }
        AscensionEngine.buildWrappedRecap(
            periodPrefix = prefix, periodLabel = label, periodType = periodType,
            sessions = state.sessions, prs = state.personalRecords, measurements = state.measurements,
            foodLogs = state.foodLogs, sleepLogs = state.sleepLogs, stepLogs = state.stepLogs,
            waterLogs = state.waterLogs, xpTransactions = state.xpTransactions,
            achievements = state.achievements, expenses = state.expenses,
            photos = state.progressPhotos, goals = state.goals
        )
    }

    val hideWeight = state.settings.privacyHideWeight
    val hideFinance = state.settings.privacyHideFinance

    val slides = remember(recap, hideWeight, hideFinance) {
        listOf(
            WrappedSlide(
                badge = "IRON & CONSISTENCY",
                title = "${recap.workoutsCompleted} Workouts Completed",
                heroMetric = "${recap.totalTrainingMinutes} min trained",
                bullets = listOf(
                    "Working sets logged: ${recap.totalWorkingSets}",
                    "Total lifted volume: ${recap.totalVolumeKg.roundToInt()} kg",
                    "Personal Records broken: ${recap.prsCount}",
                    "Biggest Win: ${recap.biggestWin}"
                )
            ),
            WrappedSlide(
                badge = "BODY & NUTRITION",
                title = if (hideWeight) "Weight Hidden (Privacy ON)" else {
                    recap.weightDeltaKg?.let { d -> "Weight Trend: ${if (d <= 0) "" else "+"}${"%.1f".format(d)} kg" }
                        ?: "Log 2+ weigh-ins for trend"
                },
                heroMetric = recap.avgProteinG?.let { "${it.roundToInt()}g avg protein" } ?: "No nutrition logs yet",
                bullets = listOf(
                    "Protein floor days met: ${recap.proteinFloorDays} / ${recap.loggedNutritionDays} logged days",
                    "Average calories: ${recap.avgCalories?.roundToInt()?.let { "$it kcal" } ?: "—"}",
                    if (hideWeight) "Waist trend hidden" else "Waist change: ${recap.waistDeltaCm?.let { "${"%.1f".format(it)} cm" } ?: "—"}",
                    "Progress photos captured: ${recap.progressPhotosCount}"
                )
            ),
            WrappedSlide(
                badge = "RECOVERY, XP & FINANCE",
                title = "+${recap.xpEarned} Beast XP Earned",
                heroMetric = "${recap.achievementsUnlocked} trophies unlocked",
                bullets = listOf(
                    "Average sleep: ${recap.avgSleepHours?.let { "${"%.1f".format(it)} hrs" } ?: "—"}",
                    "Average daily steps: ${recap.avgSteps?.toString() ?: "—"}",
                    "Average hydration: ${recap.avgWaterMl?.let { "$it ml" } ?: "—"}",
                    if (hideFinance) "Fitness spend hidden (Privacy ON)" else "Tracked personal fitness spend: ₹${recap.fitnessSpentInr.roundToInt()}"
                )
            ),
            WrappedSlide(
                badge = "NEXT MONTH PRIORITIES",
                title = "Your Focus Ahead",
                heroMetric = recap.periodLabel,
                bullets = recap.nextPriorities
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wrapped_recap_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BeastSectionHeader(
                title = "Beast Mode Wrapped",
                subtitle = "100% real logged data — zero fabricated metrics"
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("MONTHLY" to "Monthly", "YEARLY" to "Yearly", "ANNIVERSARY" to "All-Time").forEach { (key, label) ->
                    FilterChip(
                        selected = periodType == key,
                        onClick = { periodType = key; slideIndex = 0 },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (staticMode) "Accessible Static Summary View" else "Interactive Story View",
                    style = MaterialTheme.typography.labelLarge,
                    color = beast.textMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Static View", style = MaterialTheme.typography.labelSmall)
                    Switch(checked = staticMode, onCheckedChange = { staticMode = it })
                }
            }
        }

        if (!staticMode) {
            item {
                val slide = slides[slideIndex.coerceIn(0, slides.lastIndex)]
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.75f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        slides.indices.forEach { idx ->
                            LinearProgressIndicator(
                                progress = { if (idx <= slideIndex) 1f else 0f },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = beast.lime,
                                trackColor = beast.border
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (state.settings.reducedMotion) {
                        WrappedSlideContent(slide = slide, beast = beast)
                    } else {
                        AnimatedContent(targetState = slide, label = "wrapped_slide") { target ->
                            WrappedSlideContent(slide = target, beast = beast)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (slideIndex > 0) slideIndex-- },
                            enabled = slideIndex > 0
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous slide")
                        }
                        TextButton(
                            onClick = {
                                ShareCardExporter.shareCardPng(
                                    context = context,
                                    title = "${recap.periodLabel} · ${slide.badge}",
                                    headline = slide.title,
                                    lines = listOf(slide.heroMetric) + slide.bullets
                                )
                            },
                            modifier = Modifier.testTag("share_wrapped_slide")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export Card")
                        }
                        Button(
                            onClick = { if (slideIndex < slides.lastIndex) slideIndex++ },
                            enabled = slideIndex < slides.lastIndex
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next slide")
                        }
                    }
                }
            }
        } else {
            slides.forEach { slide ->
                item {
                    BeastCard {
                        WrappedSlideContent(slide = slide, beast = beast)
                    }
                }
            }
        }

        // Complete Monthly Review (+100 XP anti-duplicate)
        if (periodType == "MONTHLY") {
            item {
                BeastCard(accentBorder = beast.gold.copy(alpha = 0.65f)) {
                    Text("Complete Monthly Review (+100 XP)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Lock in your monthly review for $monthKey to claim your one-time +100 XP bonus (duplicate-safe).",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.completeMonthlyReview(monthKey) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("complete_monthly_review_button")
                    ) {
                        Text("Claim Monthly Review XP ($monthKey)")
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedSlideContent(
    slide: WrappedSlide,
    beast: com.example.ui.theme.BeastExtendedColors
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BeastBadge(slide.badge, beast.gold)
        Text(slide.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        Text(
            slide.heroMetric,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.titleMedium,
            color = beast.lime,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        slide.bullets.forEach { b ->
            Text("• $b", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
