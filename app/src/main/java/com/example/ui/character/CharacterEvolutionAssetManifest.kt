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
    private const val DRAWABLE_DIR = "app/src/main/res/drawable-nodpi"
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

    private const val GODDESS_SOURCE =
        "Original Project Beast Mode Ascension 2D Goddess Ascension illustration (Phase 5.9 10-stage progression)"
    private const val NEUTRAL_SOURCE =
        "Original Project Beast Mode Ascension 2D Neutral Warrior illustration (Phase 5.9 10-stage progression)"

    val goddessStageSpecs: List<CharacterStageVisualSpec> = listOf(
        CharacterStageVisualSpec(
            rankIndex = 0,
            stageCode = "GODDESS_01_INITIATE",
            equipmentTierLabel = "Obsidian Athletic Tunic & Leather Wraps",
            visualProgressionNotes = "Foundational Goddess Ascension identity: matte charcoal sleeveless training tunic with Greek meander hem, wrapped dark leather forearm guards, bronze-buckled belt, and dark training trousers.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_0_initiate,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_0_initiate.jpg",
            assetFileName = "img_goddess_rank_0_initiate.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 68_017L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFD4AF37L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 1,
            stageCode = "GODDESS_02_RECRUIT",
            equipmentTierLabel = "Reinforced Leather Harness & Bronze Bracers",
            visualProgressionNotes = "Upgraded with a stitched dark-leather cross-strap chest harness, antique-bronze circular clasp, riveted leather forearm bracers, and strapped shin boots.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_1_recruit,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_1_recruit.jpg",
            assetFileName = "img_goddess_rank_1_recruit.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 73_348L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFC5A059L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 2,
            stageCode = "GODDESS_03_WARRIOR",
            equipmentTierLabel = "Tempered Bronze Pauldrons & War Greaves",
            visualProgressionNotes = "Layered matte-obsidian leather and hammered antique-bronze armored cuirass, sculpted bronze shoulder pauldrons, bronze-trimmed bracers, pleated battle tassets, and fitted bronze shin greaves.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_2_warrior,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_2_warrior.jpg",
            assetFileName = "img_goddess_rank_2_warrior.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 82_999L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFD4A44AL,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 3,
            stageCode = "GODDESS_04_VALKYRIE",
            equipmentTierLabel = "Valkyrie Wing-Relief Cuirass & Crimson Cloak",
            visualProgressionNotes = "Sculpted burnished-bronze and obsidian Valkyrie breastplate with wing-motif engraving, deep crimson cloak, layered obsidian-bronze tassets, and sculpted bronze greaves.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_3_valkyrie,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_3_valkyrie.jpg",
            assetFileName = "img_goddess_rank_3_valkyrie.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 96_512L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFB83232L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 4,
            stageCode = "GODDESS_05_TITANESS",
            equipmentTierLabel = "Forged Obsidian-Steel & Hammered Bronze Plate",
            visualProgressionNotes = "Heavy forged matte obsidian-steel and hammered bronze articulated armor with multi-layered pauldrons, armored gauntlets, crimson-lined tassets, and forge ember rim lighting.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_4_titaness,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_4_titaness.jpg",
            assetFileName = "img_goddess_rank_4_titaness.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 96_821L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFDC4C3EL,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 5,
            stageCode = "GODDESS_06_OLYMPIAN",
            equipmentTierLabel = "Laurel-Inlaid Olympian Bronze & Gold Armor",
            visualProgressionNotes = "Mythological Greek burnished bronze and brushed gold breastplate with olive-wreath laurel inlays, navy-gold pteruges skirt, gilded bracers, and Olympian greaves.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_5_olympian,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_5_olympian.jpg",
            assetFileName = "img_goddess_rank_5_olympian.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 112_854L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFF3B82F6L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 6,
            stageCode = "GODDESS_07_ASCENDANT",
            equipmentTierLabel = "Celestial Platinum & Emerald Aegis Plate",
            visualProgressionNotes = "Forged obsidian-and-platinum geometric Aegis armor inlaid with restrained luminous cyan and emerald seam filigree and cool atmospheric studio lighting.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_6_ascendant,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_6_ascendant.jpg",
            assetFileName = "img_goddess_rank_6_ascendant.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 111_763L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFF10B981L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 7,
            stageCode = "GODDESS_08_DEMIGODDESS",
            equipmentTierLabel = "Sculpted Ivory-Marble & Winged Gold Panoply",
            visualProgressionNotes = "Ivory-marble and burnished antique-gold classical panoply with Greek meander borders, winged golden shoulder pauldrons, and flowing ivory-gold ceremonial mantle.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_7_demigoddess,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_7_demigoddess.jpg",
            assetFileName = "img_goddess_rank_7_demigoddess.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 137_197L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFE6D5B8L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 8,
            stageCode = "GODDESS_09_GREEK_GODDESS",
            equipmentTierLabel = "Sovereign Obsidian & Radiant Gold Regalia",
            visualProgressionNotes = "Royal matte-obsidian sculpted breastplate crowned with embossed golden laurel wreaths and sunburst crest, solid-gold pauldrons, and gold-bordered sovereign cape.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_8_greek_goddess,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_8_greek_goddess.jpg",
            assetFileName = "img_goddess_rank_8_greek_goddess.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 122_979L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFF5C542L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 9,
            stageCode = "GODDESS_10_ETERNAL_LEGACY",
            equipmentTierLabel = "Celestial Obsidian-Platinum Sovereign Mantle",
            visualProgressionNotes = "Apex Goddess Ascension regalia uniting celestial obsidian plate, brushed platinum bevels, champagne-gold starlight laurel filigree, delicate golden laurel diadem, and flowing sovereign mantle.",
            dedicatedDrawableRes = R.drawable.img_goddess_rank_9_legacy,
            assetPath = "$DRAWABLE_DIR/img_goddess_rank_9_legacy.jpg",
            assetFileName = "img_goddess_rank_9_legacy.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 143_432L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = GODDESS_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFE5C17BL,
            deviceVerified = false
        )
    )

    val neutralStageSpecs: List<CharacterStageVisualSpec> = listOf(
        CharacterStageVisualSpec(
            rankIndex = 0,
            stageCode = "NEUTRAL_01_INITIATE",
            equipmentTierLabel = "Obsidian Visor Mask & Athletic Training Tunic",
            visualProgressionNotes = "Gender-neutral masked Vanguard Initiate wearing a smooth matte-obsidian visor mask with bronze seam, charcoal fitted training tunic, leather forearm wraps, and minimalist boots.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_0_initiate,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_0_initiate.jpg",
            assetFileName = "img_neutral_rank_0_initiate.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 66_296L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFD4AF37L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 1,
            stageCode = "NEUTRAL_02_RECRUIT",
            equipmentTierLabel = "Sentinel Visor & Reinforced Leather Harness",
            visualProgressionNotes = "Upgraded matte-obsidian sentinel helm with bronze brow seam, stitched cross-strap leather chest harness with antique-bronze clasp, riveted bracers, and strapped shin boots.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_1_recruit,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_1_recruit.jpg",
            assetFileName = "img_neutral_rank_1_recruit.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 78_356L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFC5A059L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 2,
            stageCode = "NEUTRAL_03_WARRIOR",
            equipmentTierLabel = "Tempered Bronze Chevron Plate & T-Visor Helm",
            visualProgressionNotes = "Forged obsidian T-visor helm with bronze edging, flat geometric chevron-plated bronze cuirass, single-tier hammered bronze pauldrons, armored gloves, and bronze greaves.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_2_warrior,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_2_warrior.jpg",
            assetFileName = "img_neutral_rank_2_warrior.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 88_635L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFD4A44AL,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 3,
            stageCode = "NEUTRAL_04_VANGUARD",
            equipmentTierLabel = "Crested Vanguard Armor & Crimson-Lined Cloak",
            visualProgressionNotes = "Crested obsidian-and-bronze sentinel helm, angular geometric obsidian breastplate with diamond insignia, crimson-lined charcoal vanguard cloak, and bronze-edged tassets.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_3_vanguard,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_3_vanguard.jpg",
            assetFileName = "img_neutral_rank_3_vanguard.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 104_944L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFB83232L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 4,
            stageCode = "NEUTRAL_05_TITAN",
            equipmentTierLabel = "Heavy Forged Obsidian-Steel Sentinel Plate",
            visualProgressionNotes = "Reinforced angular obsidian-steel sentinel helm, heavy multi-plate forged cuirass with hammered bronze rivets, crimson waist sash, and heavy articulated greaves.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_4_titan,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_4_titan.jpg",
            assetFileName = "img_neutral_rank_4_titan.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 97_441L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFDC4C3EL,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 5,
            stageCode = "NEUTRAL_06_OLYMPIAN",
            equipmentTierLabel = "Laurel-Engraved Burnished Bronze Olympian Plate",
            visualProgressionNotes = "Laurel-etched burnished bronze sentinel helm and geometric breastplate, crimson-lined mantle, navy-bronze tassets, and sculpted Olympian shin greaves.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_5_olympian,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_5_olympian.jpg",
            assetFileName = "img_neutral_rank_5_olympian.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 115_493L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFF3B82F6L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 6,
            stageCode = "NEUTRAL_07_ASCENDANT",
            equipmentTierLabel = "Platinum-Obsidian Aegis & Luminous Cyan Visor",
            visualProgressionNotes = "Faceted obsidian-and-brushed-platinum unisex sentinel armor with crisp glowing electric-cyan T-visor and restrained emerald-cyan filigree inlays.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_6_ascendant,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_6_ascendant.jpg",
            assetFileName = "img_neutral_rank_6_ascendant.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 115_092L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFF10B981L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 7,
            stageCode = "NEUTRAL_08_PARAGON",
            equipmentTierLabel = "Ivory-Marble & Winged Gold Paragon Panoply",
            visualProgressionNotes = "Crested ivory-marble sentinel helm, flat geometric marble-and-gold chestplate with diamond sunburst insignia, winged golden pauldrons, and flowing ivory ceremonial cape.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_7_paragon,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_7_paragon.jpg",
            assetFileName = "img_neutral_rank_7_paragon.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 148_830L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFE6D5B8L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 8,
            stageCode = "NEUTRAL_09_SOVEREIGN",
            equipmentTierLabel = "Sovereign Obsidian & Sunburst Gold Regalia",
            visualProgressionNotes = "Meander-crested matte-obsidian sentinel helm crowned with golden laurel and sunburst emblem, solid-gold pauldrons, gilded gauntlets, and gold-bordered sovereign cape.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_8_sovereign,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_8_sovereign.jpg",
            assetFileName = "img_neutral_rank_8_sovereign.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 146_907L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFF5C542L,
            deviceVerified = false
        ),
        CharacterStageVisualSpec(
            rankIndex = 9,
            stageCode = "NEUTRAL_10_ETERNAL_LEGACY",
            equipmentTierLabel = "Celestial Platinum-Obsidian Vanguard Mantle",
            visualProgressionNotes = "Apex Neutral Warrior regalia uniting crested celestial-obsidian sentinel helm, flat geometric champagne-gold starlight filigree cuirass, brushed platinum bevels, and flowing mantle.",
            dedicatedDrawableRes = R.drawable.img_neutral_rank_9_legacy,
            assetPath = "$DRAWABLE_DIR/img_neutral_rank_9_legacy.jpg",
            assetFileName = "img_neutral_rank_9_legacy.jpg",
            imageWidthPx = 896,
            imageHeightPx = 1200,
            fileSizeBytes = 157_151L,
            basePresentationType = CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION,
            assetSource = NEUTRAL_SOURCE,
            assetLicense = ASSET_LICENSE,
            accentHex = 0xFFE5C17BL,
            deviceVerified = false
        )
    )

    val all30StageSpecs: List<CharacterStageVisualSpec>
        get() = stageSpecs + goddessStageSpecs + neutralStageSpecs

    val totalBundledBytes: Long
        get() = stageSpecs.sumOf { it.fileSizeBytes }

    val totalAllStylesBundledBytes: Long
        get() = all30StageSpecs.sumOf { it.fileSizeBytes }

    fun stageSpecsForStyle(
        appearanceStyle: AscensionEngine.CharacterAppearanceStyle
    ): List<CharacterStageVisualSpec> = when (appearanceStyle) {
        AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION -> stageSpecs
        AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION -> goddessStageSpecs
        AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR -> neutralStageSpecs
    }

    fun specForRankIndex(
        rankIndex: Int,
        appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
    ): CharacterStageVisualSpec {
        val list = stageSpecsForStyle(appearanceStyle)
        return list.getOrElse(rankIndex.coerceIn(0, list.lastIndex)) { list.first() }
    }

    const val GODDESS_HERO_FILE_NAME = "img_goddess_ascension_hero.jpg"
    const val NEUTRAL_HERO_FILE_NAME = "img_neutral_warrior_hero.jpg"

    /** Reference identity portraits preserved from Phase 5.6 alongside the full 30-artwork 10-rank progression. */
    @DrawableRes
    fun styleHeroPortraitRes(appearanceStyle: AscensionEngine.CharacterAppearanceStyle): Int = when (appearanceStyle) {
        AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION -> R.drawable.img_warrior_greekgod_1796558850512
        AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION -> R.drawable.img_goddess_ascension_hero
        AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR -> R.drawable.img_neutral_warrior_hero
    }

    /**
     * Resolves the honest, graphics-tier-aware presentation plan for [rankIndex] and [appearanceStyle].
     * All three character styles now bundle complete, distinct 10-stage 2D progression illustrations
     * (30 total bundled artworks: 10 preserved God Ascension + 10 Goddess Ascension + 10 Neutral Warrior).
     * Guarantees zero native Filament 3D initialization for 2D character illustrations,
     * and disables ambient lighting/interactive motion in Performance Mode or Reduced Motion.
     */
    fun resolvePresentation(
        rankIndex: Int,
        graphicsQuality: AscensionGraphicsQuality,
        reducedMotion: Boolean,
        appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
    ): CharacterStageRenderPlan = resolvePresentationForSpec(
        spec = specForRankIndex(rankIndex, appearanceStyle),
        graphicsQuality = graphicsQuality,
        reducedMotion = reducedMotion,
        appearanceStyle = appearanceStyle
    )

    /**
     * Deterministic resolver accepting an explicit [CharacterStageVisualSpec], allowing clean
     * fallback handling if an asset resource is unavailable.
     */
    fun resolvePresentationForSpec(
        spec: CharacterStageVisualSpec,
        graphicsQuality: AscensionGraphicsQuality,
        reducedMotion: Boolean,
        appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
    ): CharacterStageRenderPlan {
        val hasDedicatedArt = spec.dedicatedDrawableRes != null
        val fallbackRes = when (appearanceStyle) {
            AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION -> R.drawable.img_warrior_initiate_1796556954491
            AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION -> R.drawable.img_goddess_rank_0_initiate
            AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR -> R.drawable.img_neutral_rank_0_initiate
        }
        val displayRes = spec.dedicatedDrawableRes ?: fallbackRes
        val allowMotion = !reducedMotion && graphicsQuality != AscensionGraphicsQuality.PERFORMANCE
        val allowAmbient = allowMotion && graphicsQuality.enableAmbientEffects
        val allowEnhancedAtmosphere = allowMotion && graphicsQuality == AscensionGraphicsQuality.ULTRA

        val resolvedType = when {
            !hasDedicatedArt -> CharacterAssetPresentationType.CONCEPT_PLACEHOLDER
            !allowMotion -> CharacterAssetPresentationType.STATIC_2D_ILLUSTRATION
            else -> CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION
        }

        val rankName = AscensionEngine.rankDisplayName(spec.rankIndex, appearanceStyle).uppercase()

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
