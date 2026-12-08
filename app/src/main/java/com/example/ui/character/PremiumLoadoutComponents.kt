package com.example.ui.character

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.R
import com.example.core.AscensionEngine
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.components.BeastBadge
import com.example.ui.components.CharacterRankEmblem
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.BeastThemeCatalog
import com.example.ui.theme.BeastThemeOption
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.resolveThemeSpec

// =============================================================================
// PHASE 5 STAGE C — PREMIUM LOADOUT & REWARD COLLECTION COMPONENTS
// =============================================================================
// - EquippedTitleShowcaseCard: Prominent metallic obsidian & gold showcase of
//   the player's currently active title & origin rank.
// - CollectibleTitlesGridSection: All 10 real rank titles; earned equip via
//   existing `selectedTitleOverride`, locked preview requirement without equipping.
// - MiniatureThemePreviewSection: All 7 real `BeastThemeCatalog` themes rendered
//   with live miniature UI palette compositions (background, surface, accents,
//   sample progress bar, sample CTA button, Active/Unlocked/Locked state).
// - CosmeticEvolutionGalleryCard: Displays all 10 approved character illustrations
//   with honest disclosure that rank armor is artwork-only (not gear inventory).
// =============================================================================

@Composable
fun EquippedTitleShowcaseCard(
    equippedTitle: String,
    rankState: AscensionEngine.CharacterRankState,
    modifier: Modifier = Modifier,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
) {
    val colors = AscensionTheme.colors
    val originSpec = remember(equippedTitle, rankState.currentRank, appearanceStyle) {
        AscensionEngine.defaultRankSpecs.firstOrNull { spec ->
            spec.unlockedTitle == equippedTitle ||
                AscensionEngine.rankDisplayTitle(spec.index, appearanceStyle) == equippedTitle
        } ?: rankState.currentRank
    }
    val originRankName = remember(originSpec.index, appearanceStyle) {
        AscensionEngine.rankDisplayName(originSpec.index, appearanceStyle)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF131722),
        border = BorderStroke(1.25.dp, colors.spartanGold.copy(alpha = 0.72f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("equipped_title_showcase")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(colors.spartanGold.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CharacterRankEmblem(
                rankIndex = originSpec.index,
                accentColor = colors.lime,
                goldColor = colors.spartanGold,
                size = 54.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "EQUIPPED TITLE",
                    style = AscensionTextStyles.sectionKicker,
                    color = colors.champagneGold,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = equippedTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 2,
                    modifier = Modifier.testTag("equipped_title_value")
                )
                Text(
                    text = "Origin: Lvl ${originSpec.level} $originRankName · Shown on Command Centre & Home Hero",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 2
                )
            }
            BeastBadge("ACTIVE", colors.lime)
        }
    }
}

@Composable
fun CollectibleTitlesGridSection(
    rankState: AscensionEngine.CharacterRankState,
    equippedTitle: String,
    onSelectTitle: (String) -> Unit,
    onLockedTitleTap: (AscensionEngine.CharacterRankSpec, Int) -> Unit,
    modifier: Modifier = Modifier,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
) {
    val colors = AscensionTheme.colors
    val allSpecs = AscensionEngine.defaultRankSpecs

    AscensionSurfaceCard(
        modifier = modifier.testTag("character_titles_section"),
        accentColor = colors.spartanGold.copy(alpha = 0.48f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COLLECTIBLE TITLES (${rankState.unlockedTitles.size} / ${allSpecs.size})",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.champagneGold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Equip earned titles anytime; locked titles show exact rank requirement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = colors.champagneGold,
                    modifier = Modifier.size(20.dp)
                )
            }

            // 2-column responsive grid rows
            allSpecs.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { spec ->
                        val localizedTitle = AscensionEngine.rankDisplayTitle(spec.index, appearanceStyle)
                        val localizedRankName = AscensionEngine.rankDisplayName(spec.index, appearanceStyle)
                        val unlocked = spec.index <= rankState.currentRank.index
                        val active = equippedTitle == localizedTitle || equippedTitle == spec.unlockedTitle
                        val thresholdXp = rankState.thresholds.getOrElse(spec.index) { spec.defaultXp }
                        val tagKey = localizedTitle.lowercase().replace(" ", "_")

                        Surface(
                            onClick = {
                                if (unlocked) onSelectTitle(localizedTitle)
                                else onLockedTitleTap(spec, thresholdXp)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                active -> colors.spartanGold.copy(alpha = 0.16f)
                                unlocked -> colors.cardElevated.copy(alpha = 0.78f)
                                else -> colors.background.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = when {
                                    active -> colors.spartanGold
                                    unlocked -> colors.champagneGold.copy(alpha = 0.38f)
                                    else -> colors.border.copy(alpha = 0.65f)
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .defaultMinSize(minHeight = 84.dp)
                                .testTag(if (unlocked) "equip_title_$tagKey" else "locked_title_$tagKey")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "LVL ${spec.level}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (unlocked) colors.champagneGold else colors.textMuted
                                    )
                                    Icon(
                                        imageVector = when {
                                            active -> Icons.Default.CheckCircle
                                            unlocked -> Icons.Default.WorkspacePremium
                                            else -> Icons.Default.Lock
                                        },
                                        contentDescription = when {
                                            active -> "Equipped"
                                            unlocked -> "Unlocked"
                                            else -> "Locked"
                                        },
                                        tint = when {
                                            active -> colors.lime
                                            unlocked -> colors.champagneGold
                                            else -> colors.textMuted
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = localizedTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (unlocked) colors.textPrimary else colors.textMuted,
                                    maxLines = 2
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = when {
                                        active -> "EQUIPPED"
                                        unlocked -> "Tap to equip"
                                        else -> "$localizedRankName · $thresholdXp XP"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        active -> colors.lime
                                        unlocked -> colors.champagneGold
                                        else -> colors.textMuted
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun MiniatureThemePreviewSection(
    rankState: AscensionEngine.CharacterRankState,
    selectedThemeId: String,
    onSelectTheme: (String, String) -> Unit,
    onLockedThemeTap: (BeastThemeOption) -> Unit,
    modifier: Modifier = Modifier,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
) {
    val colors = AscensionTheme.colors

    AscensionSurfaceCard(
        modifier = modifier.testTag("character_themes_section"),
        accentColor = colors.lime.copy(alpha = 0.42f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VISUAL THEMES (${rankState.unlockedThemeIds.size} / ${BeastThemeCatalog.size} UNLOCKED)",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.champagneGold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Live miniature theme previews. Earned purely via rank progression.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = colors.lime,
                    modifier = Modifier.size(20.dp)
                )
            }

            BeastThemeCatalog.forEach { option ->
                val unlocked = option.id in rankState.unlockedThemeIds
                val selected = selectedThemeId == option.id
                ThemeMiniaturePreviewCard(
                    option = option,
                    unlocked = unlocked,
                    selected = selected,
                    requiredRankLabel = AscensionEngine.rankDisplayName(
                        (option.requiredRankLevel - 1).coerceIn(0, AscensionEngine.defaultRankSpecs.lastIndex),
                        appearanceStyle
                    ),
                    onClick = {
                        if (unlocked) onSelectTheme(option.id, option.name)
                        else onLockedThemeTap(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun ThemeMiniaturePreviewCard(
    option: BeastThemeOption,
    unlocked: Boolean,
    selected: Boolean,
    requiredRankLabel: String,
    onClick: () -> Unit
) {
    val colors = AscensionTheme.colors
    val resolved = remember(option.id) { resolveThemeSpec(option.id, darkTheme = true) }
    val previewExt = resolved.extended

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.cardElevated else colors.background.copy(alpha = 0.72f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = when {
                selected -> colors.lime
                unlocked -> option.previewAccent.copy(alpha = 0.48f)
                else -> colors.border.copy(alpha = 0.70f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_option_${option.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Miniature UI Theme Preview Composition
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(previewExt.background)
                    .border(1.dp, previewExt.border, RoundedCornerShape(12.dp))
                    .padding(7.dp)
                    .testTag("theme_mini_preview_${option.id}"),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Mini Header Row with Swatch Dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(option.previewAccent)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(option.previewAccent)
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(option.previewSecondary)
                        )
                    }
                }
                // Mini Surface Card + Sample Progress Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(previewExt.cardBg)
                        .border(0.5.dp, previewExt.border, RoundedCornerShape(6.dp))
                        .padding(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.70f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(previewExt.textPrimary.copy(alpha = 0.78f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(previewExt.background)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(option.previewAccent)
                        )
                    }
                }
                // Mini Sample CTA Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(option.previewAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(previewExt.background.copy(alpha = 0.85f))
                    )
                }
            }

            // Theme Identity & Status
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (unlocked) colors.textPrimary else colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    when {
                        selected -> BeastBadge("ACTIVE", colors.lime)
                        unlocked -> BeastBadge("UNLOCKED", colors.spartanGold)
                        else -> Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked",
                            tint = colors.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = when {
                        selected -> "Applied across all screens"
                        unlocked -> "Tap to apply theme"
                        else -> "Unlocks at Level ${option.requiredRankLevel} $requiredRankLabel"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        selected -> colors.lime
                        unlocked -> option.previewAccent
                        else -> colors.systemBlue
                    }
                )
            }
        }
    }
}

@Composable
fun CosmeticEvolutionGalleryCard(
    rankState: AscensionEngine.CharacterRankState,
    previewRankIndex: Int?,
    onPreviewRank: (Int) -> Unit,
    modifier: Modifier = Modifier,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
) {
    val colors = AscensionTheme.colors
    val context = LocalContext.current

    AscensionSurfaceCard(
        modifier = modifier.testTag("cosmetic_evolution_gallery"),
        accentColor = colors.systemBlue.copy(alpha = 0.45f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = colors.systemBlue,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "COSMETIC RANK ARTWORK GALLERY (10 STAGES)",
                    style = AscensionTextStyles.sectionKicker,
                    color = colors.systemBlue,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Text(
                text = "Armor evolves automatically with your real XP rank artwork across Command Centre and Home Hero (${appearanceStyle.label} 10-stage progression). Armor tiers are visual rank art — not independently equippable inventory items. Tap any stage to preview safely.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("cosmetic_gallery_strip")
            ) {
                itemsIndexed(AscensionEngine.defaultRankSpecs, key = { _, spec -> spec.index }) { idx, spec ->
                    val visualSpec = CharacterEvolutionAssetManifest.specForRankIndex(idx, appearanceStyle)
                    val localizedRankName = AscensionEngine.rankDisplayName(idx, appearanceStyle)
                    val threshold = rankState.thresholds.getOrElse(idx) { spec.defaultXp }
                    val reached = rankState.totalXp >= threshold
                    val isCurrent = idx == rankState.currentRank.index
                    val isPreviewed = previewRankIndex == idx
                    val drawableRes = visualSpec.dedicatedDrawableRes ?: R.drawable.img_warrior_initiate_1796556954491
                    val request = remember(context, drawableRes) {
                        ImageRequest.Builder(context)
                            .data(drawableRes)
                            .size(180, 240)
                            .crossfade(false)
                            .memoryCacheKey("loadout_gallery_$drawableRes")
                            .build()
                    }
                    val stageAccent = Color(visualSpec.accentHex)

                    Column(
                        modifier = Modifier
                            .width(106.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A0C12))
                            .border(
                                width = if (isCurrent || isPreviewed) 1.5.dp else 1.dp,
                                color = when {
                                    isPreviewed -> colors.systemBlue
                                    isCurrent -> colors.lime
                                    reached -> stageAccent.copy(alpha = 0.6f)
                                    else -> colors.border
                                },
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(role = Role.Button) { onPreviewRank(idx) }
                            .testTag("cosmetic_gallery_item_$idx")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        ) {
                            AsyncImage(
                                model = request,
                                contentDescription = "Level ${spec.level} $localizedRankName cosmetic armor artwork",
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                alpha = if (reached || isPreviewed) 1f else 0.84f,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (!reached) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC08090D)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Locked rank artwork",
                                        tint = Color(0xFFD4D8E1),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "LVL ${spec.level} · $localizedRankName",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (reached) colors.champagneGold else colors.textPrimary.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isCurrent) "ACTIVE RANK" else if (reached) "EARNED" else "$threshold XP",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isCurrent -> colors.lime
                                    reached -> colors.emerald
                                    else -> colors.textMuted
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
