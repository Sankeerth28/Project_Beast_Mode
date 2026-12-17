package com.example.ui.character

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AscensionRpgEngine
import com.example.data.db.CharacterEquipmentLoadoutEntity
import com.example.data.db.RpgCampaignEntity
import com.example.data.db.RpgQuestEntity
import com.example.data.db.SkillTreeNodeEntity
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Phase 7B — Live 3D Cosmetic Wardrobe Section.
 * Allows instant live equipping of unlocked Armour Finishes, Crowns, Capes, Auras, Pedestals,
 * and Chamber Idle Poses onto the real-time Filament 3D Character with zero reload.
 */
@Composable
fun Live3DCosmeticWardrobeSection(
    loadout: CharacterEquipmentLoadoutEntity,
    unlockedCosmeticIds: Set<String>,
    onEquipCosmetic: (AscensionRpgEngine.CosmeticSlot, String, String) -> Unit,
    onLockedTap: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    var activeSlot by remember { mutableStateOf(AscensionRpgEngine.CosmeticSlot.ARMOR_FINISH) }
    val slotItems = remember(activeSlot) {
        AscensionRpgEngine.COSMETIC_CATALOG.filter { it.slot == activeSlot }
    }

    val currentEquippedForSlot = when (activeSlot) {
        AscensionRpgEngine.CosmeticSlot.ARMOR_FINISH -> loadout.armorFinishId
        AscensionRpgEngine.CosmeticSlot.CROWN -> loadout.crownStyleId
        AscensionRpgEngine.CosmeticSlot.CAPE -> loadout.capeStyleId
        AscensionRpgEngine.CosmeticSlot.AURA -> loadout.auraColorId
        AscensionRpgEngine.CosmeticSlot.PEDESTAL -> loadout.pedestalStyleId
        AscensionRpgEngine.CosmeticSlot.POSE -> loadout.idlePoseId
    }

    AscensionSurfaceCard(
        accentColor = colors.spartanGold.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("cosmetic_wardrobe_section")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "3D COSMETIC WARDROBE (PROGRESSION-EARNED)",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.champagneGold
                    )
                    Text(
                        text = "Changes update your 3D Character live. Zero loot boxes or pay-to-win.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
                Text(
                    text = "${unlockedCosmeticIds.size}/${AscensionRpgEngine.COSMETIC_CATALOG.map { it.cosmeticId }.distinct().size}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.lime
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AscensionRpgEngine.CosmeticSlot.entries
                    .filter { it != AscensionRpgEngine.CosmeticSlot.POSE }
                    .forEach { slot ->
                        FilterChip(
                            selected = activeSlot == slot,
                            onClick = { activeSlot = slot },
                            label = { Text(slot.label, maxLines = 1) },
                            modifier = Modifier.testTag("wardrobe_slot_${slot.key.lowercase()}")
                        )
                    }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                slotItems.forEach { item ->
                    val unlocked = item.unlockedByDefault || item.cosmeticId in unlockedCosmeticIds
                    val equipped = currentEquippedForSlot == item.cosmeticId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (equipped) colors.spartanGold.copy(alpha = 0.16f) else colors.cardElevated,
                        border = BorderStroke(
                            1.dp,
                            when {
                                equipped -> colors.spartanGold
                                unlocked -> colors.border
                                else -> colors.border.copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (unlocked) {
                                    onEquipCosmetic(item.slot, item.cosmeticId, item.displayName)
                                } else {
                                    onLockedTap("${item.displayName} unlocks via: ${item.unlockConditionLabel}")
                                }
                            }
                            .testTag("cosmetic_item_${item.slot.key.lowercase()}_${item.cosmeticId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    equipped -> Icons.Default.CheckCircle
                                    unlocked -> Icons.Default.AutoAwesome
                                    else -> Icons.Default.Lock
                                },
                                contentDescription = null,
                                tint = when {
                                    equipped -> colors.lime
                                    unlocked -> colors.champagneGold
                                    else -> colors.textMuted
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (unlocked) colors.textPrimary else colors.textMuted
                                )
                                Text(
                                    text = if (unlocked) item.description else "Unlock: ${item.unlockConditionLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                    maxLines = 2
                                )
                            }
                            Text(
                                text = when {
                                    equipped -> "EQUIPPED"
                                    unlocked -> "EQUIP"
                                    else -> "LOCKED"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    equipped -> colors.lime
                                    unlocked -> colors.champagneGold
                                    else -> colors.textMuted
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Phase 7B — 7 Rest-Protected Virtual Gameplay Attributes Card (hideable, non-clinical).
 */
@Composable
fun VirtualRpgAttributesCard(
    attributes: List<AscensionRpgEngine.VirtualRpgAttribute>,
    restProtectionReason: String?,
    hidden: Boolean,
    onToggleHidden: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        accentColor = colors.lime.copy(alpha = 0.42f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("virtual_rpg_attributes_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ASCENSION RPG ATTRIBUTES (NON-CLINICAL)",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.lime
                    )
                    Text(
                        text = "7 gameplay scores derived from verified Room logs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
                TextButton(
                    onClick = { onToggleHidden(!hidden) },
                    modifier = Modifier.testTag("toggle_hide_virtual_attrs_btn")
                ) {
                    Text(if (hidden) "Show" else "Hide", color = colors.systemBlue)
                }
            }

            if (restProtectionReason != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.systemBlue.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, colors.systemBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = colors.systemBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = restProtectionReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary
                        )
                    }
                }
            }

            if (!hidden) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    attributes.forEach { attr ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${attr.label} · ${attr.tierLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "${attr.score}/100",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.champagneGold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (attr.score / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (attr.restProtected) colors.systemBlue else colors.lime,
                                trackColor = colors.cardElevated
                            )
                            Text(
                                text = attr.basisSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Phase 7B — 6-Branch Skill Tree (Cosmetics, Titles & Educational Milestones ONLY).
 */
@Composable
fun AscensionSkillTreeSection(
    nodes: List<SkillTreeNodeEntity>,
    onSyncSkills: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val branches = listOf(
        "STRENGTH" to "Strength Mastery",
        "ENDURANCE" to "Endurance Engine",
        "FUEL" to "Fuel Discipline",
        "MOBILITY" to "Mobility & Resilience",
        "RECOVERY" to "Recovery Mastery",
        "CONSISTENCY" to "Consistency & Focus"
    )
    var selectedBranch by remember { mutableStateOf("STRENGTH") }
    val branchNodes = remember(nodes, selectedBranch) {
        nodes.filter { it.branch.equals(selectedBranch, ignoreCase = true) }
    }

    AscensionSurfaceCard(
        accentColor = colors.spartanGold.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ascension_skill_tree_section")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "6-BRANCH ASCENSION SKILL TREE",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.champagneGold
                    )
                    Text(
                        text = "Unlocks cosmetics & titles only — core workouts, fuel, and safety are always free.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
                IconButton(
                    onClick = onSyncSkills,
                    modifier = Modifier.testTag("sync_skill_tree_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Sync skill tree unlocks",
                        tint = colors.lime
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                branches.forEach { (key, title) ->
                    val unlockedInBranch = nodes.count { it.branch == key && it.unlocked }
                    val totalInBranch = nodes.count { it.branch == key }
                    FilterChip(
                        selected = selectedBranch == key,
                        onClick = { selectedBranch = key },
                        label = { Text("$title ($unlockedInBranch/$totalInBranch)", maxLines = 1) },
                        modifier = Modifier.testTag("skill_branch_${key.lowercase()}")
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                branchNodes.forEach { node ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (node.unlocked) colors.lime.copy(alpha = 0.12f) else colors.cardElevated,
                        border = BorderStroke(
                            1.dp,
                            if (node.unlocked) colors.lime.copy(alpha = 0.65f) else colors.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("skill_node_${node.nodeId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (node.unlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (node.unlocked) colors.lime else colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = node.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = node.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = "Requirement: ${node.requiredCondition}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (node.unlocked) colors.lime else colors.champagneGold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Phase 7B — Dynamic Quests & Optional Pausable Boss Campaigns Panel.
 */
@Composable
fun RpgQuestsAndCampaignsSection(
    quests: List<RpgQuestEntity>,
    campaigns: List<RpgCampaignEntity>,
    onCompleteQuest: (String) -> Unit,
    onReplaceQuest: (String) -> Unit,
    onToggleCampaign: (String) -> Unit,
    onAdvanceCampaign: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val activeQuests = remember(quests) { quests.filter { it.status == "ACTIVE" } }
    val completedQuests = remember(quests) { quests.filter { it.status == "COMPLETED" } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Dynamic Quests Card
        AscensionSurfaceCard(
            accentColor = colors.lime.copy(alpha = 0.50f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rpg_quests_section")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DYNAMIC QUEST BOARD",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.lime
                        )
                        Text(
                            text = "Daily, weekly, recovery & comeback quests. Swap any quest with zero penalty.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    Text(
                        text = "${completedQuests.size} Done",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.champagneGold
                    )
                }

                activeQuests.take(6).forEach { quest ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rpg_quest_card_${quest.questId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${quest.cadence} • ${quest.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "+${quest.rewardXp} XP",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.champagneGold
                                )
                            }
                            Text(
                                text = quest.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onCompleteQuest(quest.questId) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.lime,
                                        contentColor = Color(0xFF08090D)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("claim_quest_${quest.questId}")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Claim Quest", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onReplaceQuest(quest.questId) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("swap_quest_${quest.questId}")
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Swap")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Optional Pausable Boss Campaigns Card
        AscensionSurfaceCard(
            accentColor = colors.spartanGold.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rpg_campaigns_section")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "OPTIONAL BOSS CAMPAIGNS (PAUSE ANYTIME)",
                    style = AscensionTextStyles.sectionKicker,
                    color = colors.champagneGold
                )
                Text(
                    text = "Multi-milestone transformation arcs. Pause or resume anytime with zero penalty.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )

                campaigns.forEach { camp ->
                    val progress = (camp.completedMilestones.toFloat() / camp.totalMilestones.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (camp.status == "COMPLETED") colors.spartanGold.copy(alpha = 0.14f) else colors.cardElevated,
                        border = BorderStroke(
                            1.dp,
                            when {
                                camp.status == "COMPLETED" -> colors.spartanGold
                                camp.status == "ACTIVE" && !camp.isPaused -> colors.lime.copy(alpha = 0.65f)
                                else -> colors.border
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rpg_campaign_${camp.campaignId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Flag,
                                        contentDescription = null,
                                        tint = if (camp.isPaused) colors.textMuted else colors.champagneGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${camp.title} · Boss: ${camp.bossTitle}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${camp.completedMilestones}/${camp.totalMilestones}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.lime
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (camp.isPaused) colors.textMuted else colors.spartanGold,
                                trackColor = colors.background
                            )

                            if (camp.status != "COMPLETED") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onToggleCampaign(camp.campaignId) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("toggle_campaign_${camp.campaignId}")
                                    ) {
                                        Icon(
                                            imageVector = if (camp.status == "ACTIVE" && !camp.isPaused) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            when {
                                                camp.status == "NOT_STARTED" -> "Start"
                                                camp.isPaused -> "Resume"
                                                else -> "Pause"
                                            }
                                        )
                                    }
                                    if (camp.status == "ACTIVE" && !camp.isPaused) {
                                        Button(
                                            onClick = { onAdvanceCampaign(camp.campaignId) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.spartanGold,
                                                contentColor = Color(0xFF08090D)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 40.dp)
                                                .testTag("advance_campaign_${camp.campaignId}")
                                        ) {
                                            Text("Log Milestone", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "CAMPAIGN CLEARED (+250 XP & Cosmetic Earned)",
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
    }
}
