package com.example.ui.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/**
 * Phase 6.2 — Safe Camera & Gallery Image Pipeline.
 *
 * Handles:
 * - Bounded memory-safe decoding (`inSampleSize` + max dimension cap) so 12MP–50MP camera captures
 *   never trigger OutOfMemoryError on mid-range/budget devices.
 * - EXIF orientation correction (`ExifInterface`) so portrait photos reach Gemini Vision and ML Kit OCR upright.
 * - Ephemeral temporary capture files in `cacheDir/fuel_scanner_temp/` with guaranteed cleanup.
 */
object FuelImagePipeline {

    private const val TEMP_DIR_NAME = "fuel_scanner_temp"

    fun createTemporaryCaptureFile(context: Context, prefix: String = "fuel_capture"): File {
        val dir = File(context.cacheDir, TEMP_DIR_NAME).apply { mkdirs() }
        return File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    }

    /**
     * Deletes a temporary capture file immediately after processing or cancellation.
     * Never throws if already deleted.
     */
    fun deleteTemporaryCapture(file: File?) {
        if (file == null) return
        runCatching {
            if (file.exists()) file.delete()
        }
    }

    /**
     * Sweeps any stale temp camera captures older than 30 minutes from cacheDir.
     */
    fun sweepStaleTempCaptures(context: Context, maxAgeMs: Long = 30 * 60 * 1000L) {
        val dir = File(context.cacheDir, TEMP_DIR_NAME)
        if (!dir.exists()) return
        val cutoff = System.currentTimeMillis() - maxAgeMs
        dir.listFiles()?.forEach { f ->
            if (f.lastModified() < cutoff) runCatching { f.delete() }
        }
    }

    /**
     * Decodes a captured JPEG [File] safely with EXIF orientation correction and bounded max dimension.
     */
    fun decodeOrientedBitmap(file: File, maxDimensionPx: Int = 1280): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            val orientation = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            applyExifTransformAndScale(raw, orientation, maxDimensionPx)
        }.getOrNull()
    }

    /**
     * Decodes a gallery or shared [Uri] safely with EXIF orientation correction and bounded max dimension.
     */
    fun decodeOrientedBitmap(context: Context, uri: Uri, maxDimensionPx: Int = 1280): Bitmap? {
        return runCatching {
            val cr = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val orientation = cr.openInputStream(uri)?.use { stream ->
                readExifOrientation(stream)
            } ?: ExifInterface.ORIENTATION_NORMAL
            applyExifTransformAndScale(raw, orientation, maxDimensionPx)
        }.getOrNull()
    }

    suspend fun recognizeLabelTextOnDevice(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            recognizer.process(InputImage.fromBitmap(bitmap, 0)).await().text
        } finally {
            runCatching { recognizer.close() }
        }
    }

    private fun readExifOrientation(stream: InputStream): Int = runCatching {
        ExifInterface(stream).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    internal fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0 || maxDim <= 0) return 1
        var sample = 1
        var halfW = width / 2
        var halfH = height / 2
        while (halfW / sample >= maxDim || halfH / sample >= maxDim) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun applyExifTransformAndScale(bitmap: Bitmap, orientation: Int, maxDim: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
        }
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide > maxDim) {
            val scale = maxDim.toFloat() / maxSide.toFloat()
            matrix.postScale(scale, scale)
        }
        if (matrix.isIdentity) return bitmap
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed != bitmap) bitmap.recycle()
        return transformed
    }
}
