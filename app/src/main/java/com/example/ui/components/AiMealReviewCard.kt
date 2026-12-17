package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AiNutritionEngine
import com.example.ui.theme.LocalBeastColors
import kotlin.math.roundToInt

/**
 * Ascension 3.0 Meal Preview & Confirmation Card.
 * Displays parsed items, grams/ml, source badge, uncertainty range, dietary/allergy warnings,
 * clarification chips, portion controls, and explicit confirmation before saving to Room.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMealReviewCard(
    review: AiNutritionEngine.ParsedMealReview,
    statusMessage: String,
    edSafetyActive: Boolean = false,
    onToggleItem: (String) -> Unit,
    onScaleItemGrams: (String, Double) -> Unit,
    onApplyClarification: (String, AiNutritionEngine.ClarificationOption) -> Unit,
    onConfirmSave: (saveAsComboName: String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onEditItemMacros: ((itemId: String, kcal: Double, proteinG: Double, grams: Double) -> Unit)? = null
) {
    val colors = LocalBeastColors.current
    var saveComboChecked by remember(review.originalInput) { mutableStateOf(false) }
    var comboName by remember(review.originalInput) { mutableStateOf("${review.mealCategory} Combo") }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_meal_review_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardElevated),
        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MEAL PREVIEW · ${review.mealCategory.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.gold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = review.repeatSourceLabel ?: review.originalInput.take(64),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ai_meal_review_dismiss")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss meal preview")
                }
            }

            if (statusMessage.isNotBlank()) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }

            if (!edSafetyActive && review.selectedItems.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardBg,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("TOTAL ESTIMATE", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            Text(
                                "${review.totalKcal.roundToInt()} kcal",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.gold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "P ${review.totalProteinG}g · C ${review.totalCarbsG}g · F ${review.totalFatG}g",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.lime,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Fibre ${review.totalFibreG}g · ${review.overallSource.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                    }
                }
            }

            review.items.forEach { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (item.isSelected) colors.cardBg else colors.cardBg.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        if (item.warnings.isNotEmpty()) colors.warning.copy(alpha = 0.7f) else colors.border
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.isSelected,
                                onCheckedChange = { onToggleItem(item.itemId) },
                                modifier = Modifier.testTag("meal_item_toggle_${item.itemId}")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.foodName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = buildString {
                                        append("${item.gramsEquivalent.roundToInt()} g")
                                        if (item.isRaw) append(" (Raw/Dry)")
                                        append(" · ${item.dataSource.label}")
                                        if (item.preparationNote.isNotBlank()) append(" · ${item.preparationNote}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                            if (!edSafetyActive) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "${item.kcal.roundToInt()} kcal",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.gold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        if (item.kcalMin != item.kcalMax) "${item.kcalMin}–${item.kcalMax} · ${item.proteinG}g P"
                                        else "${item.proteinG}g P",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.lime
                                    )
                                }
                            }
                        }

                        var editingMacros by remember(item.itemId) {
                            mutableStateOf(item.dataSource == AiNutritionEngine.NutritionDataSource.UNKNOWN_NEEDS_INPUT)
                        }
                        var editKcal by remember(item.itemId, item.kcal) {
                            mutableStateOf(if (item.kcal > 0.0) item.kcal.roundToInt().toString() else "")
                        }
                        var editProt by remember(item.itemId, item.proteinG) {
                            mutableStateOf(if (item.proteinG > 0.0) item.proteinG.toString() else "")
                        }
                        var editGrams by remember(item.itemId, item.gramsEquivalent) {
                            mutableStateOf(item.gramsEquivalent.roundToInt().toString())
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Portion:", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            listOf(-25.0 to "-25g", +25.0 to "+25g").forEach { (delta, label) ->
                                OutlinedButton(
                                    onClick = { onScaleItemGrams(item.itemId, (item.gramsEquivalent + delta).coerceAtLeast(10.0)) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            listOf(0.5 to "½×", 1.5 to "1.5×").forEach { (mult, label) ->
                                OutlinedButton(
                                    onClick = { onScaleItemGrams(item.itemId, (item.gramsEquivalent * mult).coerceAtLeast(10.0)) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (onEditItemMacros != null) {
                                TextButton(
                                    onClick = { editingMacros = !editingMacros },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(30.dp)
                                        .testTag("meal_item_edit_${item.itemId}")
                                ) {
                                    Text(if (editingMacros) "Hide" else "Edit", style = MaterialTheme.typography.labelSmall, color = colors.gold)
                                }
                            }
                        }

                        if (editingMacros && onEditItemMacros != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = editGrams,
                                    onValueChange = { editGrams = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("g", style = MaterialTheme.typography.labelSmall) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editKcal,
                                    onValueChange = { editKcal = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("kcal", style = MaterialTheme.typography.labelSmall) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editProt,
                                    onValueChange = { editProt = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text("P (g)", style = MaterialTheme.typography.labelSmall) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val k = editKcal.toDoubleOrNull() ?: item.kcal
                                        val p = editProt.toDoubleOrNull() ?: item.proteinG
                                        val g = editGrams.toDoubleOrNull() ?: item.gramsEquivalent
                                        onEditItemMacros(item.itemId, k, p, g)
                                        editingMacros = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("meal_item_apply_edit_${item.itemId}")
                                ) {
                                    Text("Set", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        item.warnings.forEach { warn ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = "Dietary or estimation warning",
                                    tint = colors.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(text = warn, style = MaterialTheme.typography.labelSmall, color = colors.warning)
                            }
                        }

                        item.clarification?.let { clar ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = clar.question,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.gold,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    clar.options.forEach { opt ->
                                        AssistChip(
                                            onClick = { onApplyClarification(item.itemId, opt) },
                                            label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (review.sideWaterMl > 0) {
                Text(
                    text = "+ ${review.sideWaterMl} ml water will also be logged to Hydration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.hydration,
                    fontWeight = FontWeight.SemiBold
                )
            }

            review.notes.forEach { note ->
                Text(text = "• $note", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            }

            if (review.selectedItems.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = saveComboChecked,
                        onCheckedChange = { saveComboChecked = it },
                        modifier = Modifier.testTag("ai_meal_save_combo_checkbox")
                    )
                    Text("Save as 1-tap reusable meal combo", style = MaterialTheme.typography.bodySmall)
                }
                if (saveComboChecked) {
                    OutlinedTextField(
                        value = comboName,
                        onValueChange = { comboName = it },
                        label = { Text("Combo name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_meal_combo_name_input")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onConfirmSave(if (saveComboChecked) comboName else null) },
                    enabled = review.selectedItems.isNotEmpty() || review.sideWaterMl > 0,
                    modifier = Modifier
                        .weight(1.6f)
                        .testTag("ai_meal_confirm_save_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Confirm & Log")
                }
            }
        }
    }
}
