package com.example.ui.character

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.components.BeastBadge
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

// =============================================================================
// PHASE 5 STAGE C — RPG SYSTEM NOTIFICATION & ACHIEVEMENT UNLOCK REVEAL
// =============================================================================

enum class AscensionNotificationTone {
    SYSTEM_BLUE,
    SPARTAN_GOLD,
    BEAST_LIME,
    EMERALD,
    CRIMSON
}

/**
 * Classifies existing app notification messages into semantic Ascension RPG tones without
 * altering any caller strings or ViewModel contracts.
 */
fun classifyAscensionNotificationTone(message: String): AscensionNotificationTone {
    val lower = message.lowercase()
    return when {
        lower.contains("error") || lower.contains("failed") || lower.contains("invalid") ||
            lower.contains("locked") || lower.contains("warning") || lower.contains("removed") ||
            lower.contains("deleted") -> AscensionNotificationTone.CRIMSON
        lower.contains("rank") || lower.contains("achievement") || lower.contains("trophy") ||
            lower.contains("title") || lower.contains("theme") || lower.contains("milestone") -> AscensionNotificationTone.SPARTAN_GOLD
        lower.contains("pr") || lower.contains("workout") || lower.contains("xp") ||
            lower.contains("set ") || lower.contains("session") -> AscensionNotificationTone.BEAST_LIME
        lower.contains("saved") || lower.contains("logged") || lower.contains("completed") ||
            lower.contains("done") || lower.contains("restored") || lower.contains("sleep") ||
            lower.contains("water") || lower.contains("synced") -> AscensionNotificationTone.EMERALD
        else -> AscensionNotificationTone.SYSTEM_BLUE
    }
}

/**
 * Cohesive obsidian & metallic RPG system notification replacing plain Material Snackbars.
 * Non-blocking, accessible, supports optional action labels, and respects Reduced Motion.
 */
@Composable
fun AscensionSystemNotification(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val message = snackbarData.visuals.message
    val tone = remember(message) { classifyAscensionNotificationTone(message) }
    val accent: Color
    val icon: ImageVector
    val kicker: String
    when (tone) {
        AscensionNotificationTone.SPARTAN_GOLD -> {
            accent = colors.spartanGold
            icon = Icons.Default.EmojiEvents
            kicker = "ASCENSION SYSTEM"
        }
        AscensionNotificationTone.BEAST_LIME -> {
            accent = colors.lime
            icon = Icons.Default.FitnessCenter
            kicker = "TRAINING TELEMETRY"
        }
        AscensionNotificationTone.EMERALD -> {
            accent = colors.emerald
            icon = Icons.Default.CheckCircle
            kicker = "LOG CONFIRMED"
        }
        AscensionNotificationTone.CRIMSON -> {
            accent = colors.crimson
            icon = Icons.Default.WarningAmber
            kicker = "SYSTEM NOTICE"
        }
        AscensionNotificationTone.SYSTEM_BLUE -> {
            accent = colors.systemBlue
            icon = Icons.Default.Info
            kicker = "SYSTEM BRIEFING"
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xF511141C),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.62f)),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("ascension_system_notification")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = kicker,
                    style = AscensionTextStyles.sectionKicker,
                    color = accent
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFF4F4F5),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val actionLabel = snackbarData.visuals.actionLabel
            if (!actionLabel.isNullOrBlank()) {
                TextButton(
                    onClick = { snackbarData.performAction() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = actionLabel,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                IconButton(
                    onClick = { snackbarData.dismiss() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ascension_notification_dismiss_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss notification",
                        tint = Color(0xFFA1A1AA),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Non-blocking, top-anchored Achievement Unlock Feedback banner.
 *
 * Design guarantees:
 * - Positioned safely at the top below status bar insets — never obscures bottom navigation,
 *   active workout set inputs, or numeric keyboards.
 * - Immediately dismissible (48dp close touch target) or tappable to inspect Hall of Legends.
 * - Auto-dismisses cleanly after 4.2s (or 3.2s in Reduced Motion / Performance Mode) so it
 *   feels rewarding without nagging.
 * - Strictly read-only: displays existing `event.xpReward` badge without awarding XP.
 */
@Composable
fun AscensionAchievementReveal(
    event: AchievementUnlockEvent?,
    onInspectHall: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val graphics = AscensionTheme.graphics
    val context = LocalContext.current

    val simplified = motion.reducedMotion || graphics.quality == AscensionGraphicsQuality.PERFORMANCE

    LaunchedEffect(event?.eventId) {
        if (event != null) {
            delay(if (simplified) 3200L else 4200L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = event != null,
        enter = if (simplified) {
            fadeIn(motion.standardTween(160))
        } else {
            fadeIn(motion.standardTween(260)) + slideInVertically(motion.standardTween(280)) { -it / 2 }
        },
        exit = if (simplified) {
            fadeOut(motion.standardTween(140))
        } else {
            fadeOut(motion.standardTween(220)) + slideOutVertically(motion.standardTween(220)) { -it / 2 }
        },
        modifier = modifier
    ) {
        event?.let { unlock ->
            val raritySpec = remember(unlock.rarity) { TrophyHallCatalog.raritySpec(unlock.rarity) }
            val rarityAccent = Color(raritySpec.accentHex)
            val rarityBorder = Color(raritySpec.borderHex)
            val achIcon = remember(unlock.achievementKey, unlock.category) {
                TrophyHallCatalog.iconForAchievement(unlock.achievementKey, unlock.category)
            }
            val medallionRequest = remember(context, raritySpec.drawableRes) {
                ImageRequest.Builder(context)
                    .data(raritySpec.drawableRes)
                    .size(160, 160)
                    .crossfade(false)
                    .memoryCacheKey("trophy_reveal_${raritySpec.drawableRes}")
                    .build()
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFA0C0E14),
                border = BorderStroke(
                    width = if (unlock.isHighPrestige) 1.5.dp else 1.dp,
                    color = rarityBorder.copy(alpha = if (unlock.isHighPrestige) 0.90f else 0.65f)
                ),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clickable(role = Role.Button) { onInspectHall() }
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "Achievement unlocked: ${unlock.title}, ${unlock.rarity}, plus ${unlock.xpReward} XP"
                    }
                    .testTag("ascension_achievement_reveal_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    rarityBorder.copy(alpha = if (unlock.isHighPrestige) 0.24f else 0.14f),
                                    Color(0xFF0C0E14)
                                )
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Metallic Medallion + Specific Achievement Emblem
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF08090D)),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = medallionRequest,
                            contentDescription = "${unlock.rarity} achievement medallion",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Icon(
                            imageVector = achIcon,
                            contentDescription = null,
                            tint = rarityAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (unlock.isHighPrestige && !simplified) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = rarityAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = if (unlock.isPreview) {
                                    "ACHIEVEMENT REVEAL PREVIEW"
                                } else {
                                    "ACHIEVEMENT UNLOCKED"
                                },
                                style = AscensionTextStyles.sectionKicker,
                                color = rarityAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = unlock.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF4F4F5),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BeastBadge(unlock.rarity.uppercase(), rarityAccent)
                            Text(
                                text = if (unlock.isPreview) "+${unlock.xpReward} XP (Preview)" else "+${unlock.xpReward} XP",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.lime
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("achievement_reveal_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss achievement banner",
                            tint = Color(0xFFD4D8E1),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
