package com.example.ui.scanner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BeastCalculations
import com.example.core.FuelScannerIntelligence
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.nutrition.BarcodeProductLookupService
import com.example.ui.theme.LocalBeastColors

/**
 * Unified Phase 6.2 Fuel Scanner action strip.
 * Keeps live rear-camera capture strictly separated from explicit Gallery selection.
 */
@Composable
fun FuelScannerActionStrip(
    isBusy: Boolean,
    onCaptureMealPhoto: () -> Unit,
    onScanBarcode: () -> Unit,
    onScanNutritionLabel: () -> Unit,
    onSelectFromGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalBeastColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "FUEL SCANNER — LIVE CAMERA & GALLERY",
            style = MaterialTheme.typography.labelSmall,
            color = colors.gold,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCaptureMealPhoto,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("fuel_action_capture_meal_photo"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Meal Camera", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            OutlinedButton(
                onClick = onScanBarcode,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("fuel_action_scan_barcode"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Scan Barcode", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onScanNutritionLabel,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("fuel_action_scan_label"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Scan Label", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            OutlinedButton(
                onClick = onSelectFromGallery,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("fuel_action_pick_gallery"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Gallery Image", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

/**
 * Displays barcode validation & product lookup feedback.
 * When UNKNOWN or INVALID, never invents macros; guides user cleanly to Label OCR or Manual Creation.
 */
@Composable
fun BarcodeLookupStatusCard(
    result: BarcodeProductLookupService.ProductLookupResult,
    onScanLabelForBarcode: (String) -> Unit,
    onCreateManuallyForBarcode: (String) -> Unit,
    onRetryScan: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalBeastColors.current
    val borderColor = when (result.source) {
        BarcodeProductLookupService.LookupSource.LOCAL_USER_CACHE,
        BarcodeProductLookupService.LookupSource.OFFLINE_INDIAN_CATALOG,
        BarcodeProductLookupService.LookupSource.OPEN_FOOD_FACTS_API -> colors.lime.copy(alpha = 0.6f)
        BarcodeProductLookupService.LookupSource.UNKNOWN -> colors.gold.copy(alpha = 0.65f)
        BarcodeProductLookupService.LookupSource.INVALID_BARCODE -> colors.warning.copy(alpha = 0.7f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("barcode_lookup_status_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badge = when (result.source) {
                    BarcodeProductLookupService.LookupSource.LOCAL_USER_CACHE -> "LOCAL CACHE MATCH"
                    BarcodeProductLookupService.LookupSource.OFFLINE_INDIAN_CATALOG -> "INDIAN PACK CATALOG"
                    BarcodeProductLookupService.LookupSource.OPEN_FOOD_FACTS_API -> "OPEN FOOD FACTS (ODbL)"
                    BarcodeProductLookupService.LookupSource.UNKNOWN -> "UNKNOWN BARCODE"
                    BarcodeProductLookupService.LookupSource.INVALID_BARCODE -> "INVALID CHECK DIGIT"
                }
                Text(
                    "$badge · ${result.validation.format.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = borderColor,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss barcode status", modifier = Modifier.size(16.dp))
                }
            }

            if (result.normalizedBarcode.isNotBlank()) {
                Text(
                    "Barcode: ${result.normalizedBarcode}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(result.message, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)

            if (result.source == BarcodeProductLookupService.LookupSource.UNKNOWN) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onScanLabelForBarcode(result.normalizedBarcode) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("unknown_barcode_scan_label_btn")
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan Label", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { onCreateManuallyForBarcode(result.normalizedBarcode) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("unknown_barcode_manual_create_btn")
                    ) {
                        Text("Enter Manually", style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else if (result.source == BarcodeProductLookupService.LookupSource.INVALID_BARCODE) {
                OutlinedButton(
                    onClick = onRetryScan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("invalid_barcode_retry_btn")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Barcode Again")
                }
            }
        }
    }
}

/**
 * Full Editable Nutrition Label OCR Review Card.
 * - Preserves blank fields when OCR did not detect a nutrient (never silently assumes 0).
 * - Supports basis switching (`Per 100 g`, `Per 100 ml`, `Per Serving`, `Per Package`) with automatic scaling to per-100g/ml for storage.
 * - Displays kJ -> kcal conversion notice and mandatory allergen safety disclaimer.
 */
@Composable
fun DetailedNutritionLabelReviewCard(
    label: FuelScannerIntelligence.DetailedNutritionLabel,
    prefillBarcode: String = "",
    onSavePackagedFood: (PackagedFoodBarcodeEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalBeastColors.current

    var barcodeText by remember(prefillBarcode, label) { mutableStateOf(prefillBarcode) }
    var productName by remember(label) { mutableStateOf(label.productNameHint) }
    var brandName by remember(label) { mutableStateOf("") }
    var selectedBasis by remember(label) {
        mutableStateOf(
            if (label.basis == FuelScannerIntelligence.LabelBasis.UNKNOWN) {
                FuelScannerIntelligence.LabelBasis.PER_100G
            } else {
                label.basis
            }
        )
    }
    var servingText by remember(label) { mutableStateOf(label.servingSizeAmount?.toString() ?: "100") }
    var kcalText by remember(label) { mutableStateOf(label.energyKcal?.toString() ?: "") }
    var proteinText by remember(label) { mutableStateOf(label.proteinG?.toString() ?: "") }
    var carbsText by remember(label) { mutableStateOf(label.carbsG?.toString() ?: "") }
    var fatText by remember(label) { mutableStateOf(label.totalFatG?.toString() ?: "") }
    var fibreText by remember(label) { mutableStateOf(label.fibreG?.toString() ?: "") }
    var sugarsText by remember(label) { mutableStateOf(label.totalSugarsG?.toString() ?: "") }
    var addedSugarsText by remember(label) { mutableStateOf(label.addedSugarsG?.toString() ?: "") }
    var satFatText by remember(label) { mutableStateOf(label.saturatedFatG?.toString() ?: "") }
    var sodiumText by remember(label) { mutableStateOf(label.sodiumMg?.toString() ?: "") }
    var ingredientsText by remember(label) { mutableStateOf(label.ingredientsText) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardBg,
        border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detailed_ocr_review_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "NUTRITION LABEL REVIEW (VERIFY PACK)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.gold,
                        fontWeight = FontWeight.Bold
                    )
                    if (label.energyConvertedFromKj) {
                        Text(
                            "Energy converted automatically from ${label.energyKj} kJ → ${label.energyKcal} kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.lime
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close label review", modifier = Modifier.size(18.dp))
                }
            }

            Text(label.summary, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)

            // Mandatory Allergen Safety Honesty Notice
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.cardElevated,
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f))
            ) {
                Text(
                    label.allergenSafetyDisclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.warning,
                    modifier = Modifier.padding(8.dp)
                )
            }

            // Basis selector chips
            Text("Values entered below are:", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    FuelScannerIntelligence.LabelBasis.PER_100G,
                    FuelScannerIntelligence.LabelBasis.PER_100ML,
                    FuelScannerIntelligence.LabelBasis.PER_SERVING,
                    FuelScannerIntelligence.LabelBasis.PER_PACKAGE
                ).forEach { basisOpt ->
                    FilterChip(
                        selected = selectedBasis == basisOpt,
                        onClick = { selectedBasis = basisOpt },
                        label = { Text(basisOpt.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            OutlinedTextField(
                value = productName,
                onValueChange = { productName = it },
                label = { Text("Product Name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ocr_product_name_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = brandName,
                    onValueChange = { brandName = it },
                    label = { Text("Brand (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = barcodeText,
                    onValueChange = { barcodeText = it.filter { c -> c.isDigit() }.take(18) },
                    label = { Text("Barcode (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = servingText,
                    onValueChange = { servingText = it },
                    label = { Text("Serving (${label.servingUnit})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = kcalText,
                    onValueChange = { kcalText = it; validationError = null },
                    label = { Text("Calories (kcal) *") },
                    placeholder = { Text("Missing") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ocr_kcal_input")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = proteinText,
                    onValueChange = { proteinText = it },
                    label = { Text("Protein (g)") },
                    placeholder = { Text("Missing") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = carbsText,
                    onValueChange = { carbsText = it },
                    label = { Text("Carbs (g)") },
                    placeholder = { Text("Missing") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = fatText,
                    onValueChange = { fatText = it },
                    label = { Text("Fat (g)") },
                    placeholder = { Text("Missing") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fibreText,
                    onValueChange = { fibreText = it },
                    label = { Text("Fibre (g)") },
                    placeholder = { Text("—") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = sugarsText,
                    onValueChange = { sugarsText = it },
                    label = { Text("Sugars (g)") },
                    placeholder = { Text("—") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = sodiumText,
                    onValueChange = { sodiumText = it },
                    label = { Text("Sodium (mg)") },
                    placeholder = { Text("—") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            if (addedSugarsText.isNotBlank() || satFatText.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = addedSugarsText,
                        onValueChange = { addedSugarsText = it },
                        label = { Text("Added Sugars (g)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = satFatText,
                        onValueChange = { satFatText = it },
                        label = { Text("Sat. Fat (g)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = ingredientsText,
                onValueChange = { ingredientsText = it },
                label = { Text("Ingredients & Allergen Notes") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            validationError?.let { err ->
                Text(err, style = MaterialTheme.typography.labelSmall, color = colors.warning)
            }

            Button(
                onClick = {
                    val kcalRaw = kcalText.toDoubleOrNull()
                    if (productName.isBlank() || kcalRaw == null || kcalRaw < 0.0) {
                        validationError = "Please enter a valid Product Name and Calories from the pack before saving."
                        return@Button
                    }
                    val serving = servingText.toDoubleOrNull()?.coerceIn(1.0, 2000.0) ?: 100.0
                    val scale = if (selectedBasis == FuelScannerIntelligence.LabelBasis.PER_SERVING ||
                        selectedBasis == FuelScannerIntelligence.LabelBasis.PER_PACKAGE
                    ) {
                        100.0 / serving
                    } else {
                        1.0
                    }
                    val code = barcodeText.trim().ifBlank { "ocr_${System.currentTimeMillis()}" }
                    val extraNotes = buildList {
                        if (ingredientsText.isNotBlank()) add(ingredientsText.trim())
                        sugarsText.toDoubleOrNull()?.let { add("Sugars: ${it}g (${selectedBasis.label})") }
                        addedSugarsText.toDoubleOrNull()?.let { add("Added Sugars: ${it}g") }
                        satFatText.toDoubleOrNull()?.let { add("Sat Fat: ${it}g") }
                        sodiumText.toDoubleOrNull()?.let { add("Sodium: ${it}mg") }
                    }.joinToString(" | ").take(320)

                    onSavePackagedFood(
                        PackagedFoodBarcodeEntity(
                            barcode = code,
                            productName = productName.trim().take(100),
                            brand = brandName.trim().take(60),
                            servingSizeG = BeastCalculations.round1(serving),
                            kcalPer100g = BeastCalculations.round1((kcalRaw * scale).coerceIn(0.0, 1200.0)),
                            proteinPer100g = BeastCalculations.round1(((proteinText.toDoubleOrNull() ?: 0.0) * scale).coerceIn(0.0, 100.0)),
                            carbsPer100g = BeastCalculations.round1(((carbsText.toDoubleOrNull() ?: 0.0) * scale).coerceIn(0.0, 100.0)),
                            fatPer100g = BeastCalculations.round1(((fatText.toDoubleOrNull() ?: 0.0) * scale).coerceIn(0.0, 100.0)),
                            fibrePer100g = BeastCalculations.round1(((fibreText.toDoubleOrNull() ?: 0.0) * scale).coerceIn(0.0, 100.0)),
                            ingredientsText = extraNotes,
                            sourceLabel = "Nutrition Label OCR (${selectedBasis.label})"
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ocr_save_and_preview_btn")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Locally & Preview Meal")
            }
        }
    }
}
