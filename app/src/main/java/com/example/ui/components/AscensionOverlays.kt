package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.BeastRoute
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

// =============================================================================
// ASCENSION 3.0 — OVERLAYS:
// 1. AscensionModuleCatalog + AscensionAllModulesSheet (7 RPG Categories + Search)
// 2. AscensionQuickAddSheet (Categorized <10s Logging + Prominent Hydration Strip)
// 3. AscensionDashboardCustomizeSheet (Accessible Reordering + Visibility Toggles)
// =============================================================================

enum class ModuleCategory(val title: String) {
    TRAINING_PERFORMANCE("Training & Performance"),
    CHARACTER_ASCENSION("Character & Ascension"),
    NUTRITION_PREP("Nutrition & Preparation"),
    HEALTH_RECOVERY("Health & Recovery"),
    PLANNING_DISCIPLINE("Planning & Discipline"),
    FINANCE_MEMBERSHIP("Finance & Membership"),
    SETTINGS_DATA("Settings & Data")
}

enum class ModuleAccentRole {
    GOLD, LIME, SYSTEM_BLUE, VIOLET, EMERALD, MUTED
}

data class AscensionModuleEntry(
    val route: BeastRoute,
    val category: ModuleCategory,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentRole: ModuleAccentRole
)

object AscensionModuleCatalog {
    val allModules: List<AscensionModuleEntry> = listOf(
        // 1. Training & Performance
        AscensionModuleEntry(
            BeastRoute.CULT_HUB,
            ModuleCategory.TRAINING_PERFORMANCE,
            "Cult Command Centre",
            "Membership status, gym visits & equipment",
            Icons.Default.FitnessCenter,
            ModuleAccentRole.LIME
        ),
        AscensionModuleEntry(
            BeastRoute.GYM_PREP,
            ModuleCategory.TRAINING_PERFORMANCE,
            "Gym Preparation",
            "Bag checklist, pre-gym routine & arrival",
            Icons.Default.Backpack,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.MUSCLE_MAP,
            ModuleCategory.TRAINING_PERFORMANCE,
            "Muscle Development Map",
            "16 muscles front & back weekly volume",
            Icons.Default.AccessibilityNew,
            ModuleAccentRole.LIME
        ),
        AscensionModuleEntry(
            BeastRoute.INBODY,
            ModuleCategory.TRAINING_PERFORMANCE,
            "InBody & Body Comp",
            "Reports, OCR scan & segmental analytics",
            Icons.Default.MonitorWeight,
            ModuleAccentRole.GOLD
        ),

        // 2. Character & Ascension
        AscensionModuleEntry(
            BeastRoute.CHARACTER,
            ModuleCategory.CHARACTER_ASCENSION,
            "Character Evolution",
            "10 ranks, XP progression, titles & themes",
            Icons.Default.MilitaryTech,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.TROPHIES,
            ModuleCategory.CHARACTER_ASCENSION,
            "Trophy Room",
            "Badges, rarity tiers & shareable cards",
            Icons.Default.EmojiEvents,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.CHALLENGES,
            ModuleCategory.CHARACTER_ASCENSION,
            "Challenges & Beast XP",
            "Active challenges & complete XP ledger",
            Icons.Default.WorkspacePremium,
            ModuleAccentRole.LIME
        ),
        AscensionModuleEntry(
            BeastRoute.WRAPPED,
            ModuleCategory.CHARACTER_ASCENSION,
            "Beast Mode Wrapped",
            "Monthly & yearly transformation recaps",
            Icons.Default.AutoGraph,
            ModuleAccentRole.SYSTEM_BLUE
        ),

        // 3. Nutrition & Preparation
        AscensionModuleEntry(
            BeastRoute.SUPPLEMENTS,
            ModuleCategory.NUTRITION_PREP,
            "Supplements",
            "Creatine streak & evidence-based stack",
            Icons.Default.Medication,
            ModuleAccentRole.SYSTEM_BLUE
        ),
        AscensionModuleEntry(
            BeastRoute.GROCERIES,
            ModuleCategory.NUTRITION_PREP,
            "Groceries & Meal Prep",
            "Pantry inventory, appliances & Sunday prep",
            Icons.Default.ShoppingCart,
            ModuleAccentRole.EMERALD
        ),

        // 4. Health & Recovery
        AscensionModuleEntry(
            BeastRoute.PERSONALIZATION,
            ModuleCategory.HEALTH_RECOVERY,
            "Personalization Engine",
            "BMR/TDEE targets, workout split, path & history",
            Icons.Default.Tune,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.AUTOMATION_CENTRE,
            ModuleCategory.HEALTH_RECOVERY,
            "Automation & Controls",
            "Morning briefing, smart prep, summaries & motion",
            Icons.Default.AutoAwesome,
            ModuleAccentRole.LIME
        ),
        AscensionModuleEntry(
            BeastRoute.WOMENS_HEALTH,
            ModuleCategory.HEALTH_RECOVERY,
            "Goddess Health & Performance",
            "Opt-in cycle log, symptom training & care",
            Icons.Default.Favorite,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.RECOVERY,
            ModuleCategory.HEALTH_RECOVERY,
            "Sleep & Recovery",
            "Sleep logs, readiness & Zone-2 cardio",
            Icons.Default.Bedtime,
            ModuleAccentRole.VIOLET
        ),
        AscensionModuleEntry(
            BeastRoute.PHOTOS,
            ModuleCategory.HEALTH_RECOVERY,
            "Progress Photos",
            "Private vault, side-by-side & timelapse",
            Icons.Default.PhotoCamera,
            ModuleAccentRole.SYSTEM_BLUE
        ),

        // 5. Planning & Discipline
        AscensionModuleEntry(
            BeastRoute.BRIEFINGS,
            ModuleCategory.PLANNING_DISCIPLINE,
            "Briefings & Daily Missions",
            "Morning/evening briefings & RPG quests",
            Icons.Default.WbSunny,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.HABITS,
            ModuleCategory.PLANNING_DISCIPLINE,
            "Habits & Discipline",
            "Weekly /100 score, daily toggles & streaks",
            Icons.Default.CheckCircle,
            ModuleAccentRole.EMERALD
        ),
        AscensionModuleEntry(
            BeastRoute.ROADMAP,
            ModuleCategory.PLANNING_DISCIPLINE,
            "12–24 Month Roadmap",
            "Transformation phases & milestone targets",
            Icons.Default.Timeline,
            ModuleAccentRole.LIME
        ),
        AscensionModuleEntry(
            BeastRoute.SCHEDULE,
            ModuleCategory.PLANNING_DISCIPLINE,
            "Daily Schedule",
            "Customizable training, meal & sleep blocks + .ICS export",
            Icons.Default.Schedule,
            ModuleAccentRole.VIOLET
        ),
        AscensionModuleEntry(
            BeastRoute.ACTION_PLAN,
            ModuleCategory.PLANNING_DISCIPLINE,
            "Start Here & Golden Rules",
            "24h / 7d / 30d checklist & 10 core laws",
            Icons.Default.Bolt,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.VISION_BOARD,
            ModuleCategory.PLANNING_DISCIPLINE,
            "Private Vision Board",
            "Personal goals, anchors & future letters",
            Icons.Default.AutoAwesome,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.JOURNAL,
            ModuleCategory.PLANNING_DISCIPLINE,
            "Future-Self Journal",
            "Private daily reflections & lessons learned",
            Icons.Default.MenuBook,
            ModuleAccentRole.VIOLET
        ),

        // 6. Finance & Membership
        AscensionModuleEntry(
            BeastRoute.FINANCE,
            ModuleCategory.FINANCE_MEMBERSHIP,
            "Fitness Finance & Budget",
            "Monthly spend, budget cap & protein per ₹",
            Icons.Default.AccountBalanceWallet,
            ModuleAccentRole.GOLD
        ),
        AscensionModuleEntry(
            BeastRoute.REPORTS,
            ModuleCategory.FINANCE_MEMBERSHIP,
            "Weekly & Monthly Reports",
            "Automated reviews & shareable summaries",
            Icons.Default.Assessment,
            ModuleAccentRole.SYSTEM_BLUE
        ),

        // 7. Settings & Data
        AscensionModuleEntry(
            BeastRoute.SETTINGS,
            ModuleCategory.SETTINGS_DATA,
            "Settings & Privacy",
            "Themes, reduced motion, lock & reminders",
            Icons.Default.Settings,
            ModuleAccentRole.MUTED
        ),
        AscensionModuleEntry(
            BeastRoute.BACKUP,
            ModuleCategory.SETTINGS_DATA,
            "Backup & Restore",
            "JSON, ZIP archive, CSV exports & local data",
            Icons.Default.Backup,
            ModuleAccentRole.SYSTEM_BLUE
        )
    )

    fun filterByQuery(query: String): List<Pair<ModuleCategory, List<AscensionModuleEntry>>> {
        val trimmed = query.trim()
        val matched = if (trimmed.isEmpty()) {
            allModules
        } else {
            allModules.filter { entry ->
                entry.title.contains(trimmed, ignoreCase = true) ||
                    entry.subtitle.contains(trimmed, ignoreCase = true) ||
                    entry.category.title.contains(trimmed, ignoreCase = true)
            }
        }
        return ModuleCategory.entries.mapNotNull { category ->
            val items = matched.filter { it.category == category }
            if (items.isEmpty()) null else category to items
        }
    }
}

@Composable
private fun resolveModuleAccent(role: ModuleAccentRole): Color {
    val colors = AscensionTheme.colors
    return when (role) {
        ModuleAccentRole.GOLD -> colors.spartanGold
        ModuleAccentRole.LIME -> colors.lime
        ModuleAccentRole.SYSTEM_BLUE -> colors.systemBlue
        ModuleAccentRole.VIOLET -> colors.violet
        ModuleAccentRole.EMERALD -> colors.emerald
        ModuleAccentRole.MUTED -> colors.textMuted
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AscensionAllModulesSheet(
    onDismiss: () -> Unit,
    onNavigate: (BeastRoute) -> Unit
) {
    val colors = AscensionTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val groupedModules = remember(searchQuery) {
        AscensionModuleCatalog.filterByQuery(searchQuery)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .testTag("all_modules_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PROJECT BEAST MODE • COMMAND CENTRE",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.spartanGold
                    )
                    Text(
                        text = "All Modules",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close All Modules", tint = colors.textMuted)
                }
            }

            Spacer(Modifier.height(10.dp))

            AscensionSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Search 25 modules (e.g. Personalization, InBody, Sleep, Backup)",
                modifier = Modifier.testTag("all_modules_search")
            )

            Spacer(Modifier.height(12.dp))

            if (groupedModules.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.SearchOff, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(32.dp))
                        Text("No matching module found", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        AscensionTertiaryButton(text = "Clear Filter", onClick = { searchQuery = "" })
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groupedModules.forEach { (category, entries) ->
                        item(key = "cat_${category.name}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.spartanGold)
                                )
                                Text(
                                    text = category.title.uppercase(),
                                    style = AscensionTextStyles.sectionKicker,
                                    color = colors.champagneGold,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }
                        }

                        items(entries, key = { it.route.name }) { entry ->
                            val accent = resolveModuleAccent(entry.accentRole)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 60.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(role = Role.Button) {
                                        onDismiss()
                                        onNavigate(entry.route)
                                    }
                                    .testTag("more_${entry.route.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = colors.cardBg,
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = entry.icon,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = entry.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Open ${entry.title}",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// GLOBAL QUICK ADD ACTION SHEET (Categorized, <10s Fast Logging)
// =============================================================================

private data class QuickAddTile(
    val label: String,
    val hint: String,
    val icon: ImageVector,
    val accentRole: ModuleAccentRole,
    val route: BeastRoute? = null,
    val inlineFormKey: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AscensionQuickAddSheet(
    onDismiss: () -> Unit,
    onQuickWater: (Int) -> Unit,
    onQuickWeight: (Double, Double?) -> Unit,
    onQuickSteps: (Int) -> Unit,
    onQuickSleep: (Double, Int) -> Unit,
    onQuickExpense: (String, String, Double) -> Unit,
    onNavigate: (BeastRoute) -> Unit
) {
    val colors = AscensionTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeForm by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .testTag("quick_add_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (activeForm != null) {
                        IconButton(
                            onClick = { activeForm = null },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Quick Add categories",
                                tint = colors.textPrimary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "GLOBAL QUICK ADD",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.spartanGold
                        )
                        Text(
                            text = if (activeForm == null) "Log in Under 10 Seconds" else "Quick Log • $activeForm",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Quick Add", tint = colors.textMuted)
                }
            }

            when (activeForm) {
                null -> {
                    // Prominent 1-Tap Hydration Strip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.systemBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.WaterDrop, contentDescription = null, tint = colors.systemBlue, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "INSTANT HYDRATION",
                                    style = AscensionTextStyles.sectionKicker,
                                    color = colors.systemBlue
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(250, 500, 750).forEach { ml ->
                                    Surface(
                                        onClick = {
                                            onQuickWater(ml)
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.systemBlue.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, colors.systemBlue.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("quick_water_$ml")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                            Text(
                                                text = "+$ml ml",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.systemBlue,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Categorized Actions: Training, Nutrition, Daily Tracking
                    val trainingTiles = listOf(
                        QuickAddTile("Workout", "Programs", Icons.Default.FitnessCenter, ModuleAccentRole.LIME, route = BeastRoute.TRAIN),
                        QuickAddTile("Measurement", "Body stats", Icons.Default.Straighten, ModuleAccentRole.GOLD, route = BeastRoute.PROGRESS),
                        QuickAddTile("InBody", "Scan / log", Icons.Default.Biotech, ModuleAccentRole.GOLD, route = BeastRoute.INBODY)
                    )
                    val nutritionTiles = listOf(
                        QuickAddTile("Meal", "Food & kcal", Icons.Default.Restaurant, ModuleAccentRole.GOLD, route = BeastRoute.NUTRITION),
                        QuickAddTile("Water", "Custom ml", Icons.Default.WaterDrop, ModuleAccentRole.SYSTEM_BLUE, inlineFormKey = "Water"),
                        QuickAddTile("Supplement", "Creatine", Icons.Default.Medication, ModuleAccentRole.SYSTEM_BLUE, route = BeastRoute.SUPPLEMENTS)
                    )
                    val dailyTrackingTiles = listOf(
                        QuickAddTile("Weight", "Scale kg", Icons.Default.MonitorWeight, ModuleAccentRole.GOLD, inlineFormKey = "Weight"),
                        QuickAddTile("Steps", "Daily walk", Icons.AutoMirrored.Filled.DirectionsWalk, ModuleAccentRole.LIME, inlineFormKey = "Steps"),
                        QuickAddTile("Sleep", "Hours & Q", Icons.Default.Bedtime, ModuleAccentRole.VIOLET, inlineFormKey = "Sleep"),
                        QuickAddTile("Expense", "Spend ₹", Icons.Default.CurrencyRupee, ModuleAccentRole.GOLD, inlineFormKey = "Expense"),
                        QuickAddTile("Photo", "Vault", Icons.Default.PhotoCamera, ModuleAccentRole.SYSTEM_BLUE, route = BeastRoute.PHOTOS)
                    )

                    QuickAddCategoryBlock("Training", trainingTiles) { tile ->
                        if (tile.route != null) {
                            onDismiss()
                            onNavigate(tile.route)
                        } else {
                            activeForm = tile.inlineFormKey
                        }
                    }

                    QuickAddCategoryBlock("Nutrition", nutritionTiles) { tile ->
                        if (tile.route != null) {
                            onDismiss()
                            onNavigate(tile.route)
                        } else {
                            activeForm = tile.inlineFormKey
                        }
                    }

                    QuickAddCategoryBlock("Daily Tracking", dailyTrackingTiles) { tile ->
                        if (tile.route != null) {
                            onDismiss()
                            onNavigate(tile.route)
                        } else {
                            activeForm = tile.inlineFormKey
                        }
                    }
                }

                "Water" -> {
                    var customMl by remember { mutableStateOf("350") }
                    OutlinedTextField(
                        value = customMl,
                        onValueChange = { customMl = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Water Amount (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(250, 500, 750, 1000)) { preset ->
                            AssistChip(
                                onClick = { customMl = preset.toString() },
                                label = { Text("${preset} ml", fontFamily = JetBrainsMonoFontFamily) }
                            )
                        }
                    }
                    AscensionPrimaryButton(
                        text = "Log Hydration",
                        icon = Icons.Default.WaterDrop,
                        onClick = {
                            val ml = customMl.toIntOrNull()
                            if (ml != null && ml in 50..5000) {
                                onQuickWater(ml)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                "Weight" -> {
                    var weightTxt by remember { mutableStateOf("") }
                    var waistTxt by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = weightTxt,
                        onValueChange = { weightTxt = it },
                        label = { Text("Current Weight (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = waistTxt,
                        onValueChange = { waistTxt = it },
                        label = { Text("Optional Waist (cm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AscensionPrimaryButton(
                        text = "Save Weigh-In",
                        icon = Icons.Default.Check,
                        onClick = {
                            val w = weightTxt.toDoubleOrNull()
                            if (w != null && w in 30.0..250.0) {
                                onQuickWeight(w, waistTxt.toDoubleOrNull())
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                "Steps" -> {
                    var stepsTxt by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = stepsTxt,
                        onValueChange = { stepsTxt = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Today's Steps (manual)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(6000, 8000, 10000, 12000)) { preset ->
                            AssistChip(
                                onClick = { stepsTxt = preset.toString() },
                                label = { Text("$preset", fontFamily = JetBrainsMonoFontFamily) }
                            )
                        }
                    }
                    AscensionPrimaryButton(
                        text = "Save Steps",
                        icon = Icons.Default.Check,
                        onClick = {
                            stepsTxt.toIntOrNull()?.let {
                                onQuickSteps(it)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                "Sleep" -> {
                    var hoursTxt by remember { mutableStateOf("7.5") }
                    var quality by remember { mutableIntStateOf(4) }
                    OutlinedTextField(
                        value = hoursTxt,
                        onValueChange = { hoursTxt = it },
                        label = { Text("Sleep Duration (hours)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Sleep Quality (1–5)", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (1..5).forEach { q ->
                                FilterChip(
                                    selected = quality == q,
                                    onClick = { quality = q },
                                    label = { Text("$q") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    AscensionPrimaryButton(
                        text = "Save Sleep Log",
                        icon = Icons.Default.Bedtime,
                        onClick = {
                            hoursTxt.toDoubleOrNull()?.let {
                                onQuickSleep(it, quality)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                "Expense" -> {
                    var itemTxt by remember { mutableStateOf("") }
                    var amountTxt by remember { mutableStateOf("") }
                    var cat by remember { mutableStateOf("Eggs") }
                    OutlinedTextField(
                        value = itemTxt,
                        onValueChange = { itemTxt = it },
                        label = { Text("Item (e.g., 30 Egg Tray, Soya Chunks)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountTxt,
                        onValueChange = { amountTxt = it },
                        label = { Text("Amount (₹ INR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Eggs", "Soya", "Gym", "Extra Groceries", "Supplements")) { c ->
                            FilterChip(
                                selected = cat == c,
                                onClick = { cat = c },
                                label = { Text(c) }
                            )
                        }
                    }
                    AscensionPrimaryButton(
                        text = "Log Expense",
                        icon = Icons.Default.CurrencyRupee,
                        onClick = {
                            val amt = amountTxt.toDoubleOrNull()
                            if (itemTxt.isNotBlank() && amt != null && amt >= 0) {
                                onQuickExpense(itemTxt.trim(), cat, amt)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAddCategoryBlock(
    title: String,
    tiles: List<QuickAddTile>,
    onSelect: (QuickAddTile) -> Unit
) {
    val colors = AscensionTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = AscensionTextStyles.sectionKicker,
            color = colors.textMuted,
            modifier = Modifier.semantics { heading() }
        )
        tiles.chunked(2).forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowTiles.forEach { tile ->
                    val accent = resolveModuleAccent(tile.accentRole)
                    Surface(
                        onClick = { onSelect(tile) },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("quick_add_${tile.label.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tile.icon,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tile.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tile.hint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowTiles.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

// =============================================================================
// DASHBOARD CUSTOMIZATION BOTTOM SHEET
// Preserves all 8 existing card keys, persisted order CSV & visibility CSV.
// =============================================================================

data class DashboardCardMeta(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

val defaultDashboardCardMetas: List<DashboardCardMeta> = listOf(
    DashboardCardMeta("mission", "Today's Workout Mission", "Primary workout, mode switcher & ramp-up", Icons.Default.FitnessCenter),
    DashboardCardMeta("macros", "Nutrition & Calories", "Calorie ring, protein floor & full macros", Icons.Default.Restaurant),
    DashboardCardMeta("hydration_steps", "Hydration & Steps", "Water quick-log buttons & step progress", Icons.Default.WaterDrop),
    DashboardCardMeta("weight", "Weight & Body Comp", "Scale trend, 7-day average & body fat %", Icons.Default.MonitorWeight),
    DashboardCardMeta("discipline", "Discipline & Habits", "Weekly /100 score & 1-tap creatine toggle", Icons.Default.CheckCircle),
    DashboardCardMeta("finance", "Fitness Finance", "Monthly spend & household-first budget cap", Icons.Default.AccountBalanceWallet),
    DashboardCardMeta("pr_milestones", "PRs & Next Milestone", "Latest strength record & roadmap target", Icons.Default.EmojiEvents),
    DashboardCardMeta("recovery", "Sleep & Recovery", "Latest sleep duration, quality & pacing cue", Icons.Default.Bedtime)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AscensionDashboardCustomizeSheet(
    orderedIds: List<String>,
    hiddenIds: Set<String>,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onToggleVisible: (String, Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AscensionTheme.colors
    val metaById = remember { defaultDashboardCardMetas.associateBy { it.id } }
    val visibleCount = orderedIds.count { it !in hiddenIds }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .testTag("customize_dashboard_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HOME LAYOUT • $visibleCount OF ${orderedIds.size} VISIBLE",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.spartanGold
                    )
                    Text(
                        text = "Customize Dashboard",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                }
                AscensionTertiaryButton(
                    text = "Reset",
                    onClick = onResetDefaults,
                    contentColor = colors.systemBlue,
                    modifier = Modifier.testTag("customize_reset_btn")
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Reorder sections or toggle visibility. Existing saved preferences are preserved automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(orderedIds.indices.toList(), key = { idx -> orderedIds[idx] }) { idx ->
                    val id = orderedIds[idx]
                    val meta = metaById[id] ?: DashboardCardMeta(id, id, "", Icons.Default.Dashboard)
                    val visible = id !in hiddenIds

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (visible) colors.cardBg else colors.cardBg.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (visible) colors.border else colors.border.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column {
                                IconButton(
                                    onClick = { onMoveUp(idx) },
                                    enabled = idx > 0,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("reorder_up_$id")
                                ) {
                                    Icon(
                                        Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Move ${meta.title} up",
                                        tint = if (idx > 0) colors.champagneGold else colors.border
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveDown(idx) },
                                    enabled = idx < orderedIds.lastIndex,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("reorder_down_$id")
                                ) {
                                    Icon(
                                        Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Move ${meta.title} down",
                                        tint = if (idx < orderedIds.lastIndex) colors.champagneGold else colors.border
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.spartanGold.copy(alpha = if (visible) 0.14f else 0.06f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = meta.icon,
                                    contentDescription = null,
                                    tint = if (visible) colors.spartanGold else colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = meta.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (visible) colors.textPrimary else colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = meta.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Switch(
                                checked = visible,
                                onCheckedChange = { onToggleVisible(id, it) },
                                modifier = Modifier.testTag("toggle_card_$id")
                            )
                        }
                    }
                }
            }

            AscensionPrimaryButton(
                text = "Done",
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("customize_done_btn")
            )
        }
    }
}
