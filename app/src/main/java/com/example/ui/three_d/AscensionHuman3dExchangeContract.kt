package com.example.ui.three_d

import org.json.JSONObject

/**
 * Verified Asset Exchange Contract between the local RTX 5070 Ti 3D workstation pipeline
 * (`tools/local_gpu_pipeline/export_mobile_assets.py`) and the Android Filament 1.56.0 runtime.
 *
 * Strictly zero desktop dependencies (no PyTorch, Blender, trimesh, or `.blend` handling) exist
 * in the Android app; Android consumes only validated glTF 2.0 `.glb` + PNG thumbnails described
 * by `exchange_manifest.json`.
 */
data class ExchangeTextureRecord(
    val name: String,
    val mimeType: String,
    val width: Int?,
    val height: Int?
)

data class ExchangeAnimationRecord(
    val name: String,
    val durationSec: Float,
    val channelCount: Int
)

data class ExchangeValidationRecord(
    val passed: Boolean,
    val errors: List<String>,
    val warnings: List<String>,
    val triangleCount: Int,
    val skinnedJointCount: Int
)

data class ExchangeExerciseAssetRecord(
    val exerciseId: String,
    val assetVersion: String,
    val glbPath: String,
    val glbSha256: String,
    val thumbnailPath: String,
    val textureInventory: List<ExchangeTextureRecord>,
    val animationInventory: List<ExchangeAnimationRecord>,
    val anatomicalLayers: List<String>,
    val license: String,
    val attribution: String,
    val checksumVerified: Boolean,
    val validationResult: ExchangeValidationRecord
)

data class AscensionHuman3dExchangeBundle(
    val schemaVersion: String,
    val bundleId: String,
    val filamentTargetVersion: String,
    val assets: List<ExchangeExerciseAssetRecord>
)

object AscensionHuman3dExchangeContract {
    const val SUPPORTED_SCHEMA_VERSION = "ascension-human-3d-exchange-v1"
    const val FILAMENT_TARGET_VERSION = "1.56.0"
    const val MAX_MOBILE_TEXTURE_PX = 1024

    private val ALLOWED_LICENSE_TOKENS = listOf("CC0", "MIT", "APACHE-2.0", "BSD-3")
    private val FORBIDDEN_LICENSE_TOKENS = listOf("CC-BY-SA", "SA-4.0", "SA-2.1", "GPL", "AGPL", "MIXAMO", "NONCOMMERCIAL")

    fun isPlayCompatibleLicense(license: String): Boolean {
        val norm = license.trim().uppercase()
        if (norm.isEmpty()) return false
        if (FORBIDDEN_LICENSE_TOKENS.any { it in norm }) return false
        return ALLOWED_LICENSE_TOKENS.any { it in norm }
    }

    fun parseExchangeBundle(jsonText: String): AscensionHuman3dExchangeBundle {
        val root = JSONObject(jsonText)
        val schema = root.getString("schemaVersion")
        val bundleId = root.getString("bundleId")
        val filamentTarget = root.optString("filamentTargetVersion", FILAMENT_TARGET_VERSION)
        val assetsArr = root.getJSONArray("assets")

        val records = (0 until assetsArr.length()).map { i ->
            val obj = assetsArr.getJSONObject(i)
            val texArr = obj.getJSONArray("textureInventory")
            val textures = (0 until texArr.length()).map { t ->
                val tobj = texArr.getJSONObject(t)
                ExchangeTextureRecord(
                    name = tobj.getString("name"),
                    mimeType = tobj.getString("mimeType"),
                    width = if (tobj.isNull("width")) null else tobj.getInt("width"),
                    height = if (tobj.isNull("height")) null else tobj.getInt("height")
                )
            }
            val animArr = obj.getJSONArray("animationInventory")
            val anims = (0 until animArr.length()).map { a ->
                val aobj = animArr.getJSONObject(a)
                ExchangeAnimationRecord(
                    name = aobj.getString("name"),
                    durationSec = aobj.getDouble("durationSec").toFloat(),
                    channelCount = aobj.getInt("channelCount")
                )
            }
            val layerArr = obj.getJSONArray("anatomicalLayers")
            val layers = (0 until layerArr.length()).map { l -> layerArr.getString(l) }

            val valObj = obj.getJSONObject("validationResult")
            val errsArr = valObj.optJSONArray("errors")
            val warnArr = valObj.optJSONArray("warnings")
            val validation = ExchangeValidationRecord(
                passed = valObj.getBoolean("passed"),
                errors = if (errsArr == null) emptyList() else (0 until errsArr.length()).map { errsArr.getString(it) },
                warnings = if (warnArr == null) emptyList() else (0 until warnArr.length()).map { warnArr.getString(it) },
                triangleCount = valObj.getInt("triangleCount"),
                skinnedJointCount = valObj.getInt("skinnedJointCount")
            )

            ExchangeExerciseAssetRecord(
                exerciseId = obj.getString("exerciseId"),
                assetVersion = obj.getString("assetVersion"),
                glbPath = obj.getString("glbPath"),
                glbSha256 = obj.getString("glbSha256"),
                thumbnailPath = obj.getString("thumbnailPath"),
                textureInventory = textures,
                animationInventory = anims,
                anatomicalLayers = layers,
                license = obj.getString("license"),
                attribution = obj.getString("attribution"),
                checksumVerified = obj.getBoolean("checksumVerified"),
                validationResult = validation
            )
        }

        return AscensionHuman3dExchangeBundle(
            schemaVersion = schema,
            bundleId = bundleId,
            filamentTargetVersion = filamentTarget,
            assets = records
        )
    }

    /**
     * Validates an Exchange Bundle before allowing promotion into Android runtime assets.
     * Rejects unverified checksums, failed desktop checks, WebP/oversized textures, unknown
     * exercise IDs, and copyleft/proprietary licenses (e.g. CC-BY-SA, GPL, Mixamo).
     */
    fun validateForAndroidPromotion(
        bundle: AscensionHuman3dExchangeBundle,
        knownExerciseIds: Set<String>
    ): List<String> {
        val failures = mutableListOf<String>()
        if (bundle.schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            failures += "Unsupported exchange schemaVersion '${bundle.schemaVersion}'."
        }
        if (bundle.filamentTargetVersion != FILAMENT_TARGET_VERSION) {
            failures += "Filament target mismatch '${bundle.filamentTargetVersion}' != '$FILAMENT_TARGET_VERSION'."
        }
        if (bundle.assets.isEmpty()) {
            failures += "Exchange bundle contains zero assets."
        }
        bundle.assets.forEach { asset ->
            if (asset.exerciseId !in knownExerciseIds) {
                failures += "Unknown exerciseId '${asset.exerciseId}' not in app catalog."
            }
            if (!asset.checksumVerified || !asset.glbSha256.matches(Regex("^[0-9a-fA-F]{64}$"))) {
                failures += "${asset.exerciseId}: invalid or unverified SHA-256 checksum."
            }
            if (!asset.validationResult.passed) {
                failures += "${asset.exerciseId}: desktop validationResult.passed is false."
            }
            if (!isPlayCompatibleLicense(asset.license)) {
                failures += "${asset.exerciseId}: incompatible license '${asset.license}'."
            }
            if (asset.animationInventory.isEmpty()) {
                failures += "${asset.exerciseId}: missing animationInventory."
            }
            asset.textureInventory.forEach { tex ->
                if (tex.mimeType == "image/webp") {
                    failures += "${asset.exerciseId}: forbidden WebP texture '${tex.name}'."
                }
                val maxDim = maxOf(tex.width ?: 0, tex.height ?: 0)
                if (maxDim > MAX_MOBILE_TEXTURE_PX) {
                    failures += "${asset.exerciseId}: texture '${tex.name}' exceeds ${MAX_MOBILE_TEXTURE_PX}px."
                }
            }
        }
        return failures
    }
}
