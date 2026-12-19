package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AscensionGradients
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

// =============================================================================
// ASCENSION 3.0 — CORE DESIGN SYSTEM COMPONENTS
// Scaffolds, Headers, Buttons, Layered Surfaces, Stat Cards, XP Bars,
// Quest Cards, Character Hero, Search/Filters/Segments, Loading/Error, Sheets.
// All interactive controls enforce >= 48dp touch targets & reduced-motion rules.
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AscensionScreenScaffold(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val colors = AscensionTheme.colors
    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                    titleContentColor = colors.textPrimary
                ),
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Navigate back",
                                tint = colors.textPrimary
                            )
                        }
                    }
                },
                actions = actions
            )
        },
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AscensionTheme.spacing.maxReadableWidth)
            ) {
                content(innerPadding)
            }
        }
    }
}

@Composable
fun AscensionTopHeader(
    kicker: String,
    title: String,
    modifier: Modifier = Modifier,
    kickerColor: Color = AscensionTheme.colors.spartanGold,
    trailing: @Composable (() -> Unit)? = null
) {
    val colors = AscensionTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = kicker.uppercase(),
                style = AscensionTextStyles.sectionKicker,
                color = kickerColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(AscensionTheme.spacing.sm))
            trailing()
        }
    }
}

@Composable
fun AscensionPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    val motion = AscensionTheme.motion
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !motion.reducedMotion) 0.97f else 1f,
        animationSpec = motion.standardTween(motion.pressMs),
        label = "primary_btn_scale"
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(AscensionTheme.icons.sm))
            Spacer(Modifier.width(AscensionTheme.spacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AscensionSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    borderColor: Color = AscensionTheme.colors.borderAccent,
    contentColor: Color = AscensionTheme.colors.textPrimary
) {
    val motion = AscensionTheme.motion
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !motion.reducedMotion) 0.98f else 1f,
        animationSpec = motion.standardTween(motion.pressMs),
        label = "secondary_btn_scale"
    )
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, if (enabled) borderColor else AscensionTheme.colors.border),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(AscensionTheme.icons.sm))
            Spacer(Modifier.width(AscensionTheme.spacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AscensionTertiaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentColor: Color = AscensionTheme.colors.spartanGold
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(AscensionTheme.icons.sm))
            Spacer(Modifier.width(AscensionTheme.spacing.xxs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AscensionSurfaceCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AscensionTheme.colors
    val shape = MaterialTheme.shapes.large
    val bgColor = if (elevated) colors.cardElevated else colors.cardBg
    val borderBrush: Brush = if (accentColor != null) {
        AscensionGradients.metallicCardBorder(colors, accentColor)
    } else {
        Brush.linearGradient(listOf(colors.border, colors.border.copy(alpha = 0.75f)))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(shape)
                        .clickable(role = Role.Button, onClick = onClick)
                } else Modifier
            )
            .border(BorderStroke(1.dp, borderBrush), shape),
        shape = shape,
        color = bgColor,
        contentColor = colors.textPrimary,
        tonalElevation = if (elevated) AscensionTheme.elevation.raised else AscensionTheme.elevation.surface
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun AscensionStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accentColor: Color = AscensionTheme.colors.spartanGold,
    onClick: (() -> Unit)? = null
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "$label: $value${subtitle?.let { ", $it" } ?: ""}"
        },
        accentColor = accentColor.copy(alpha = 0.35f),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = AscensionTextStyles.sectionKicker,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(AscensionTheme.icons.sm)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = AscensionTextStyles.monoMetricLarge,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AscensionXpProgressBar(
    currentXp: Int,
    nextThresholdXp: Int?,
    progressFraction: Float,
    currentRankName: String,
    nextRankName: String?,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = motion.xpTween(),
        label = "ascension_xp_progress"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = if (nextRankName != null && nextThresholdXp != null) {
                    "Rank $currentRankName, $currentXp of $nextThresholdXp XP toward $nextRankName"
                } else {
                    "Max rank $currentRankName, $currentXp lifetime XP"
                }
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = nextRankName?.let { "NEXT: ${it.uppercase()}" } ?: "MAX RANK ACHIEVED",
                style = AscensionTextStyles.sectionKicker,
                color = colors.champagneGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (nextThresholdXp != null) "$currentXp / $nextThresholdXp XP" else "$currentXp XP",
                style = AscensionTextStyles.monoTag,
                color = colors.textPrimary
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(colors.cardElevated)
                .border(0.5.dp, colors.border, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress.coerceAtLeast(if (currentXp > 0) 0.03f else 0f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(AscensionGradients.xpBarFill(colors))
            )
        }
    }
}

@Composable
fun AscensionQuestCard(
    title: String,
    categoryLabel: String,
    xpReward: Int,
    isCompleted: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    progressText: String? = null,
    accentColor: Color = AscensionTheme.colors.spartanGold,
    onClick: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null,
    onTomorrow: (() -> Unit)? = null
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val statusTint by animateColorAsState(
        targetValue = if (isCompleted) colors.emerald else accentColor,
        animationSpec = motion.standardTween(motion.selectionMs),
        label = "quest_status_tint"
    )
    AscensionSurfaceCard(
        modifier = modifier,
        accentColor = if (isCompleted) colors.emerald.copy(alpha = 0.5f) else accentColor.copy(alpha = 0.35f),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (isCompleted) "Completed quest" else "Active quest",
                tint = statusTint,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BeastBadge(categoryLabel.uppercase(), accentColor)
                    if (xpReward > 0) {
                        BeastBadge("+$xpReward XP", if (isCompleted) colors.emerald else colors.champagneGold)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!progressText.isNullOrBlank()) {
                Text(
                    text = progressText,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusTint
                )
            }
        }
        if (!isCompleted && (onSkip != null || onTomorrow != null)) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onTomorrow != null) {
                    AscensionTertiaryButton(
                        text = "Tomorrow",
                        onClick = onTomorrow,
                        contentColor = colors.systemBlue
                    )
                }
                if (onSkip != null) {
                    AscensionTertiaryButton(
                        text = "Skip",
                        onClick = onSkip,
                        contentColor = colors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
fun AscensionCharacterHeroCard(
    rankIndex: Int,
    rankLevel: Int,
    rankName: String,
    characterTitle: String,
    transformationDayLabel: String,
    phaseLabel: String,
    currentXp: Int,
    nextThresholdXp: Int?,
    progressFraction: Float,
    nextRankName: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailingActions: @Composable RowScope.() -> Unit = {}
) {
    val colors = AscensionTheme.colors
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AscensionGradients.heroSurface(colors))
            .border(BorderStroke(1.dp, AscensionGradients.metallicCardBorder(colors, colors.spartanGold)), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CharacterRankEmblem(
                        rankIndex = rankIndex,
                        accentColor = colors.lime,
                        goldColor = colors.spartanGold,
                        size = 56.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LVL $rankLevel • ${rankName.uppercase()}",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold
                        )
                        Text(
                            text = characterTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BeastBadge(transformationDayLabel, colors.lime)
                            BeastBadge(phaseLabel, colors.spartanGold)
                        }
                    }
                }
                Row(content = trailingActions)
            }
            AscensionXpProgressBar(
                currentXp = currentXp,
                nextThresholdXp = nextThresholdXp,
                progressFraction = progressFraction,
                currentRankName = rankName,
                nextRankName = nextRankName
            )
        }
    }
}

@Composable
fun AscensionSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardBg)
            .border(1.dp, colors.border, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) colors.cardElevated else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) colors.borderAccent else Color.Transparent,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable(role = Role.Tab) { onSelect(idx) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) colors.champagneGold else colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AscensionSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = colors.textMuted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.textMuted) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = colors.textMuted)
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun AscensionFilterChipRow(
    items: List<String>,
    selectedItem: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = { it }) { item ->
            FilterChip(
                selected = item == selectedItem,
                onClick = { onSelect(item) },
                label = { Text(item, maxLines = 1) },
                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
            )
        }
    }
}

@Composable
fun AscensionLoadingState(
    message: String = "Loading...",
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(color = colors.spartanGold, strokeWidth = 3.dp)
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
    }
}

@Composable
fun AscensionErrorState(
    title: String,
    message: String,
    actionLabel: String? = "Retry",
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        modifier = modifier,
        accentColor = colors.crimson.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = title,
                tint = colors.crimson,
                modifier = Modifier.size(32.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            if (actionLabel != null && onRetry != null) {
                Spacer(Modifier.height(4.dp))
                AscensionSecondaryButton(text = actionLabel, onClick = onRetry, borderColor = colors.crimson)
            }
        }
    }
}

@Composable
fun AscensionDialogContainer(
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AscensionTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AscensionBottomSheetContainer(
    title: String,
    kicker: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AscensionTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardBg,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!kicker.isNullOrBlank()) {
                Text(kicker.uppercase(), style = AscensionTextStyles.sectionKicker, color = colors.spartanGold)
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            content()
        }
    }
}

data class AscensionNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon
)

@Composable
fun AscensionBottomNavBar(
    items: List<AscensionNavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    NavigationBar(
        modifier = modifier,
        containerColor = colors.cardBg,
        tonalElevation = AscensionTheme.elevation.raised,
        windowInsets = WindowInsets.navigationBars
    ) {
        items.forEach { item ->
            val selected = item.id == selectedId
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(item.id) },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.icon,
                        contentDescription = item.label
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.champagneGold,
                    selectedTextColor = colors.champagneGold,
                    indicatorColor = colors.spartanGold.copy(alpha = 0.16f),
                    unselectedIconColor = colors.textMuted,
                    unselectedTextColor = colors.textMuted
                )
            )
        }
    }
}
