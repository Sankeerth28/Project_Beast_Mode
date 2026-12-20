package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.CoachUiState
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.theme.LocalBeastColors

/**
 * Dual-mode BEAST COACH (Section 28):
 * - Offline Deterministic Rule-Based Coach (always functional, zero API calls).
 * - Optional Gemini AI Coach via Firebase AI Logic with explicit consent toggle and live streaming.
 */
@Composable
fun CoachScreen(
    state: BeastAppState,
    viewModel: BeastViewModel
) {
    val beast = LocalBeastColors.current
    val coachUiState by viewModel.coachUiState.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }
    var useGeminiMode by remember(state.settings.aiCoachEnabled) {
        mutableStateOf(state.settings.aiCoachEnabled && state.settings.aiConsentGranted)
    }
    var shareHealth by remember(useGeminiMode, state.settings.aiShareSummaryLogs) { mutableStateOf(false) }
    fun submitQuestion(text: String) {
        viewModel.askCoach(text, useGeminiMode, shareHealth)
        shareHealth = false
    }
    var showConsentDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    LaunchedEffect(state.coachMessages.size, coachUiState) {
        if (state.coachMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.coachMessages.size - 1)
        }
    }

    val quickPrompts = listOf(
        "How much remaining protein do I need today?",
        "How is my progress so far?",
        "Should I increase weights next session?",
        "Am I hitting a plateau?",
        "Should I reduce training volume?",
        "Suggest a cheaper Indian household diet",
        "Do I actually need whey protein?",
        "I missed a workout—what should I do?",
        "Review my last seven days",
        "What is my plan for next week?",
        "Audit my monthly spending",
        "What is my biggest weakness right now?"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Header & Engine Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("BEAST COACH", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                Text(
                    if (useGeminiMode) "Gemini AI (Optional)" else "Offline Rule-Based Coach",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .semantics { heading() }
                        .testTag("coach_heading")
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = useGeminiMode,
                    onClick = {
                        if (!useGeminiMode) {
                            if (state.settings.aiCoachEnabled && state.settings.aiConsentGranted) {
                                useGeminiMode = true
                            } else {
                                showConsentDialog = true
                            }
                        } else {
                            viewModel.setCoachConsent(false)
                            useGeminiMode = false
                        }
                    },
                    label = { Text(if (useGeminiMode) "Turn off AI Coach" else "Enable AI") },
                    leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("coach_ai_toggle_chip")
                )
                IconButton(onClick = { viewModel.clearCoachHistory() }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Chat", tint = beast.textMuted)
                }
            }
        }

        if (useGeminiMode) {
            if (state.settings.aiShareSummaryLogs) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = shareHealth, onCheckedChange = { shareHealth = it })
                    Text("For this question, include weight, waist, sleep, diet, allergies, Guardian alerts and any permitted wellness summary.", style = MaterialTheme.typography.bodySmall)
                }
            }
            val usedToday = viewModel.aiRequestsUsedToday(state.settings)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                BeastBadge("Quota: $usedToday/${state.settings.aiDailyCap} today", beast.hydration)
                Text("5s cooldown • No photos sent • Never auto-edits targets", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
            }
        }

        Spacer(Modifier.height(6.dp))

        // Quick Questions Strip (All 12 from Section 28)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickPrompts) { prompt ->
                AssistChip(
                    onClick = { submitQuestion(prompt) },
                    label = { Text(prompt, maxLines = 1) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Messages Area
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (state.coachMessages.isEmpty()) {
                item {
                    BeastCard(accentBorder = beast.lime.copy(alpha = 0.4f)) {
                        Text("Evidence-Based • Household First • Zero Shame", style = MaterialTheme.typography.titleSmall, color = beast.lime)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tap any quick question above or type your own. Offline Coach uses your real logged data with zero network calls. Optional Gemini AI streams personalized answers via Firebase AI Logic without needing any API key.",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    }
                }
            }

            items(state.coachMessages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (isUser) MaterialTheme.colorScheme.primaryContainer else beast.cardBg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.widthIn(max = 320.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!isUser) {
                                BeastBadge(
                                    if (msg.engine == "GEMINI_AI") "GEMINI AI" else "OFFLINE COACH",
                                    if (msg.engine == "GEMINI_AI") beast.hydration else beast.lime
                                )
                            }
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Live Streaming / Loading / Transparent Error State
            when (val ui = coachUiState) {
                is CoachUiState.Loading -> item {
                    BeastCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = beast.hydration)
                            Text("Beast Coach (Gemini) is analyzing...", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                    }
                }
                is CoachUiState.Streaming -> item {
                    BeastCard(accentBorder = beast.hydration) {
                        BeastBadge("GEMINI AI • STREAMING", beast.hydration)
                        Spacer(Modifier.height(6.dp))
                        Text(ui.partialText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is CoachUiState.Error -> item {
                    BeastCard(accentBorder = beast.warning) {
                        Text("AI Connection Issue", style = MaterialTheme.typography.titleSmall, color = beast.warning)
                        Spacer(Modifier.height(4.dp))
                        Text(ui.message, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = {
                            viewModel.setCoachConsent(false)
                            useGeminiMode = false
                        }) {
                            Text("Switch to Offline Coach", color = beast.lime)
                        }
                    }
                }
                CoachUiState.Idle -> Unit
            }
        }

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 78.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask Beast Coach...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("coach_input_field")
            )
            FilledIconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        submitQuestion(inputText)
                        inputText = ""
                    }
                },
                modifier = Modifier.size(52.dp).testTag("coach_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }

    if (showConsentDialog) {
        var shareLogs by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            title = { Text("Enable Optional Gemini AI Coach?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "• Core tracking & Offline Coach always work without AI.\n" +
                            "• Gemini receives your Coach questions and meal text you choose to analyze with AI.\n" +
                            "• Cost protection: client-side cap of ${state.settings.aiDailyCap} requests/day and 5s cooldown.\n" +
                            "• Progress photos, raw InBody images, and menstrual/reproductive wellness data are NEVER sent automatically (wellness sharing requires a separate opt-in inside Goddess Health Privacy).\n" +
                            "• No automatic background AI calls or automatic target changes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = shareLogs, onCheckedChange = { shareLogs = it })
                        Text("Share nutrition, hydration, steps and training totals when asking Gemini", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.setCoachConsent(true, shareLogs)
                    useGeminiMode = true
                    showConsentDialog = false
                }) { Text("Enable Gemini") }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) { Text("Stay Offline") }
            }
        )
    }
}
