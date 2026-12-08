package com.example.cult

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.LocationManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.core.CultCommandEngine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Android platform helper for Cult Command Centre:
 * 1. Official Cult.fit Android app launcher (`fit.cure.android`) with safe Play Store & web fallback.
 * 2. 100% On-device ML Kit Text Recognition for booking screenshots (zero cloud upload, zero storage permission).
 * 3. Optional foreground-only proximity check for Gym Arrival (disabled by default, NO background location tracking,
 *    and NEVER auto-marks attendance).
 */
object CultIntegrationsHelper {

    enum class CultLaunchOutcome {
        LAUNCHED_APP,
        OPENED_PLAY_STORE,
        OPENED_WEB_FALLBACK,
        FAILED
    }

    data class CultLaunchResult(
        val outcome: CultLaunchOutcome,
        val message: String
    )

    data class OcrExtractionResult(
        val success: Boolean,
        val parsed: CultCommandEngine.ParsedBookingOcr?,
        val message: String
    )

    data class ProximityCheckResult(
        val permissionGranted: Boolean,
        val coordinatesAvailable: Boolean,
        val distanceMeters: Int? = null,
        val isNearGym: Boolean = false,
        val message: String
    )

    fun isCultAppInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getLaunchIntentForPackage(CultCommandEngine.CULT_PACKAGE_ID) != null
        }.getOrDefault(false)
    }

    /**
     * Opens the official Cult.fit Android application (`fit.cure.android`) if installed.
     * Falls back cleanly to Google Play Store, then to https://www.cult.fit if Play Store is unavailable.
     */
    fun openCultAppOrFallback(context: Context): CultLaunchResult {
        val pm = context.packageManager
        val launchIntent = runCatching { pm.getLaunchIntentForPackage(CultCommandEngine.CULT_PACKAGE_ID) }.getOrNull()
        if (launchIntent != null) {
            return runCatching {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                CultLaunchResult(
                    CultLaunchOutcome.LAUNCHED_APP,
                    "Opened Cult.fit (${CultCommandEngine.CULT_PACKAGE_ID}). Complete bookings or check-ins directly inside Cult.fit."
                )
            }.getOrElse {
                openPlayStoreOrWeb(context)
            }
        }
        return openPlayStoreOrWeb(context)
    }

    private fun openPlayStoreOrWeb(context: Context): CultLaunchResult {
        val marketIntent = Intent(Intent.ACTION_VIEW, CultCommandEngine.CULT_PLAY_STORE_MARKET_URI.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedMarket = runCatching {
            context.startActivity(marketIntent)
            true
        }.getOrDefault(false)
        if (launchedMarket) {
            return CultLaunchResult(
                CultLaunchOutcome.OPENED_PLAY_STORE,
                "Cult.fit is not installed. Opened Google Play Store listing (fit.cure.android)."
            )
        }

        val webIntent = Intent(Intent.ACTION_VIEW, CultCommandEngine.CULT_WEB_URL.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedWeb = runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
        return if (launchedWeb) {
            CultLaunchResult(
                CultLaunchOutcome.OPENED_WEB_FALLBACK,
                "Cult.fit app not found. Opened cult.fit in your browser."
            )
        } else {
            CultLaunchResult(
                CultLaunchOutcome.FAILED,
                "Could not open Cult.fit or browser on this device. Install Cult.fit (fit.cure.android) from Play Store."
            )
        }
    }

    /**
     * Runs 100% on-device Google ML Kit Text Recognition on a user-selected screenshot Uri
     * (via zero-permission Android Photo Picker). Zero images leave the device.
     */
    suspend fun extractBookingFromScreenshotOnDevice(context: Context, imageUri: Uri): OcrExtractionResult {
        return withContext(Dispatchers.IO) {
            val bitmap = runCatching {
                context.contentResolver.openInputStream(imageUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()

            if (bitmap == null) {
                return@withContext OcrExtractionResult(
                    success = false,
                    parsed = null,
                    message = "Could not read selected image. You can still enter class details manually."
                )
            }

            try {
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val rawText = suspendCancellableCoroutine<String?> { cont ->
                    recognizer.process(inputImage)
                        .addOnSuccessListener { result ->
                            if (cont.isActive) cont.resume(result.text)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                }
                recognizer.close()

                if (rawText == null) {
                    OcrExtractionResult(
                        success = false,
                        parsed = CultCommandEngine.parseBookingScreenshotText(""),
                        message = "On-device OCR could not read text from this image. Enter details manually below."
                    )
                } else {
                    val parsed = CultCommandEngine.parseBookingScreenshotText(rawText)
                    OcrExtractionResult(
                        success = true,
                        parsed = parsed,
                        message = if (parsed.warnings.isEmpty()) {
                            "On-device OCR extracted booking details. Review and confirm before saving."
                        } else {
                            "On-device OCR extracted ${parsed.extractedFieldCount} field(s). Please review highlighted items before saving."
                        }
                    )
                }
            } catch (e: Exception) {
                OcrExtractionResult(
                    success = false,
                    parsed = CultCommandEngine.parseBookingScreenshotText(""),
                    message = "On-device OCR unavailable (${e.localizedMessage ?: "error"}). Please enter details manually."
                )
            } finally {
                runCatching { bitmap.recycle() }
            }
        }
    }

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    /**
     * One-shot foreground-only distance check against user's saved gym coordinates.
     * NEVER runs in the background and NEVER auto-marks gym attendance.
     */
    @SuppressLint("MissingPermission")
    fun checkForegroundGymProximity(
        context: Context,
        gymLat: Double?,
        gymLng: Double?,
        radiusMeters: Int
    ): ProximityCheckResult {
        if (!hasLocationPermission(context)) {
            return ProximityCheckResult(
                permissionGranted = false,
                coordinatesAvailable = gymLat != null && gymLng != null,
                message = "Location permission not granted. Gym Prep works 100% manually without location."
            )
        }
        if (gymLat == null || gymLng == null) {
            return ProximityCheckResult(
                permissionGranted = true,
                coordinatesAvailable = false,
                message = "Save your preferred gym's coordinates first (tap 'Use Current Location as Gym' while at your gym)."
            )
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return ProximityCheckResult(true, true, message = "Location service unavailable on this device.")

        val bestLoc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }

        if (bestLoc == null) {
            return ProximityCheckResult(
                permissionGranted = true,
                coordinatesAvailable = true,
                message = "No recent device location cached yet. Open Cult.fit or log attendance manually anytime."
            )
        }

        val dist = CultCommandEngine.distanceMeters(bestLoc.latitude, bestLoc.longitude, gymLat, gymLng).toInt()
        val near = dist <= radiusMeters.coerceIn(50, 2000)
        return ProximityCheckResult(
            permissionGranted = true,
            coordinatesAvailable = true,
            distanceMeters = dist,
            isNearGym = near,
            message = if (near) {
                "You appear to be within ${dist}m of your gym. Ready to open Cult.fit or start your workout? (Attendance is never auto-marked.)"
            } else {
                "Currently ~${dist}m from saved gym location (threshold ${radiusMeters}m)."
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownCoordinates(context: Context): Pair<Double, Double>? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val bestLoc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time } ?: return null
        return bestLoc.latitude to bestLoc.longitude
    }
}
