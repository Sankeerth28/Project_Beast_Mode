package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BeastCalculations
import com.example.core.DateUtils
import com.example.data.db.GroceryItemEntity
import com.example.data.db.ScheduleBlockEntity
import com.example.data.db.SupplementEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import kotlin.math.max
import kotlin.math.roundToInt

// =============================================================================
// 1. PERSONAL FITNESS FINANCE TRACKER (Section 25)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    val today = remember { DateUtils.todayIso() }
    val monthKey = remember { DateUtils.monthKey(today) }

    val monthExpenses = state.expenses.filter { it.localDate.startsWith(monthKey) }
    val personalSpent = monthExpenses.filter { it.payerType == "Personal" }.sumOf { it.amountInr }
    val disposable = BeastCalculations.disposableIncomeInr(
        state.profile.totalAvailableMonthlyInr,
        state.profile.essentialExpensesMonthlyInr
    )

    var showAddExpense by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var checklistScore by remember { mutableIntStateOf(0) }
    val checklistAnswers = remember { mutableStateListOf(false, false, false, false, false, false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Fitness Finance (₹ INR)") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = { showBudgetDialog = true }) { Text("Budget", color = beast.gold) }
                    TextButton(onClick = { showAddExpense = true }) { Text("+ Expense", color = beast.lime) }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BeastCard(accentBorder = beast.gold) {
                    Text("MONTHLY SUMMARY ($monthKey)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "₹${personalSpent.roundToInt()} personal spent",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Fitness Cap: ₹${state.profile.monthlyFitnessBudgetInr.roundToInt()} • Remaining: ₹${max(0.0, state.profile.monthlyFitnessBudgetInr - personalSpent).roundToInt()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.lime
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Available ₹${state.profile.totalAvailableMonthlyInr.roundToInt()} − Essentials ₹${state.profile.essentialExpensesMonthlyInr.roundToInt()} = ₹${disposable.roundToInt()} disposable (do NOT spend all disposable money; zero borrowing for fitness).",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }

            // 6-Question Pre-Purchase Checklist (Section 25)
            item {
                val questions = listOf(
                    "Do I NOT already own something that does this?",
                    "Does this solve a genuine bottleneck?",
                    "Have I exhausted household food solutions first?",
                    "Are essential bills & emergency savings 100% safe?",
                    "Will I use it consistently for 90+ days?",
                    "Have I checked for a cheaper alternative?"
                )
                BeastCard {
                    Text("PRE-PURCHASE DISCIPLINE CHECKLIST", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    questions.forEachIndexed { idx, q ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = checklistAnswers[idx],
                                onCheckedChange = {
                                    checklistAnswers[idx] = it
                                    checklistScore = checklistAnswers.count { a -> a }
                                }
                            )
                            Text(q, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        if (checklistScore == 6) "Verdict: Reasonable planned purchase."
                        else "Verdict ($checklistScore/6): Pause and wait 48 hours before buying.",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (checklistScore == 6) beast.lime else beast.recovery
                    )
                }
            }

            item { Text("LOGGED EXPENSES (${monthExpenses.size} THIS MONTH)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted) }
            items(state.expenses.take(30), key = { it.id }) { e ->
                BeastCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.item, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${DateUtils.shortDate(e.localDate)} • ${e.category} • ${e.payerType}" + if (e.isRecurring) " • Recurring" else "", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("₹${e.amountInr.roundToInt()}", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = beast.gold)
                            IconButton(onClick = { viewModel.deleteExpense(e) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = beast.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddExpense) {
        var item by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Eggs") }
        var amount by remember { mutableStateOf("") }
        var payer by remember { mutableStateOf("Personal") }
        var recurring by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddExpense = false },
            title = { Text("Log Fitness Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = item, onValueChange = { item = it }, label = { Text("Item") }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (₹ INR)") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Gym", "Eggs", "Soya", "Groceries", "Creatine", "Whey")) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = payer == "Personal", onClick = { payer = "Personal" }, label = { Text("Personal") })
                        FilterChip(selected = payer == "Household", onClick = { payer = "Household" }, label = { Text("Household") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = recurring, onCheckedChange = { recurring = it })
                        Text("Recurring monthly cost", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull()
                    if (item.isNotBlank() && amt != null) {
                        viewModel.addExpense(item.trim(), cat, "", amt, recurring, payer, "", today)
                        showAddExpense = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddExpense = false }) { Text("Cancel") } }
        )
    }

    if (showBudgetDialog) {
        var avail by remember { mutableStateOf(state.profile.totalAvailableMonthlyInr.roundToInt().toString()) }
        var ess by remember { mutableStateOf(state.profile.essentialExpensesMonthlyInr.roundToInt().toString()) }
        var cap by remember { mutableStateOf(state.profile.monthlyFitnessBudgetInr.roundToInt().toString()) }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("Edit Monthly Budget Guardrails") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = avail, onValueChange = { avail = it }, label = { Text("Total Available ₹/mo") }, singleLine = true)
                    OutlinedTextField(value = ess, onValueChange = { ess = it }, label = { Text("Essential Bills & Savings ₹/mo") }, singleLine = true)
                    OutlinedTextField(value = cap, onValueChange = { cap = it }, label = { Text("Monthly Fitness Budget Cap ₹") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveMonthlyBudget(
                        cap.toDoubleOrNull() ?: 0.0,
                        avail.toDoubleOrNull() ?: 0.0,
                        ess.toDoubleOrNull() ?: 0.0
                    )
                    showBudgetDialog = false
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { showBudgetDialog = false }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 2. SUPPLEMENT MANAGEMENT & EVIDENCE GUIDE (Section 26)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplementsScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    val today = remember { DateUtils.todayIso() }
    var showAddDialog by remember { mutableStateOf(false) }

    val evidenceGuide = listOf(
        Triple("Creatine Monohydrate", "Strong Evidence", "3–5g/day for healthy adults. Supports strength & lean mass retention. Affordable."),
        Triple("Whey Concentrate / Isolate", "Optional Convenience", "Just powdered milk protein. Use ONLY if household food leaves a persistent gap."),
        Triple("Vitamin D3", "Individual / Medical", "Test blood levels & follow clinician dosing; common in indoor corporate workers."),
        Triple("Omega-3 / Multivitamin", "Conditional", "Only if fatty fish or micronutrients are consistently missing from whole food."),
        Triple("Electrolytes / Pre-Workout", "Situational / Optional", "Pinch of salt + water or plain coffee replaces expensive blends for most lifters."),
        Triple("BCAAs", "Usually Unnecessary", "Redundant when hitting daily protein from eggs, soya, dairy, dal, or chicken."),
        Triple("Mass Gainers", "Poor Fit", "Overpriced sugar + maltodextrin calories; counter-productive during fat loss."),
        Triple("Fat Burners", "Avoid", "Overhyped stimulants with safety risks and negligible real fat-loss benefit.")
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Supplements & Evidence") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = { showAddDialog = true }) { Text("+ Add", color = beast.lime) }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("YOUR SUPPLEMENT INVENTORY", style = MaterialTheme.typography.labelSmall, color = beast.lime) }
            items(state.supplements, key = { it.id }) { s ->
                val takenToday = state.supplementLogs.any { it.localDate == today && it.supplementId == s.id }
                BeastCard(accentBorder = if (s.isActive) beast.lime.copy(alpha = 0.45f) else null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${s.doseText} • ${s.remainingServings}/${s.totalServings} servings left • ₹${s.priceInr.roundToInt()}", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            Text(s.notes, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.logSupplementTaken(s, today) },
                            enabled = !takenToday,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (takenToday) "Taken Today ✓" else "Log Dose Today")
                        }
                        OutlinedButton(onClick = { viewModel.saveSupplement(s.copy(isActive = !s.isActive)) }) {
                            Text(if (s.isActive) "Active" else "Inactive")
                        }
                    }
                }
            }

            item { Text("NO-HYPE EVIDENCE GUIDE", style = MaterialTheme.typography.labelSmall, color = beast.gold) }
            items(evidenceGuide) { (name, tier, desc) ->
                BeastCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        BeastBadge(tier, if (tier == "Avoid" || tier == "Poor Fit") beast.warning else beast.gold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var dose by remember { mutableStateOf("1 scoop / 5g") }
        var price by remember { mutableStateOf("0") }
        var servings by remember { mutableStateOf("60") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Supplement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = dose, onValueChange = { dose = it }, label = { Text("Dose & Timing") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = servings, onValueChange = { servings = it }, label = { Text("Servings") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        val srv = servings.toIntOrNull() ?: 30
                        viewModel.saveSupplement(
                            SupplementEntity(
                                name = name.trim(),
                                doseText = dose.trim(),
                                purchaseDate = today,
                                priceInr = price.toDoubleOrNull() ?: 0.0,
                                totalServings = srv,
                                remainingServings = srv,
                                isActive = true
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 3. GROCERIES, KITCHEN APPLIANCES & MEAL PREP (Section 17)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceriesAndPrepScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    var showAddGrocery by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Groceries & Kitchen Prep") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = { showAddGrocery = true }) { Text("+ Item", color = beast.lime) }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.45f)) {
                    Text("WEEKLY MEAL PREP CADENCE & FOOD SAFETY", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Sunday Prep (45 min): Pressure-cook chana/dal, portion dry soya chunks, wash lunch boxes, check egg & curd stock.\n" +
                            "• Nightly (10 min at 9 PM): Lay out gym clothes, pack tomorrow's office tiffin + roasted chana snack.\n" +
                            "• Wednesday Replenish: Refresh boiled chana/soya & restock eggs/bananas.\n" +
                            "• Safety: Cool rice quickly before refrigerating (consume within 24–48h); keep boiled eggs chilled (2–3 days); reheat office boxes steaming hot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }

            item { Text("GROCERY STOCK & SHOPPING LIST", style = MaterialTheme.typography.labelSmall, color = beast.gold) }
            items(state.groceryItems, key = { it.id }) { g ->
                BeastCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(g.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                BeastBadge(g.availability, if (g.availability == "FAMILY") beast.lime else beast.gold)
                            }
                            Text("${g.quantityText} • Est ₹${g.estimatedCostInr.roundToInt()}", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Row {
                            FilterChip(
                                selected = g.onShoppingList,
                                onClick = { viewModel.upsertGroceryItem(g.copy(onShoppingList = !g.onShoppingList)) },
                                label = { Text(if (g.onShoppingList) "To Buy" else "In Stock") }
                            )
                        }
                    }
                }
            }

            item { Text("OWNED KITCHEN APPLIANCES (ZERO DUPLICATES)", style = MaterialTheme.typography.labelSmall, color = beast.hydration) }
            items(state.kitchenAppliances, key = { it.name }) { app ->
                BeastCard(onClick = { viewModel.toggleApplianceOwned(app) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(app.usageTip, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Checkbox(checked = app.isOwned, onCheckedChange = { viewModel.toggleApplianceOwned(app) })
                    }
                }
            }
        }
    }

    if (showAddGrocery) {
        var name by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("1 kg") }
        var cost by remember { mutableStateOf("100") }
        AlertDialog(
            onDismissRequest = { showAddGrocery = false },
            title = { Text("Add Grocery Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item Name") }, singleLine = true)
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Quantity") }, singleLine = true)
                    OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Est Cost ₹") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.upsertGroceryItem(
                            GroceryItemEntity(
                                name = name.trim(),
                                category = "Groceries",
                                quantityText = qty.trim(),
                                estimatedCostInr = cost.toDoubleOrNull() ?: 0.0,
                                availability = "PERSONAL",
                                inStock = false,
                                onShoppingList = true
                            )
                        )
                        showAddGrocery = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddGrocery = false }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 4. CORPORATE LIFESTYLE SCHEDULE PLANNER (Section 27)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorporateScheduleScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onExportIcs: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    var showAddBlock by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Corporate Schedule") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = onExportIcs) { Text("Export .ICS", color = beast.hydration) }
                    TextButton(onClick = { showAddBlock = true }) { Text("+ Block", color = beast.lime) }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                BeastCard(accentBorder = beast.recovery.copy(alpha = 0.45f)) {
                    Text("PROTECT SLEEP & MORNING TRAINING", style = MaterialTheme.typography.labelSmall, color = beast.recovery)
                    Text(
                        "Default 5:30 AM wake → 6–7 AM gym (10m travel assumed) → 8 AM office leave → 8:30 PM return → 10 PM lights out. Export .ICS to sync recurring alerts into Google Calendar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }
            item {
                val activeCount = state.reminderConfigs.count { it.enabled }
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.4f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("NATIVE WORKMANAGER ALERTS", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            Text(
                                if (state.settings.remindersEnabled) "$activeCount / ${state.reminderConfigs.size} local reminders active"
                                else "Master reminders paused (toggle to enable)",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                        }
                        Switch(
                            checked = state.settings.remindersEnabled,
                            onCheckedChange = { viewModel.setMasterRemindersEnabled(it) }
                        )
                    }
                }
            }
            items(state.scheduleBlocks, key = { it.id }) { block ->
                BeastCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(block.timeLabel, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = beast.lime)
                                BeastBadge(block.category, beast.gold)
                            }
                            Text(block.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (block.notes.isNotBlank()) {
                                Text(block.notes, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteScheduleBlock(block) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = beast.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddBlock) {
        var time by remember { mutableStateOf("06:30 PM") }
        var title by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Fuel") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBlock = false },
            title = { Text("Add Schedule Block") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time (e.g. 07:30 PM)") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Block Title") }, singleLine = true)
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        viewModel.saveScheduleBlock(
                            ScheduleBlockEntity(
                                timeLabel = time.trim(),
                                title = title.trim(),
                                category = cat.trim(),
                                durationMin = 20,
                                notes = notes.trim(),
                                sortOrder = state.scheduleBlocks.size + 1
                            )
                        )
                        showAddBlock = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddBlock = false }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 5. START HERE ACTION PLAN & TEN GOLDEN RULES (Sections 38 & 39)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPlanScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    val goldenRules = listOf(
        "1. Consistency matters more than perfection.",
        "2. Protect essential expenses before fitness purchases.",
        "3. Prioritize adequate sleep.",
        "4. Use household protein before expensive supplements.",
        "5. Train with correct technique.",
        "6. Progress gradually.",
        "7. Avoid crash diets and dangerous shortcuts.",
        "8. Track trends rather than daily fluctuations.",
        "9. Resume after missed days.",
        "10. Build a lifestyle sustainable for years."
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Start Here & Golden Rules") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BeastCard(accentBorder = beast.gold) {
                    Text("THE TEN GOLDEN RULES", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    Spacer(Modifier.height(6.dp))
                    goldenRules.forEach { rule ->
                        Text(rule, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }

            listOf(
                "NEXT_24H" to "NEXT 24 HOURS — IMMEDIATE LAUNCH",
                "WEEK_1" to "7-DAY CHALLENGE",
                "DAY_30" to "30-DAY FOUNDATION"
            ).forEach { (phaseKey, header) ->
                val tasks = state.actionPlanTasks.filter { it.phaseKey == phaseKey }
                item { Text(header, style = MaterialTheme.typography.labelSmall, color = beast.lime) }
                items(tasks, key = { it.id }) { t ->
                    BeastCard(onClick = { viewModel.toggleActionPlanTask(t) }) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = t.isCompleted, onCheckedChange = { viewModel.toggleActionPlanTask(t) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(t.detail, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
