package com.example.ui.scanner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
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
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.InBodyScannerEngine
import com.example.ui.components.EdgeToEdgeFullscreenDialog
import com.example.ui.components.safeBottomBarInsets
import com.example.ui.components.safeFullscreenInsets
import com.example.ui.components.safeTopBarInsets
import com.example.ui.theme.LocalBeastColors
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Phase 6.3 — InBody Document Acquisition, Temp Cache, PDF Extraction,
 * Blur/Glare Diagnostics, Layout-Aware ML Kit OCR, and CameraX Printout Capture.
 *
 * Privacy Invariants:
 * - Zero broad storage permissions: uses CameraX, Photo Picker, and SAF OpenDocument only.
 * - Temporary camera captures & rendered PDF pages stay strictly in `cacheDir/inbody_scanner_temp/`
 *   and are wiped on cancel, post-confirmation, and via Settings cache cleanup.
 * - Zero OCR text, names, dates, or body measurements are written to Android Logcat.
 */
object InBodyDocumentPipeline {

    private const val TEMP_DIR_NAME = "inbody_scanner_temp"
    private const val MAX_PDF_BYTES = 25 * 1024 * 1024
    private const val MAX_PDF_PAGES = 3

    data class QualityAssessment(
        val isBlurry: Boolean,
        val hasGlare: Boolean,
        val sharpnessScore: Double,
        val glareRatio: Double,
        val warningMessage: String?
    )

    sealed class PdfExtractionResult {
        data class Success(
            val extractedText: String,
            val previewBitmap: Bitmap?,
            val bytesSha256: String,
            val pageCount: Int
        ) : PdfExtractionResult()

        data class Error(val message: String) : PdfExtractionResult()
    }

    fun tempDir(context: Context): File = File(context.cacheDir, TEMP_DIR_NAME).apply { mkdirs() }

    fun createTempCaptureFile(context: Context): File =
        File(tempDir(context), "inbody_cap_${System.currentTimeMillis()}.jpg")

    fun deleteTempFile(file: File?) {
        if (file == null) return
        runCatching { if (file.exists()) file.delete() }
    }

    fun clearAllTempCache(context: Context): Int {
        val dir = File(context.cacheDir, TEMP_DIR_NAME)
        if (!dir.exists()) return 0
        var removed = 0
        dir.listFiles()?.forEach { f ->
            if (runCatching { f.delete() }.getOrDefault(false)) removed++
        }
        return removed
    }

    fun sweepStaleTempFiles(context: Context, maxAgeMs: Long = 20 * 60 * 1000L) {
        val dir = File(context.cacheDir, TEMP_DIR_NAME)
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - maxAgeMs
        dir.listFiles()?.forEach { f ->
            if (f.lastModified() < cutoff) runCatching { f.delete() }
        }
    }

    fun decodeOrientedBitmap(file: File, maxDimensionPx: Int = 2048): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sample = FuelImagePipeline.computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            val orient = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            transformAndScale(raw, orient, maxDimensionPx)
        }.getOrNull()
    }

    fun decodeOrientedBitmap(context: Context, uri: Uri, maxDimensionPx: Int = 2048): Pair<Bitmap?, String> {
        // Read the provider once. Hash, EXIF and pixels must describe the same local document.
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null to ""
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null to ""
            val options = BitmapFactory.Options().apply {
                inSampleSize = FuelImagePipeline.computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
            }
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null to ""
            val orientation = runCatching {
                ExifInterface(bytes.inputStream()).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            transformAndScale(raw, orientation, maxDimensionPx) to InBodyScannerEngine.sha256Hex(bytes)
        }.getOrElse { null to "" }
    }

    fun rotateBitmap90(bitmap: Bitmap): Bitmap {
        val matrix = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /**
     * Fast edge-gradient sharpness and specular-glare heuristic on a downsampled copy.
     */
    fun assessImageQuality(bitmap: Bitmap): QualityAssessment {
        val maxSide = 220f
        val scale = minOf(1f, maxSide / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
        val w = (bitmap.width * scale).toInt().coerceAtLeast(24)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(24)
        val small = if (scale < 1f) bitmap.scale(w, h, filter = true) else bitmap

        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== bitmap) small.recycle()

        var glareCount = 0
        var edgeSum = 0.0
        var edgeSamples = 0
        val luma = IntArray(w * h)

        for (idx in pixels.indices) {
            val c = pixels[idx]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            luma[idx] = (r * 30 + g * 59 + b * 11) / 100
            if (r >= 248 && g >= 248 && b >= 248) glareCount++
        }

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val center = luma[row + x]
                val gx = abs(luma[row + x + 1] - luma[row + x - 1])
                val gy = abs(luma[(y + 1) * w + x] - luma[(y - 1) * w + x])
                val lap = abs((4 * center) - luma[row + x - 1] - luma[row + x + 1] - luma[(y - 1) * w + x] - luma[(y + 1) * w + x])
                edgeSum += (gx + gy + lap)
                edgeSamples++
            }
        }

        val sharpness = if (edgeSamples > 0) edgeSum / edgeSamples else 0.0
        val glareRatio = if (pixels.isNotEmpty()) glareCount.toDouble() / pixels.size.toDouble() else 0.0
        val isBlurry = sharpness < 14.5
        val hasGlare = glareRatio > 0.28

        val msg = when {
            isBlurry && hasGlare -> "Image looks blurry and has strong flash glare — hold steady and angle slightly away from overhead lights."
            isBlurry -> "Text edges look soft/blurry — retake closer or tap screen to focus on the metrics table."
            hasGlare -> "Bright glare detected on paper — tilt slightly or turn off torch if paper is glossy."
            else -> null
        }
        return QualityAssessment(isBlurry, hasGlare, sharpness, glareRatio, msg)
    }

    /**
     * Runs on-device ML Kit Text Recognition and reconstructs left-to-right tabular rows
     * via Y-band clustering so multi-column InBody tables stay aligned.
     * Falls back to 90° and 270° rotated passes if initial text yield is sparse.
     */
    suspend fun recognizeLayoutAwareText(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val primary = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            val primaryLayout = reconstructLayoutLines(primary)
            if (primaryLayout.length >= 120) return@withContext primaryLayout

            var best = primaryLayout
            for (deg in listOf(90, 270)) {
                val rotated = recognizer.process(InputImage.fromBitmap(bitmap, deg)).await()
                val layout = reconstructLayoutLines(rotated)
                if (layout.length > best.length) best = layout
            }
            best
        } finally {
            runCatching { recognizer.close() }
        }
    }

    private fun reconstructLayoutLines(visionText: Text): String {
        val allLines = visionText.textBlocks.flatMap { it.lines }
        if (allLines.isEmpty()) return visionText.text

        data class PositionedLine(val text: String, val top: Int, val left: Int, val height: Int)
        val items = allLines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val txt = line.text.trim()
            if (txt.isEmpty()) return@mapNotNull null
            PositionedLine(txt, box.top, box.left, box.height().coerceAtLeast(10))
        }.sortedWith(compareBy({ it.top }, { it.left }))

        if (items.isEmpty()) return visionText.text

        val rows = mutableListOf<MutableList<PositionedLine>>()
        for (item in items) {
            val lastRow = rows.lastOrNull()
            val anchor = lastRow?.firstOrNull()
            val tolerance = ((anchor?.height ?: 16) * 0.65).toInt().coerceIn(8, 28)
            if (lastRow != null && anchor != null && abs(item.top - anchor.top) <= tolerance) {
                lastRow += item
            } else {
                rows += mutableListOf(item)
            }
        }

        return rows.joinToString("\n") { row ->
            row.sortedBy { it.left }.joinToString("  ") { it.text }
        }
    }

    /**
     * Extracts text and preview bitmap from a user-selected SAF PDF report (`application/pdf`).
     * Detects password-protected (/Encrypt) and corrupted PDFs gracefully.
     */
    suspend fun extractPdfDocument(context: Context, uri: Uri): PdfExtractionResult = withContext(Dispatchers.IO) {
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = stream.readBytes()
                if (out.size > MAX_PDF_BYTES) null else out
            }
        }.getOrNull() ?: return@withContext PdfExtractionResult.Error(
            "Unable to read PDF (file missing or larger than 25 MB)."
        )

        if (rawBytes.size < 8) {
            return@withContext PdfExtractionResult.Error("Selected file is empty or corrupted.")
        }

        val headerAscii = String(rawBytes, 0, minOf(rawBytes.size, 1024), Charsets.ISO_8859_1)
        if (!headerAscii.contains("%PDF-")) {
            return@withContext PdfExtractionResult.Error("Selected file is not a valid PDF document.")
        }

        val fullAsciiSample = String(rawBytes, 0, minOf(rawBytes.size, 256 * 1024), Charsets.ISO_8859_1)
        if (fullAsciiSample.contains("/Encrypt")) {
            return@withContext PdfExtractionResult.Error(
                "This PDF is password-protected or encrypted. Export an unlocked PDF or use a screenshot/camera scan."
            )
        }

        val bytesHash = InBodyScannerEngine.sha256Hex(rawBytes)
        val streamText = extractPdfEmbeddedAsciiText(rawBytes)

        val tempPdf = File(tempDir(context), "inbody_import_${System.currentTimeMillis()}.pdf")
        var previewBmp: Bitmap? = null
        val ocrPageTexts = mutableListOf<String>()
        var pageCount = 0

        try {
            FileOutputStream(tempPdf).use { it.write(rawBytes) }
            ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                    if (pageCount <= 0) {
                        return@withContext PdfExtractionResult.Error("PDF contains zero readable pages.")
                    }
                    val limit = minOf(pageCount, MAX_PDF_PAGES)
                    for (pageIndex in 0 until limit) {
                        renderer.openPage(pageIndex).use { page ->
                            val maxEdge = 1750f
                            val scale = (maxEdge / maxOf(page.width, page.height).coerceAtLeast(1)).coerceIn(1f, 3f)
                            val bmpW = (page.width * scale).toInt().coerceAtLeast(400)
                            val bmpH = (page.height * scale).toInt().coerceAtLeast(400)
                            val pageBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            Canvas(pageBmp).drawColor(AndroidColor.WHITE)
                            page.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val pageText = recognizeLayoutAwareText(pageBmp)
                            if (pageText.isNotBlank()) ocrPageTexts += pageText

                            if (pageIndex == 0) {
                                previewBmp = scaleForPreview(pageBmp, 1280)
                            }
                            if (previewBmp !== pageBmp) pageBmp.recycle()
                        }
                    }
                }
            }
        } catch (se: SecurityException) {
            return@withContext PdfExtractionResult.Error(
                "PDF requires a password to open. Export an unlocked PDF or use a screenshot/camera scan."
            )
        } catch (e: Exception) {
            if (streamText.length >= 60) {
                return@withContext PdfExtractionResult.Success(streamText, previewBmp, bytesHash, 1)
            }
            return@withContext PdfExtractionResult.Error(
                "Could not render PDF pages — file may be damaged or unsupported."
            )
        } finally {
            deleteTempFile(tempPdf)
        }

        val combined = buildString {
            val ocrAll = ocrPageTexts.joinToString("\n").trim()
            if (ocrAll.isNotBlank()) appendLine(ocrAll)
            if (ocrAll.length < 120 && streamText.isNotBlank()) appendLine(streamText)
        }.trim()

        if (combined.isBlank()) {
            return@withContext PdfExtractionResult.Error(
                "No readable InBody text detected in this PDF. Try capturing a sharp screenshot or printout photo."
            )
        }
        return@withContext PdfExtractionResult.Success(combined, previewBmp, bytesHash, pageCount)
    }

    private fun extractPdfEmbeddedAsciiText(rawBytes: ByteArray): String {
        val text = String(rawBytes, 0, minOf(rawBytes.size, 512 * 1024), Charsets.ISO_8859_1)
        val literals = Regex("""\(([^()\\]{2,80})\)\s*Tj""").findAll(text)
            .map { it.groupValues[1].trim() }
            .filter { s -> s.any { it.isLetterOrDigit() } }
            .toList()
        return literals.joinToString("\n")
    }

    private fun scaleForPreview(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        return bitmap.scale(
            width = (bitmap.width * ratio).toInt().coerceAtLeast(1),
            height = (bitmap.height * ratio).toInt().coerceAtLeast(1),
            filter = true
        )
    }

    private fun transformAndScale(bitmap: Bitmap, orientation: Int, maxDim: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        }
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide > maxDim) {
            val scale = maxDim.toFloat() / maxSide.toFloat()
            matrix.postScale(scale, scale)
        }
        if (matrix.isIdentity) return bitmap
        val out = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (out !== bitmap) bitmap.recycle()
        return out
    }
}

/**
 * Fullscreen CameraX Printout Capture Overlay for InBody Result Sheets.
 * - Direct live rear-camera capture (NEVER silently redirects to gallery).
 * - Torch toggle, tap-to-focus, portrait A4 framing guide, blur/glare check, 90° rotate in review.
 */
@Composable
fun InBodyScannerCameraOverlay(
    onDocumentCaptured: (bitmap: Bitmap, bytesSha256: String) -> Unit,
    onSwitchToGalleryExplicit: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val beast = LocalBeastColors.current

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
    var capturedBytesHash by remember { mutableStateOf("") }
    var qualityAssessment by remember { mutableStateOf<InBodyDocumentPipeline.QualityAssessment?>(null) }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureUseCase by remember { mutableStateOf<ImageCapture?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestedOnce = true
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        InBodyDocumentPipeline.sweepStaleTempFiles(context)
        if (!hasCameraPermission && !permissionRequestedOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            InBodyDocumentPipeline.deleteTempFile(capturedFile)
        }
    }

    fun cleanupAndDismiss() {
        runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        InBodyDocumentPipeline.deleteTempFile(capturedFile)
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
                .testTag("inbody_camera_overlay"),
            color = Color.Black
        ) {
            when {
                !hasCameraPermission -> {
                    InBodyCameraFallbackCard(
                        icon = Icons.Default.NoPhotography,
                        title = "Camera Permission Required",
                        body = "Project Beast Mode uses your rear camera strictly on demand to scan InBody printouts on-device. Temporary captures are wiped automatically after scanning.",
                        primaryLabel = "Grant Camera Permission",
                        onPrimary = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        onGallery = {
                            cleanupAndDismiss()
                            onSwitchToGalleryExplicit()
                        },
                        onCancel = { cleanupAndDismiss() }
                    )
                }

                cameraUnavailableReason != null -> {
                    InBodyCameraFallbackCard(
                        icon = Icons.Default.VideocamOff,
                        title = "Camera Unavailable",
                        body = cameraUnavailableReason ?: "Rear camera could not initialize.",
                        primaryLabel = "Retry Camera",
                        onPrimary = { cameraUnavailableReason = null },
                        onGallery = {
                            cleanupAndDismiss()
                            onSwitchToGalleryExplicit()
                        },
                        onCancel = { cleanupAndDismiss() }
                    )
                }

                capturedBitmap != null -> {
                    val bmp = capturedBitmap!!
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0B0F))
                            .safeFullscreenInsets()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("REVIEW INBODY PRINTOUT", style = MaterialTheme.typography.labelSmall, color = beast.gold, fontWeight = FontWeight.Bold)
                                Text("Check readability before OCR extraction", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = {
                                    val rotated = InBodyDocumentPipeline.rotateBitmap90(bmp)
                                    capturedBitmap = rotated
                                    qualityAssessment = InBodyDocumentPipeline.assessImageQuality(rotated)
                                },
                                modifier = Modifier.size(48.dp).testTag("inbody_camera_rotate_btn")
                            ) {
                                Icon(Icons.Default.RotateRight, contentDescription = "Rotate 90 degrees", tint = beast.gold)
                            }
                        }

                        qualityAssessment?.warningMessage?.let { warn ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF2B2111),
                                border = BorderStroke(1.dp, beast.gold.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = beast.gold)
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFDE68A))
                                }
                            }
                        }

                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Captured InBody report preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, beast.border, RoundedCornerShape(12.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    InBodyDocumentPipeline.deleteTempFile(capturedFile)
                                    capturedFile = null
                                    capturedBitmap = null
                                    qualityAssessment = null
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("inbody_camera_retake_btn")
                            ) {
                                Text("Retake", color = Color.White)
                            }
                            Button(
                                onClick = {
                                    InBodyDocumentPipeline.deleteTempFile(capturedFile)
                                    capturedFile = null
                                    val confirmed = bmp
                                    val hash = capturedBytesHash
                                    capturedBitmap = null
                                    onDocumentCaptured(confirmed, hash)
                                },
                                modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).testTag("inbody_camera_confirm_btn")
                            ) {
                                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Extract Metrics")
                            }
                        }
                    }
                }

                else -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize().testTag("inbody_camerax_preview"),
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }
                                previewView.setOnTouchListener { v, event ->
                                    if (event.action == MotionEvent.ACTION_UP) {
                                        boundCamera?.let { cam ->
                                            val pt = previewView.meteringPointFactory.createPoint(event.x, event.y)
                                            val action = FocusMeteringAction.Builder(pt, FocusMeteringAction.FLAG_AF)
                                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                                .build()
                                            runCatching { cam.cameraControl.startFocusAndMetering(action) }
                                        }
                                        v.performClick()
                                    }
                                    true
                                }

                                val future = ProcessCameraProvider.getInstance(ctx)
                                future.addListener({
                                    runCatching {
                                        val provider = future.get()
                                        val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        }
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val capture = ImageCapture.Builder()
                                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                            .build()
                                        provider.unbindAll()
                                        imageCaptureUseCase = capture
                                        boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                                    }.onFailure {
                                        cameraUnavailableReason = "Camera unavailable. Try again or import a photo."
                                    }
                                }, ContextCompat.getMainExecutor(ctx))

                                previewView
                            }
                        )

                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xC808090D))
                                    .safeTopBarInsets(WindowInsets.safeDrawing)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { cleanupAndDismiss() },
                                    modifier = Modifier.size(48.dp).testTag("inbody_camera_close_btn")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close scanner", tint = Color.White)
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("SCAN INBODY SHEET", style = MaterialTheme.typography.labelSmall, color = beast.gold, fontWeight = FontWeight.Bold)
                                    Text("Align full A4 sheet • Tap to focus", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(
                                    onClick = {
                                        val next = !torchEnabled
                                        torchEnabled = next
                                        runCatching { boundCamera?.cameraControl?.enableTorch(next) }
                                    },
                                    modifier = Modifier.size(48.dp).testTag("inbody_camera_torch_btn")
                                ) {
                                    Icon(
                                        if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                        contentDescription = "Toggle flash",
                                        tint = if (torchEnabled) beast.gold else Color.White
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(2.dp, beast.gold.copy(alpha = 0.82f), RoundedCornerShape(14.dp))
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xD808090D))
                                    .safeBottomBarInsets(WindowInsets.safeDrawing)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            cleanupAndDismiss()
                                            onSwitchToGalleryExplicit()
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_camera_gallery_btn")
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Gallery", color = Color.White)
                                    }

                                    FilledIconButton(
                                        onClick = {
                                            val cap = imageCaptureUseCase ?: return@FilledIconButton
                                            if (isCapturing) return@FilledIconButton
                                            isCapturing = true
                                            val file = InBodyDocumentPipeline.createTempCaptureFile(context)
                                            val opts = ImageCapture.OutputFileOptions.Builder(file).build()
                                            cap.takePicture(
                                                opts,
                                                ContextCompat.getMainExecutor(context),
                                                object : ImageCapture.OnImageSavedCallback {
                                                    override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                                                        isCapturing = false
                                                        val bmp = InBodyDocumentPipeline.decodeOrientedBitmap(file, maxDimensionPx = 2048)
                                                        if (bmp != null) {
                                                            capturedBytesHash = runCatching {
                                                                InBodyScannerEngine.sha256Hex(file.readBytes())
                                                            }.getOrDefault("")
                                                            capturedFile = file
                                                            capturedBitmap = bmp
                                                            qualityAssessment = InBodyDocumentPipeline.assessImageQuality(bmp)
                                                        } else {
                                                            InBodyDocumentPipeline.deleteTempFile(file)
                                                            cameraUnavailableReason = "Could not decode captured photo. Please retake."
                                                        }
                                                    }

                                                    override fun onError(exc: ImageCaptureException) {
                                                        isCapturing = false
                                                        InBodyDocumentPipeline.deleteTempFile(file)
                                                        cameraUnavailableReason = "Capture failed. Please retry."
                                                    }
                                                }
                                            )
                                        },
                                        modifier = Modifier.size(68.dp).testTag("inbody_camera_shutter_btn"),
                                        shape = CircleShape,
                                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = beast.lime, contentColor = Color.Black)
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = "Capture InBody report", modifier = Modifier.size(30.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InBodyCameraFallbackCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onGallery: () -> Unit,
    onCancel: () -> Unit
) {
    val beast = LocalBeastColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0F))
            .safeFullscreenInsets()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = beast.cardBg,
            border = BorderStroke(1.dp, beast.border)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = title, tint = beast.gold, modifier = Modifier.size(44.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(body, style = MaterialTheme.typography.bodySmall, color = beast.textMuted, textAlign = TextAlign.Center)
                Button(onClick = onPrimary, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(primaryLabel)
                }
                OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Import Photo Instead")
                }
                TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel")
                }
            }
        }
    }
}
