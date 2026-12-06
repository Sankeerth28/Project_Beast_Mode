package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.BeastRoute
import com.example.ui.theme.AscensionTheme

// =============================================================================
// ASCENSION 3.0 — NAVIGATION CHROME & FLOATING QUICK ADD
// Game-inspired Obsidian bottom bar with subtle metallic top accent indicator,
// NavigationRail for Expanded displays (>= 840dp), and non-obstructive Quick Add FAB.
// =============================================================================

data class AscensionPrimaryDestination(
    val route: BeastRoute,
    val label: String,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector
) {
    val testTagId: String get() = "nav_${route.name.lowercase()}"
}

object AscensionNavigationSpec {
    val primaryDestinations: List<AscensionPrimaryDestination> = listOf(
        AscensionPrimaryDestination(
            route = BeastRoute.HOME,
            label = "Home",
            unselectedIcon = Icons.Outlined.Home,
            selectedIcon = Icons.Filled.Home
        ),
        AscensionPrimaryDestination(
            route = BeastRoute.TRAIN,
            label = "Train",
            unselectedIcon = Icons.Outlined.FitnessCenter,
            selectedIcon = Icons.Filled.FitnessCenter
        ),
        AscensionPrimaryDestination(
            route = BeastRoute.NUTRITION,
            label = "Nutrition",
            unselectedIcon = Icons.Outlined.Restaurant,
            selectedIcon = Icons.Filled.Restaurant
        ),
        AscensionPrimaryDestination(
            route = BeastRoute.PROGRESS,
            label = "Progress",
            unselectedIcon = Icons.Outlined.TrendingUp,
            selectedIcon = Icons.Filled.TrendingUp
        ),
        AscensionPrimaryDestination(
            route = BeastRoute.COACH,
            label = "Coach",
            unselectedIcon = Icons.Outlined.Psychology,
            selectedIcon = Icons.Filled.Psychology
        )
    )

    fun isPrimaryRoute(route: BeastRoute): Boolean = primaryDestinations.any { it.route == route }

    /**
     * Never obstruct Coach chat input or active workout logging controls with the global FAB.
     */
    fun shouldShowQuickAddFab(route: BeastRoute): Boolean =
        isPrimaryRoute(route) && route != BeastRoute.COACH
}

@Composable
fun AscensionPrimaryBottomBar(
    currentRoute: BeastRoute,
    onSelect: (BeastRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ascension_bottom_nav_bar"),
        color = colors.cardBg,
        tonalElevation = AscensionTheme.elevation.raised
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle metallic top hairline border
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                colors.border,
                                colors.spartanGold.copy(alpha = 0.32f),
                                colors.border
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AscensionNavigationSpec.primaryDestinations.forEach { dest ->
                    val isSelected = currentRoute == dest.route
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) colors.champagneGold else colors.textMuted,
                        animationSpec = motion.standardTween(motion.selectionMs),
                        label = "nav_color_${dest.route.name}"
                    )
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (isSelected) 28.dp else 0.dp,
                        animationSpec = motion.standardTween(motion.selectionMs),
                        label = "nav_bar_${dest.route.name}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected && !motion.reducedMotion) 1.06f else 1f,
                        animationSpec = motion.standardTween(motion.selectionMs),
                        label = "nav_scale_${dest.route.name}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .semantics { selected = isSelected }
                            .clickable(
                                role = Role.Tab,
                                onClick = { onSelect(dest.route) }
                            )
                            .padding(vertical = 4.dp)
                            .testTag(dest.testTagId),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // Top metallic selection blade (crisp, restrained, zero neon blur)
                        Box(
                            modifier = Modifier
                                .width(indicatorWidth)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isSelected) colors.spartanGold else Color.Transparent
                                )
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) colors.spartanGold.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 12.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = contentColor,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AscensionPrimaryNavigationRail(
    currentRoute: BeastRoute,
    onSelect: (BeastRoute) -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = colors.cardBg,
        header = {
            Spacer(Modifier.height(8.dp))
            AscensionQuickAddFab(
                onClick = onQuickAdd,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    ) {
        Spacer(Modifier.height(8.dp))
        AscensionNavigationSpec.primaryDestinations.forEach { dest ->
            val selected = currentRoute == dest.route
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(dest.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label
                    )
                },
                label = {
                    Text(
                        text = dest.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.champagneGold,
                    selectedTextColor = colors.champagneGold,
                    indicatorColor = colors.spartanGold.copy(alpha = 0.16f),
                    unselectedIconColor = colors.textMuted,
                    unselectedTextColor = colors.textMuted
                ),
                modifier = Modifier.testTag(dest.testTagId)
            )
        }
    }
}

@Composable
fun AscensionQuickAddFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !motion.reducedMotion) 0.94f else 1f,
        animationSpec = motion.standardTween(motion.pressMs),
        label = "quick_add_fab_scale"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        color = colors.spartanGold,
        contentColor = Color(0xFF08090D),
        border = BorderStroke(1.dp, colors.champagneGold.copy(alpha = 0.7f)),
        shadowElevation = AscensionTheme.elevation.overlay,
        modifier = modifier
            .size(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("global_quick_add_fab")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Global Quick Add",
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
