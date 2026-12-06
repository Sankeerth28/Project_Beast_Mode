package com.example.ui.character

import androidx.annotation.DrawableRes
import com.example.R
import com.example.core.AscensionEngine
import com.example.ui.theme.AscensionGraphicsQuality

/**
 * Explicit, honest classification of how a character evolution stage is rendered.
 * Never mislabels 2D artwork, subtle lighting, or parallax as real-time rigged 3D.
 */
enum class CharacterAssetPresentationType(
    val shortBadge: String,
    val fullClassification: String,
    val isRealtime3D: Boolean
) {
    REALTIME_3D_RIGGED(
        shortBadge = "REAL-TIME 3D",
        fullClassification = "Real-time rigged skeletal 3D character asset (Filament)",
        isRealtime3D = true
    ),
    ANIMATED_2D_ILLUSTRATION(
        shortBadge = "2D ART • AMBIENT",
        fullClassification = "Original 2D character illustration with subtle lifecycle-aware studio lighting",
        isRealtime3D = false
    ),
    STATIC_2D_ILLUSTRATION(
        shortBadge = "STATIC 2D",
        fullClassification = "Original static 2D character illustration (zero ambient motion)",
        isRealtime3D = false
    ),
    CONCEPT_PLACEHOLDER(
        shortBadge = "ART PENDING",
        fullClassification = "Visual progression concept placeholder using fallback artwork",
        isRealtime3D = false
    )
}

/**
 * Metadata and visual progression specification for one of the 10 character evolution ranks.
 * Mirrors [AscensionEngine.defaultRankSpecs] indices (0..9) without duplicating XP formulas.
 */
data class CharacterStageVisualSpec(
    val rankIndex: Int,
    val stageCode: String,
    val equipmentTierLabel: String,
    val visualProgressionNotes: String,
    @DrawableRes val dedicatedDrawableRes: Int?,
    val assetPath: String?,
    val assetFileName: String?,
    val imageWidthPx: Int,
    val imageHeightPx: Int,
    val fileSizeBytes: Long,
    val basePresentationType: CharacterAssetPresentationType,
    val assetSource: String,
    val assetLicense: String,
    val accentHex: Long,
    val deviceVerified: Boolean = false
)

/**
 * Deterministic runtime presentation plan resolved from rank index, graphics quality,
 * and reduced-motion accessibility settings.
 */
data class CharacterStageRenderPlan(
    val spec: CharacterStageVisualSpec,
    @DrawableRes val displayDrawableRes: Int,
    val isFallbackPilotArtwork: Boolean,
    val resolvedPresentationType: CharacterAssetPresentationType,
    val enableAmbientLighting: Boolean,
    val enableEnhancedAtmosphere: Boolean,
    val enableInteractiveShift: Boolean,
    val usesNativeFilament3D: Boolean,
    val disclosureBadgeText: String
)

/**
 * Single source of truth for Phase 5 Character Evolution visual assets (all 10 ranks).
 *
 * Phase 5 Stage B Asset Specification:
 * - All 10 stages (Initiate through Living Legacy) bundle original 896x1200 (3:4)
 *   reference-conditioned 2D character illustrations sharing the approved Stage 1 Initiate
 *   warrior identity, posture, camera framing, and obsidian pedestal composition.
 * - Zero Filament native 3D renderers are initialized for 2D character illustrations.
 * - All assets remain honestly classified as 2D illustrations with `deviceVerified = false`
 *   until physical-device verification of the full 10-rank Stage B build completes.
 */
object CharacterEvolutionAssetManifest {

    const val PILOT_INITIATE_FILE_NAME = "img_warrior_initiate_1796556954491.jpg"
    private const val DRAWABLE_DIR = "app/src/main/res/drawable"
    private const val INITIATE_SOURCE =
        "Original Project Beast Mode Ascension 2D warrior illustration (approved Stage A visual reference)"
    private const val CONDITIONED_SOURCE =
        "Original Project Beast Mode Ascension 2D warrior illustration (reference-conditioned on Stage 1 Initiate)"
    private const val ASSET_LICENSE =
        "Original project artwork created for Project Beast Mode — Ascension 3.0 (no copyrighted third-party IP; offline-bundled)"

    val stageSpecs: List<CharacterStageVisualSpec> = listOf(
        CharacterStageVisualSpec(
            rankIndex = 0,
            stageCode = "STAGE_01_INITIATE",
            equipmentTierLabel = "Obsidian Training Tunic & Leather Wraps",
            visualProgressionNotes = "Foundational warrior identity: matte charcoal sleeveless training tunic with subtle Greek geometric hem, weathered dark leather forearm wraps, bronze-buckled belt, dark training trousers.",
            dedicatedDrawableRes = R.drawable.img_warrior_initiate_1796556954491,
            assetPath = "$DRAWABLE_DIR/img_warrior_initiate_1796556954491.jpg",
            assetFileName = PILOT_INITIATE_FILE_NAME,
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 487_778L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = INITIATE_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFD4AF37L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 1,
            stageCode = "STAGE_02_RECRUIT",
            equipmentTierLabel = "Reinforced Leather Harness & Riveted Bracers",
            visualProgressionNotes = "Same Initiate warrior upgraded with stitched dark weathered-leather chest harness, diagonal bronze-buckled cross-strap, riveted leather forearm bracers, and strapped leather boots.",
            dedicatedDrawableRes = R.drawable.img_warrior_recruit_1796558786006,
            assetPath = "$DRAWABLE_DIR/img_warrior_recruit_1796558786006.jpg",
            assetFileName = "img_warrior_recruit_1796558786006.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 531_115L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFC5A059L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 2,
            stageCode = "STAGE_03_WARRIOR",
            equipmentTierLabel = "Tempered Bronze Pauldrons & War Greaves",
            visualProgressionNotes = "Tempered antique-bronze shoulder pauldrons with Greek meander trim, layered leather-and-bronze chest armor, reinforced bronze-trimmed bracers, and fitted bronze shin greaves.",
            dedicatedDrawableRes = R.drawable.img_warrior_warrior_1796558811456,
            assetPath = "$DRAWABLE_DIR/img_warrior_warrior_1796558811456.jpg",
            assetFileName = "img_warrior_warrior_1796558811456.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 551_888L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFD4A44AL,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 3,
            stageCode = "STAGE_04_SPARTAN",
            equipmentTierLabel = "Spartan Bronze Cuirass & Crimson Cloak",
            visualProgressionNotes = "Tailored dark-bronze Spartan cuirass over charcoal meander-trimmed sub-tunic, compact bronze pauldrons, controlled deep-crimson cloak, bronze vambraces, and protective shin greaves.",
            dedicatedDrawableRes = R.drawable.img_warrior_spartan_1796558786690,
            assetPath = "$DRAWABLE_DIR/img_warrior_spartan_1796558786690.jpg",
            assetFileName = "img_warrior_spartan_1796558786690.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 546_201L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFB83232L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 4,
            stageCode = "STAGE_05_TITAN",
            equipmentTierLabel = "Forged Obsidian-Steel & Bronze Plate",
            visualProgressionNotes = "Substantial forged matte obsidian-steel and hammered bronze articulated armor with layered tassets, forged vambraces and greaves, and subtle warm crimson rim-light reflections.",
            dedicatedDrawableRes = R.drawable.img_warrior_titan_1796558813885,
            assetPath = "$DRAWABLE_DIR/img_warrior_titan_1796558813885.jpg",
            assetFileName = "img_warrior_titan_1796558813885.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 567_156L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFDC4C3EL,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 5,
            stageCode = "STAGE_06_OLYMPIAN",
            equipmentTierLabel = "Laurel-Inlaid Olympian Bronze & Gold Armor",
            visualProgressionNotes = "Refined mythological Greek armor crafted in burnished bronze and brushed gold with engraved laurel ornamentation, dark pleated sub-tunic, and restrained sapphire-blue studio rim light.",
            dedicatedDrawableRes = R.drawable.img_warrior_olympian_1796558816630,
            assetPath = "$DRAWABLE_DIR/img_warrior_olympian_1796558816630.jpg",
            assetFileName = "img_warrior_olympian_1796558816630.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 572_199L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFF3B82F6L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 6,
            stageCode = "STAGE_07_ASCENDANT",
            equipmentTierLabel = "Celestial System-Lit Ascendant Aegis",
            visualProgressionNotes = "Sleek obsidian-and-platinum Greek geometric armor accented by restrained system-blue and emerald energy inlays with controlled pedestal atmosphere.",
            dedicatedDrawableRes = R.drawable.img_warrior_ascendant_1796558817590,
            assetPath = "$DRAWABLE_DIR/img_warrior_ascendant_1796558817590.jpg",
            assetFileName = "img_warrior_ascendant_1796558817590.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 619_828L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFF10B981L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 7,
            stageCode = "STAGE_08_DEMIGOD",
            equipmentTierLabel = "Honed Marble & Gilded Meander Panoply",
            visualProgressionNotes = "Legendary Greek-inspired sculpted ivory-marble armor framed in intricately engraved burnished gold Greek meander filigree, draped ivory-gold mantle, and soft celestial rim glow.",
            dedicatedDrawableRes = R.drawable.img_warrior_demigod_1796558850014,
            assetPath = "$DRAWABLE_DIR/img_warrior_demigod_1796558850014.jpg",
            assetFileName = "img_warrior_demigod_1796558850014.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 608_557L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFE6D5B8L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 8,
            stageCode = "STAGE_09_GREEK_GOD",
            equipmentTierLabel = "Divine Sovereign Obsidian & Gold Regalia",
            visualProgressionNotes = "Sovereign matte obsidian plate richly ornamented with radiant golden Greek laurel and sunburst relief, gold-bordered obsidian sovereign cape, and controlled overhead sanctuary light.",
            dedicatedDrawableRes = R.drawable.img_warrior_greekgod_1796558850512,
            assetPath = "$DRAWABLE_DIR/img_warrior_greekgod_1796558850512.jpg",
            assetFileName = "img_warrior_greekgod_1796558850512.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 644_173L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFF5C542L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 9,
            stageCode = "STAGE_10_LIVING_LEGACY",
            equipmentTierLabel = "Ultimate Ascension Obsidian-Platinum Mantle",
            visualProgressionNotes = "Apex transformation regalia uniting matte obsidian plates, brushed platinum bevels, sovereign champagne-gold filigree, flowing ceremonial mantle, and restrained celestial starlight wisps.",
            dedicatedDrawableRes = R.drawable.img_warrior_legacy_1796558849334,
            assetPath = "$DRAWABLE_DIR/img_warrior_legacy_1796558849334.jpg",
            assetFileName = "img_warrior_legacy_1796558849334.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 660_659L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = CONDITIONED_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFE5C17BL,
            deviceVerified = false
        )
    )

    val totalBundledBytes: Long
        get() = stageSpecs.sumOf { it.fileSizeBytes }

    fun specForRankIndex(rankIndex: Int): CharacterStageVisualSpec =
        stageSpecs.getOrElse(rankIndex.coerceIn(0, stageSpecs.lastIndex)) { stageSpecs.first() }

    /**
     * Resolves the honest, graphics-tier-aware presentation plan for [rankIndex].
     * Guarantees zero native Filament 3D initialization for 2D character illustrations,
     * and disables ambient lighting/interactive motion in Performance Mode or Reduced Motion.
     */
    fun resolvePresentation(
        rankIndex: Int,
        graphicsQuality: AscensionGraphicsQuality,
        reducedMotion: Boolean
    ): CharacterStageRenderPlan = resolvePresentationForSpec(
        spec = specForRankIndex(rankIndex),
        graphicsQuality = graphicsQuality,
        reducedMotion = reducedMotion
    )

    /**
     * Deterministic resolver accepting an explicit [CharacterStageVisualSpec], allowing clean
     * fallback handling if an asset resource is unavailable.
     */
    fun resolvePresentationForSpec(
        spec: CharacterStageVisualSpec,
        graphicsQuality: AscensionGraphicsQuality,
        reducedMotion: Boolean
    ): CharacterStageRenderPlan {
        val hasDedicatedArt = spec.dedicatedDrawableRes != null
        val displayRes = spec.dedicatedDrawableRes ?: R.drawable.img_warrior_initiate_1796556954491
        val allowMotion = !reducedMotion && graphicsQuality != AscensionGraphicsQuality.PERFORMANCE
        val allowAmbient = allowMotion && graphicsQuality.enableAmbientEffects
        val allowEnhancedAtmosphere = allowMotion && graphicsQuality == AscensionGraphicsQuality.ULTRA

        val resolvedType = when {
            !hasDedicatedArt -> CharacterAssetPresentationType.CONCEPT_PLACEHOLDER
            !allowMotion -> CharacterAssetPresentationType.STATIC_2D_ILLUSTRATION
            else -> CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION
        }

        val rankName = AscensionEngine.defaultRankSpecs
            .getOrNull(spec.rankIndex)?.name?.uppercase() ?: "INITIATE"

        val badge = when (resolvedType) {
            CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION ->
                "2D ART • $rankName"
            CharacterAssetPresentationType.STATIC_2D_ILLUSTRATION ->
                if (graphicsQuality == AscensionGraphicsQuality.PERFORMANCE) {
                    "STATIC 2D • PERFORMANCE"
                } else {
                    "STATIC 2D • REDUCED MOTION"
                }
            CharacterAssetPresentationType.CONCEPT_PLACEHOLDER ->
                "INITIATE FALLBACK • $rankName ART PENDING"
            CharacterAssetPresentationType.REALTIME_3D_RIGGED ->
                "3D RIG • $rankName"
        }

        return CharacterStageRenderPlan(
            spec = spec,
            displayDrawableRes = displayRes,
            isFallbackPilotArtwork = !hasDedicatedArt,
            resolvedPresentationType = resolvedType,
            enableAmbientLighting = allowAmbient,
            enableEnhancedAtmosphere = allowEnhancedAtmosphere,
            enableInteractiveShift = allowMotion,
            usesNativeFilament3D = false,
            disclosureBadgeText = badge
        )
    }
}
