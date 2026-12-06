package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.DateUtils
import com.example.data.db.JournalEntryEntity
import com.example.data.db.VisionBoardItemEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastEmptyState
import com.example.ui.components.BeastSectionHeader
import com.example.ui.theme.LocalBeastColors
import java.io.File

@Composable
fun VisionBoardScreen(
    state: BeastAppState,
    viewModel: BeastViewModel
) {
    val beast = LocalBeastColors.current
    val dayNum = remember(state.profile.transformationStartDate) {
        DateUtils.transformationDayNumber(state.profile.transformationStartDate)
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingPhotoTitle by remember { mutableStateOf("Physique & Vision Inspiration") }

    // Zero-permission Android Photo Picker (Google Play compliant!)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.addVisionBoardPhoto(uri, pendingPhotoTitle)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("vision_board_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BeastSectionHeader(
                title = "Personal Vision Board",
                subtitle = "100% private local storage — never uploaded to AI or cloud",
                actionLabel = "+ Add",
                onAction = { showAddDialog = true }
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_vision_photo_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Image")
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_vision_letter_button")
                ) {
                    Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Goal / Letter")
                }
            }
        }

        if (state.visionBoardItems.isEmpty()) {
            item {
                BeastEmptyState(
                    icon = Icons.Default.AutoAwesome,
                    title = "Build Your Private Vision Board",
                    description = "Save your personal 'Why I Transform', athletic goals, favorite quotes, private reference images, and Letters to Your Future Self (revisitable on Day 30, 90, 180, 365 & 730).",
                    actionLabel = "Write Your First Goal or Letter",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(state.visionBoardItems, key = { it.id }) { item ->
                val isLockedLetter = item.itemType == "LETTER" && item.targetUnlockDay > dayNum
                BeastCard(accentBorder = if (item.itemType == "LETTER") beast.gold.copy(alpha = 0.6f) else null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BeastBadge(
                            text = if (item.itemType == "LETTER" && item.targetUnlockDay > 0) "LETTER · DAY ${item.targetUnlockDay}" else item.itemType,
                            color = if (item.itemType == "LETTER") beast.gold else beast.lime
                        )
                        IconButton(onClick = { viewModel.deleteVisionBoardItem(item) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete item", tint = beast.textMuted)
                        }
                    }
                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (!item.imagePath.isNullOrBlank() && File(item.imagePath).exists()) {
                        Spacer(Modifier.height(8.dp))
                        AsyncImage(
                            model = File(item.imagePath),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    if (item.body.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isLockedLetter) {
                                "Sealed Letter to Future Self — unlocks on Day ${item.targetUnlockDay} (currently Day $dayNum)."
                            } else {
                                item.body
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isLockedLetter) beast.gold else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var itemType by remember { mutableStateOf("WHY") }
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var unlockDay by remember { mutableIntStateOf(30) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add to Vision Board") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("WHY", "GOAL", "QUOTE", "LETTER").forEach { t ->
                            FilterChip(selected = itemType == t, onClick = { itemType = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(if (itemType == "LETTER") "Message to your future self..." else "Details / Quote") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (itemType == "LETTER") {
                        Text("Revisit Milestone Day:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(30, 90, 180, 365, 730).forEach { d ->
                                FilterChip(selected = unlockDay == d, onClick = { unlockDay = d }, label = { Text("D$d") })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        viewModel.saveVisionBoardItem(
                            VisionBoardItemEntity(
                                itemType = itemType,
                                title = title.trim(),
                                body = body.trim(),
                                targetUnlockDay = if (itemType == "LETTER") unlockDay else 0
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun FutureSelfJournalScreen(
    state: BeastAppState,
    viewModel: BeastViewModel
) {
    val beast = LocalBeastColors.current
    val today = remember { DateUtils.todayIso() }
    var searchQuery by remember { mutableStateOf("") }
    var showComposer by remember { mutableStateOf(false) }

    val filtered = remember(state.journalEntries, searchQuery) {
        if (searchQuery.isBlank()) state.journalEntries
        else state.journalEntries.filter { e ->
            e.wentWell.contains(searchQuery, ignoreCase = true) ||
                e.challengedMe.contains(searchQuery, ignoreCase = true) ||
                e.learned.contains(searchQuery, ignoreCase = true) ||
                e.improveTomorrow.contains(searchQuery, ignoreCase = true) ||
                e.localDate.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("future_self_journal_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BeastSectionHeader(
                title = "Future-Self Journal",
                subtitle = "Strictly private local reflection — never sent to AI",
                actionLabel = "+ Entry",
                onAction = { showComposer = true }
            )
        }

        if (state.settings.privacyHideJournal) {
            item {
                BeastCard(accentBorder = beast.gold) {
                    Text("Journal Privacy Mode is Active", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Entries are masked right now. Disable 'Hide Private Journal' in Settings to read your entries.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }
        } else {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search journal history...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filtered.isEmpty()) {
                item {
                    BeastEmptyState(
                        icon = Icons.Default.MenuBook,
                        title = "Start Your Private Reflection",
                        description = "Record daily or weekly wins, challenges, mood, energy, motivation & stress.",
                        actionLabel = "Write Today's Reflection",
                        onAction = { showComposer = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    BeastCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                BeastBadge(entry.entryType, if (entry.entryType == "WEEKLY") beast.gold else beast.lime)
                                Text(entry.localDate, style = MaterialTheme.typography.labelMedium, color = beast.textMuted)
                            }
                            IconButton(onClick = { viewModel.deleteJournalEntry(entry) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete journal entry", tint = beast.textMuted)
                            }
                        }
                        Text(
                            "Mood ${entry.mood}/5 · Energy ${entry.energy}/5 · Motivation ${entry.motivation}/5 · Stress ${entry.stress}/5",
                            style = MaterialTheme.typography.labelSmall,
                            color = beast.gold
                        )
                        Spacer(Modifier.height(6.dp))
                        if (entry.wentWell.isNotBlank()) Text("Win: ${entry.wentWell}", style = MaterialTheme.typography.bodySmall)
                        if (entry.challengedMe.isNotBlank()) Text("Challenge: ${entry.challengedMe}", style = MaterialTheme.typography.bodySmall)
                        if (entry.learned.isNotBlank()) Text("Learned: ${entry.learned}", style = MaterialTheme.typography.bodySmall)
                        if (entry.improveTomorrow.isNotBlank()) Text("Next Focus: ${entry.improveTomorrow}", style = MaterialTheme.typography.bodySmall, color = beast.lime)
                    }
                }
            }
        }
    }

    if (showComposer) {
        var entryType by remember { mutableStateOf("DAILY") }
        var q1 by remember { mutableStateOf("") }
        var q2 by remember { mutableStateOf("") }
        var q3 by remember { mutableStateOf("") }
        var q4 by remember { mutableStateOf("") }
        var mood by remember { mutableFloatStateOf(4f) }
        var energy by remember { mutableFloatStateOf(4f) }
        var motivation by remember { mutableFloatStateOf(4f) }
        var stress by remember { mutableFloatStateOf(2f) }

        AlertDialog(
            onDismissRequest = { showComposer = false },
            title = { Text("New Journal Reflection") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = entryType == "DAILY", onClick = { entryType = "DAILY" }, label = { Text("Daily") })
                        FilterChip(selected = entryType == "WEEKLY", onClick = { entryType = "WEEKLY" }, label = { Text("Weekly") })
                    }
                    OutlinedTextField(
                        value = q1,
                        onValueChange = { q1 = it },
                        label = { Text(if (entryType == "DAILY") "What went well today?" else "Biggest win this week?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = q2,
                        onValueChange = { q2 = it },
                        label = { Text(if (entryType == "DAILY") "What challenged me?" else "Biggest obstacle this week?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = q3,
                        onValueChange = { q3 = it },
                        label = { Text(if (entryType == "DAILY") "What did I learn?" else "What deserves repeating?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = q4,
                        onValueChange = { q4 = it },
                        label = { Text(if (entryType == "DAILY") "What will I improve tomorrow?" else "One priority for next week?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Mood ${mood.toInt()} · Energy ${energy.toInt()} · Motivation ${motivation.toInt()} · Stress ${stress.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(value = mood, onValueChange = { mood = it }, valueRange = 1f..5f, steps = 3)
                    Slider(value = energy, onValueChange = { energy = it }, valueRange = 1f..5f, steps = 3)
                    Slider(value = motivation, onValueChange = { motivation = it }, valueRange = 1f..5f, steps = 3)
                    Slider(value = stress, onValueChange = { stress = it }, valueRange = 1f..5f, steps = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveJournalEntry(
                        JournalEntryEntity(
                            localDate = today,
                            entryType = entryType,
                            wentWell = q1.trim(),
                            challengedMe = q2.trim(),
                            learned = q3.trim(),
                            improveTomorrow = q4.trim(),
                            mood = mood.toInt(),
                            energy = energy.toInt(),
                            motivation = motivation.toInt(),
                            stress = stress.toInt()
                        )
                    )
                    showComposer = false
                }) { Text("Save Private Entry") }
            },
            dismissButton = {
                TextButton(onClick = { showComposer = false }) { Text("Cancel") }
            }
        )
    }
}
