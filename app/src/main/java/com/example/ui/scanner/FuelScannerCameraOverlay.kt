package com.example.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.FuelScannerIntelligence
import com.example.ui.components.EdgeToEdgeFullscreenDialog
import com.example.ui.components.safeBottomBarInsets
import com.example.ui.components.safeFullscreenInsets
import com.example.ui.components.safeTopBarInsets
import com.example.ui.theme.LocalBeastColors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Explicit capture mode for the CameraX Fuel Scanner.
 * Every camera entry point uses live rear-camera capture rather than silently opening the gallery.
 */
enum class FuelCaptureMode(
    val title: String,
    val subtitle: String
) {
    MEAL_PHOTO(
        title = "CAPTURE MEAL PHOTO",
        subtitle = "Frame your plate clearly in good lighting. Photo stays ephemeral in memory."
    ),
    BARCODE(
        title = "SCAN PACKAGED BARCODE",
        subtitle = "Align EAN-13, EAN-8, UPC-A, or UPC-E barcode inside the targeting box."
    ),
    NUTRITION_LABEL(
        title = "SCAN NUTRITION LABEL",
        subtitle = "Keep the Nutrition Facts table & ingredients crisp and straight for on-device OCR."
    )
}

/**
 * Fullscreen native CameraX capture & live ML Kit barcode scanner overlay (Phase 7.1A inset-safe).
 *
 * Layout Architecture (Fixes BUG-71-01 & BUG-71-02):
 * - Uses [EdgeToEdgeFullscreenDialog] (`decorFitsSystemWindows = false` + MATCH_PARENT + SHORT_EDGES)
 *   so Android 14–16 dispatches exact `WindowInsets.safeDrawing` (status bar, display cutout,
 *   gesture/3-button navigation bar) without offsetting or clipping bottom controls.
 * - Camera preview extends edge-to-edge behind translucent scrims while interactive controls sit in a
 *   responsive 3-zone `Column` (Top Safe Bar -> Flexible `weight(1f)` Center Stage -> Fixed Bottom Safe Panel).
 * - Zero hardcoded bottom heights or double-applied insets.
 */
@Composable
fun FuelScannerCameraOverlay(
    mode: FuelCaptureMode,
    onImageConfirmed: (Bitmap) -> Unit,
    onBarcodeDetected: (String) -> Unit,
    onSwitchToManualBarcode: () -> Unit,
    onSelectFromGalleryExplicit: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var cameraUnavailableReason by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var capturedFile by remember { mutableStateOf<File?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var detectedBarcodeBanner by remember { mutableStateOf<String?>(null) }

    val duplicateGuard = remember(mode) { FuelScannerIntelligence.DuplicateScanGuard(cooldownMs = 2500L) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureUseCase by remember { mutableStateOf<ImageCapture?>(null) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestedOnce = true
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        FuelImagePipeline.sweepStaleTempCaptures(context)
        if (!hasCameraPermission && !permissionRequestedOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            FuelImagePipeline.deleteTemporaryCapture(capturedFile)
            analysisExecutor.shutdown()
        }
    }

    fun cleanupAndDismiss() {
        runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        FuelImagePipeline.deleteTemporaryCapture(capturedFile)
        capturedFile = null
        capturedBitmap = null
        onDismiss()
    }

    EdgeToEdgeFullscreenDialog(
        onDismissRequest = { cleanupAndDismiss() },
        dismissOnBackPress = true,
        dismissOnClickOutside = false,
        lightSystemBars = false
    ) {
        BackHandler { cleanupAndDismiss() }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("fuel_scanner_camera_overlay"),
            color = Color.Black
        ) {
            when {
                // 1. Explicit Camera Permission Denied / Explanation State (NEVER silently opens gallery!)
                !hasCameraPermission -> {
                    CameraFallbackStateCard(
                        icon = Icons.Default.NoPhotography,
                        title = "Camera Permission Required",
                        body = "Project Beast Mode uses your rear camera only when you choose to capture a meal photo, scan a barcode, or read a nutrition label. Temporary camera photos are deleted automatically after analysis.",
                        primaryLabel = "Grant Camera Permission",
                        onPrimary = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        showManualBarcode = mode == FuelCaptureMode.BARCODE,
                        onManualBarcode = {
                            cleanupAndDismiss()
                            onSwitchToManualBarcode()
                        },
                        showGalleryOption = mode != FuelCaptureMode.BARCODE,
                        onSelectGallery = {
                            cleanupAndDismiss()
                            onSelectFromGalleryExplicit()
                        },
                        onCancel = { cleanupAndDismiss() }
                    )
                }

                // 2. Explicit Camera Hardware Unavailable State
                cameraUnavailableReason != null -> {
                    CameraFallbackStateCard(
                        icon = Icons.Default.VideocamOff,
                        title = "Camera Unavailable",
                        body = cameraUnavailableReason ?: "Could not initialize the rear camera on this device.",
                        primaryLabel = "Retry Camera",
                        onPrimary = { cameraUnavailableReason = null },
                        showManualBarcode = mode == FuelCaptureMode.BARCODE,
                        onManualBarcode = {
                            cleanupAndDismiss()
                            onSwitchToManualBarcode()
                        },
                        showGalleryOption = mode != FuelCaptureMode.BARCODE,
                        onSelectGallery = {
                            cleanupAndDismiss()
                            onSelectFromGalleryExplicit()
                        },
                        onCancel = { cleanupAndDismiss() }
                    )
                }

                // 3. Capture Review Step (Retake / Confirm / Cancel) for MEAL_PHOTO & NUTRITION_LABEL
                capturedBitmap != null -> {
                    val bmp = capturedBitmap!!
                    FuelCaptureReviewLayout(
                        mode = mode,
                        bitmap = bmp,
                        onRetake = {
                            FuelImagePipeline.deleteTemporaryCapture(capturedFile)
                            capturedFile = null
                            capturedBitmap = null
                        },
                        onConfirm = {
                            FuelImagePipeline.deleteTemporaryCapture(capturedFile)
                            capturedFile = null
                            val confirmed = bmp
                            capturedBitmap = null
                            onImageConfirmed(confirmed)
                        },
                        onCancel = { cleanupAndDismiss() }
                    )
                }

                // 4. Live CameraX Rear Preview + Inset-Safe Responsive Camera Chrome
                else -> {
                    FuelCameraChromeLayout(
                        mode = mode,
                        torchEnabled = torchEnabled,
                        isCapturing = isCapturing,
                        detectedBarcodeBanner = detectedBarcodeBanner,
                        onToggleTorch = {
                            val next = !torchEnabled
                            torchEnabled = next
                            runCatching { boundCamera?.cameraControl?.enableTorch(next) }
                        },
                        onCaptureShutter = {
                            val capture = imageCaptureUseCase ?: return@FuelCameraChromeLayout
                            if (isCapturing) return@FuelCameraChromeLayout
                            isCapturing = true
                            val tempFile = FuelImagePipeline.createTemporaryCaptureFile(context)
                            val outputOpts = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                            capture.takePicture(
                                outputOpts,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        isCapturing = false
                                        val decoded = FuelImagePipeline.decodeOrientedBitmap(tempFile)
                                        if (decoded != null) {
                                            capturedFile = tempFile
                                            capturedBitmap = decoded
                                        } else {
                                            FuelImagePipeline.deleteTemporaryCapture(tempFile)
                                            cameraUnavailableReason = "Captured image could not be decoded. Please retake."
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturing = false
                                        FuelImagePipeline.deleteTemporaryCapture(tempFile)
                                        cameraUnavailableReason = "Capture error: ${exception.localizedMessage ?: "try again"}"
                                    }
                                }
                            )
                        },
                        onManualBarcode = {
                            cleanupAndDismiss()
                            onSwitchToManualBarcode()
                        },
                        onSelectGallery = {
                            cleanupAndDismiss()
                            onSelectFromGalleryExplicit()
                        },
                        onClose = { cleanupAndDismiss() },
                        previewContent = {
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("fuel_camerax_preview_view"),
                                factory = { ctx ->
                                    val previewView = PreviewView(ctx).apply {
                                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                    }

                                    previewView.setOnTouchListener { v, event ->
                                        if (event.action == MotionEvent.ACTION_UP) {
                                            val cam = boundCamera
                                            if (cam != null) {
                                                val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                                                val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                                    .build()
                                                runCatching { cam.cameraControl.startFocusAndMetering(action) }
                                            }
                                            v.performClick()
                                        }
                                        true
                                    }

                                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                    cameraProviderFuture.addListener({
                                        runCatching {
                                            val provider = cameraProviderFuture.get()
                                            val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                                                CameraSelector.DEFAULT_BACK_CAMERA
                                            } else {
                                                CameraSelector.DEFAULT_FRONT_CAMERA
                                            }

                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }

                                            provider.unbindAll()
                                            if (mode == FuelCaptureMode.BARCODE) {
                                                val barcodeOptions = BarcodeScannerOptions.Builder()
                                                    .setBarcodeFormats(
                                                        Barcode.FORMAT_EAN_13,
                                                        Barcode.FORMAT_EAN_8,
                                                        Barcode.FORMAT_UPC_A,
                                                        Barcode.FORMAT_UPC_E,
                                                        Barcode.FORMAT_CODE_128,
                                                        Barcode.FORMAT_ITF
                                                    )
                                                    .build()
                                                val scanner = BarcodeScanning.getClient(barcodeOptions)
                                                val analysis = ImageAnalysis.Builder()
                                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                    .build()
                                                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                                    val mediaImage = extractMediaImageOptIn(imageProxy)
                                                    if (mediaImage == null) {
                                                        imageProxy.close()
                                                        return@setAnalyzer
                                                    }
                                                    val inputImage = InputImage.fromMediaImage(
                                                        mediaImage,
                                                        imageProxy.imageInfo.rotationDegrees
                                                    )
                                                    scanner.process(inputImage)
                                                        .addOnSuccessListener { codes ->
                                                            val candidate = codes.firstOrNull { !it.rawValue.isNullOrBlank() }
                                                            val normalized = candidate?.rawValue?.let {
                                                                FuelScannerIntelligence.normalizeDigits(it)
                                                            }.orEmpty()
                                                            if (normalized.length >= 8 && duplicateGuard.shouldAccept(normalized)) {
                                                                ContextCompat.getMainExecutor(ctx).execute {
                                                                    detectedBarcodeBanner = "Detected $normalized"
                                                                    runCatching { provider.unbindAll() }
                                                                    runCatching { scanner.close() }
                                                                    onBarcodeDetected(normalized)
                                                                }
                                                            }
                                                        }
                                                        .addOnCompleteListener {
                                                            imageProxy.close()
                                                        }
                                                }
                                                boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                                            } else {
                                                val capture = ImageCapture.Builder()
                                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                                    .build()
                                                imageCaptureUseCase = capture
                                                boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                                            }
                                        }.onFailure { err ->
                                            cameraUnavailableReason = "Camera failed to start: ${err.localizedMessage ?: "hardware unavailable"}"
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))

                                    previewView
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

/**
 * Pure inset-aware responsive camera chrome layout (extracted for deterministic Robolectric layout
 * verification across compact phones, tall phones, landscape, gesture nav, 3-button nav, cutouts,
 * and large font scales).
 *
 * Structure:
 * - Background layer: edge-to-edge camera preview (`fillMaxSize()`)
 * - Foreground layer: 3-zone `Column(fillMaxSize())`
 *   1. Safe Top Control Bar (`safeTopBarInsets(safeInsets)`)
 *   2. Flexible Center Stage (`weight(1f)`) with dynamically constrained reticle (never clips bottom bar)
 *   3. Fixed Bottom Action Panel (`safeBottomBarInsets(safeInsets)`) where scrim extends behind nav bar
 *      and all interactive buttons sit 100% strictly above gesture or 3-button navigation bars.
 */
@Composable
internal fun FuelCameraChromeLayout(
    mode: FuelCaptureMode,
    torchEnabled: Boolean,
    isCapturing: Boolean,
    detectedBarcodeBanner: String?,
    onToggleTorch: () -> Unit,
    onCaptureShutter: () -> Unit,
    onManualBarcode: () -> Unit,
    onSelectGallery: () -> Unit,
    onClose: () -> Unit,
    safeInsets: WindowInsets = WindowInsets.safeDrawing,
    previewContent: @Composable BoxScope.() -> Unit
) {
    val colors = LocalBeastColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("fuel_camera_chrome_root")
    ) {
        // Edge-to-edge camera preview background
        previewContent()

        // Responsive 3-zone foreground chrome — guarantees preview & reticle NEVER push bottom controls off-screen
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Safe Top Control Bar (scrim extends behind status bar/cutout; buttons stay inside safe bounds)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xC808090D))
                    .safeTopBarInsets(safeInsets)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("fuel_camera_top_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fuel_camera_close_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close camera", tint = Color.White)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = mode.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.gold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = mode.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleTorch,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fuel_camera_torch_btn")
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = if (torchEnabled) "Disable torch" else "Enable torch",
                        tint = if (torchEnabled) colors.gold else Color.White
                    )
                }
            }

            // 2. Flexible Center Preview & Targeting Reticle Zone (shrinks cleanly on compact/landscape screens)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(safeInsets.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("fuel_camera_center_stage"),
                contentAlignment = Alignment.Center
            ) {
                if (mode == FuelCaptureMode.BARCODE || mode == FuelCaptureMode.NUTRITION_LABEL) {
                    val reticleHeight = if (mode == FuelCaptureMode.BARCODE) {
                        (maxHeight * 0.36f).coerceIn(84.dp, 156.dp)
                    } else {
                        (maxHeight * 0.62f).coerceIn(104.dp, 260.dp)
                    }
                    val reticleWidth = (maxWidth * if (mode == FuelCaptureMode.BARCODE) 0.88f else 0.92f)
                        .coerceAtMost(420.dp)

                    Box(
                        modifier = Modifier
                            .width(reticleWidth)
                            .height(reticleHeight)
                            .border(
                                width = 2.dp,
                                color = if (mode == FuelCaptureMode.BARCODE) colors.lime else colors.gold,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .testTag("fuel_camera_reticle")
                    ) {
                        Text(
                            text = detectedBarcodeBanner ?: if (mode == FuelCaptureMode.BARCODE) {
                                "Align barcode inside frame · Tap to focus"
                            } else {
                                "Align Nutrition Facts table inside frame"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp)
                                .background(Color(0xB808090D), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 3. Fixed Safe Bottom Action Panel (scrim extends behind Android nav bar; controls sit strictly above it)
            Surface(
                color = Color(0xE608090D),
                contentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fuel_camera_bottom_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .safeBottomBarInsets(safeInsets)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mode == FuelCaptureMode.BARCODE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onManualBarcode,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("fuel_barcode_manual_btn")
                            ) {
                                Icon(Icons.Default.Dialpad, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Enter Barcode", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .weight(0.75f)
                                    .heightIn(min = 48.dp)
                                    .testTag("fuel_camera_cancel_btn")
                            ) {
                                Text("Cancel", maxLines = 1)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = onSelectGallery,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .widthIn(min = 84.dp)
                                    .testTag("fuel_camera_gallery_alt_btn")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text("Gallery", color = Color.White, maxLines = 1)
                            }

                            FilledIconButton(
                                onClick = onCaptureShutter,
                                enabled = !isCapturing,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .testTag("fuel_camera_shutter_btn"),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = colors.gold,
                                    contentColor = Color.Black
                                )
                            ) {
                                Icon(
                                    Icons.Default.PhotoCamera,
                                    contentDescription = "Capture photo",
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            TextButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .widthIn(min = 84.dp)
                                    .testTag("fuel_camera_cancel_btn")
                            ) {
                                Text("Cancel", color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Inset-safe Capture Review layout (zero hardcoded bottom offsets).
 */
@Composable
internal fun FuelCaptureReviewLayout(
    mode: FuelCaptureMode,
    bitmap: Bitmap,
    onRetake: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    safeInsets: WindowInsets = WindowInsets.safeDrawing
) {
    val colors = LocalBeastColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("fuel_capture_review_root")
    ) {
        // Safe top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xC808090D))
                .safeTopBarInsets(safeInsets)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("fuel_review_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Cancel capture review", tint = Color.White)
            }
            Text(
                text = if (mode == FuelCaptureMode.NUTRITION_LABEL) "REVIEW NUTRITION LABEL" else "REVIEW MEAL PHOTO",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.gold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.size(48.dp))
        }

        // Flexible preview image (automatically yields space to bottom actions at all font scales)
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Captured preview image",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
        )

        // Safe bottom confirmation bar
        Surface(
            color = Color(0xE60B0D12),
            contentColor = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fuel_capture_review_bottom_bar")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeBottomBarInsets(safeInsets)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (mode == FuelCaptureMode.NUTRITION_LABEL) {
                        "Check that the Nutrition Facts numbers are crisp and readable."
                    } else {
                        "Confirm meal photo for ephemeral analysis (temp file deleted automatically)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRetake,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("fuel_camera_retake_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retake", maxLines = 1)
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("fuel_camera_confirm_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (mode == FuelCaptureMode.NUTRITION_LABEL) "Read Label" else "Use Photo",
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraFallbackStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    showManualBarcode: Boolean,
    onManualBarcode: () -> Unit,
    showGalleryOption: Boolean,
    onSelectGallery: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = LocalBeastColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
            .safeFullscreenInsets()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.cardBg,
            border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = colors.gold, modifier = Modifier.size(44.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, textAlign = TextAlign.Center)
                Button(
                    onClick = onPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("fuel_camera_fallback_primary_btn")
                ) {
                    Text(primaryLabel)
                }
                if (showManualBarcode) {
                    OutlinedButton(
                        onClick = onManualBarcode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("fuel_camera_fallback_manual_barcode_btn")
                    ) {
                        Text("Enter Barcode Manually")
                    }
                }
                if (showGalleryOption) {
                    OutlinedButton(
                        onClick = onSelectGallery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("fuel_camera_fallback_gallery_btn")
                    ) {
                        Text("Select Image from Gallery Instead")
                    }
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
private fun extractMediaImageOptIn(imageProxy: androidx.camera.core.ImageProxy): android.media.Image? =
    imageProxy.image
