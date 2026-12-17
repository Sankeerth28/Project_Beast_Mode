package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.core.AscensionRpgEngine
import com.example.data.BeastRepository
import com.example.data.db.*
import com.example.ui.character.Character3DAnimationClip
import com.example.ui.character.Character3DAssetManifest
import com.example.ui.character.CharacterChamberRenderMode
import com.example.ui.character.CharacterCosmeticLoadout
import com.example.ui.theme.AscensionGraphicsQuality
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase7Living3DCharacterAndRpgTest {

    private lateinit var db: BeastDatabase
    private lateinit var repo: BeastRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = BeastRepository(db.dao(), db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun allThree3DCharacterGlbs_existWithValidHeader21Joints11EquipNodesAnd9Clips() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val styles = AscensionEngine.CharacterAppearanceStyle.entries
        assertEquals(3, styles.size)

        styles.forEach { style ->
            val spec = Character3DAssetManifest.specForStyle(style)
            val bytes = context.assets.open(spec.assetPath).use { it.readBytes() }
            assertTrue("${spec.assetPath} should be > 50 KB", bytes.size > 50_000)

            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("glTF magic", 0x46546C67, bb.int)
            assertEquals("glTF version 2", 2, bb.int)
            assertEquals("glTF total length", bytes.size, bb.int)

            val jsonChunkLen = bb.int
            assertEquals("JSON chunk type", 0x4E4F534A, bb.int)
            val jsonBytes = ByteArray(jsonChunkLen)
            bb.get(jsonBytes)
            val gltf = JSONObject(String(jsonBytes, Charsets.UTF_8))

            val skins = gltf.getJSONArray("skins")
            assertEquals(1, skins.length())
            assertEquals(21, skins.getJSONObject(0).getJSONArray("joints").length())

            val anims = gltf.getJSONArray("animations")
            assertEquals(9, anims.length())
            val clipNames = (0 until anims.length()).map { anims.getJSONObject(it).getString("name") }
            Character3DAnimationClip.entries.forEach { expectedClip ->
                assertEquals(expectedClip.clipName, clipNames[expectedClip.clipIndex])
            }

            val nodes = gltf.getJSONArray("nodes")
            val nodeNames = (0 until nodes.length()).map { nodes.getJSONObject(it).optString("name") }.toSet()
            Character3DAssetManifest.ALL_EQUIPMENT_NODES.forEach { equipNode ->
                assertTrue("${spec.assetPath} missing $equipNode", equipNode in nodeNames)
            }
        }
    }

    @Test
    fun visualAppearance_evolvesEquipmentAcrossAll10RanksAndAppliesCosmeticOverridesLive() {
        val rank0 = Character3DAssetManifest.resolveVisualAppearance(0, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION)
        val rank3 = Character3DAssetManifest.resolveVisualAppearance(3, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION)
        val rank9 = Character3DAssetManifest.resolveVisualAppearance(9, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION)

        assertEquals(setOf(Character3DAssetManifest.NODE_PEDESTAL), rank0.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_CHESTPLATE in rank3.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_CAPE in rank3.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_CROWN in rank9.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_AURA_RING in rank9.activeEquipmentNodes)

        // Live cosmetic loadout override toggles aura & cape without changing rank
        val customized = Character3DAssetManifest.resolveVisualAppearance(
            rankIndex = 1,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION,
            loadout = CharacterCosmeticLoadout(
                armorFinishId = "armor_obsidian_gold",
                auraColorId = "aura_electric_lime",
                capeStyleId = "cape_crimson_spartan"
            )
        )
        assertTrue(Character3DAssetManifest.NODE_AURA_RING in customized.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_CAPE in customized.activeEquipmentNodes)
        assertEquals(0.14f, customized.armorPrimaryRgb[0], 0.01f)
    }

    @Test
    fun renderModePolicy_honorsPerformanceReducedMotionAndGpuFallback() {
        assertTrue(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                reducedMotion = false,
                gpuFallbackTriggered = false
            )
        )
        assertFalse(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
                reducedMotion = false,
                gpuFallbackTriggered = false
            )
        )
        assertFalse(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.ULTRA,
                reducedMotion = true,
                gpuFallbackTriggered = false
            )
        )
        assertFalse(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                reducedMotion = false,
                gpuFallbackTriggered = true
            )
        )
    }

    @Test
    fun virtualRpgAttributes_zeroPenaltyDuringMedicalRestPregnancyOrEdSupport() {
        val today = "2026-12-15"
        val (injuryAttrs, injuryReason) = AscensionRpgEngine.computeVirtualAttributes(
            sessions = emptyList(),
            prs = emptyList(),
            foodLogs = emptyList(),
            waterLogs = emptyList(),
            sleepLogs = emptyList(),
            stepLogs = emptyList(),
            cardioSessions = emptyList(),
            recoveryLogs = emptyList(),
            habitLogs = emptyList(),
            lifecycleLogs = emptyList(),
            activeDiscomfortReports = listOf(
                BodyDiscomfortReportEntity(
                    localDate = today,
                    bodyRegion = "LOWER_BACK",
                    reportKind = "PAIN",
                    severity = 4,
                    isActive = true
                )
            ),
            womensPrefs = null,
            personalization = null,
            goals = FitnessGoalsEntity(),
            todayIso = today
        )
        assertEquals(7, injuryAttrs.size)
        assertNotNull(injuryReason)
        assertTrue(injuryAttrs.all { it.restProtected && it.score >= 55 && it.isNonClinicalGameplayMetric })

        val (edAttrs, edReason) = AscensionRpgEngine.computeVirtualAttributes(
            sessions = emptyList(),
            prs = emptyList(),
            foodLogs = emptyList(),
            waterLogs = emptyList(),
            sleepLogs = emptyList(),
            stepLogs = emptyList(),
            cardioSessions = emptyList(),
            recoveryLogs = emptyList(),
            habitLogs = emptyList(),
            lifecycleLogs = emptyList(),
            activeDiscomfortReports = emptyList(),
            womensPrefs = null,
            personalization = UserPersonalizationProfileEntity(safetyFlagsCsv = "ED_SUPPORT"),
            goals = FitnessGoalsEntity(),
            todayIso = today
        )
        assertNotNull(edReason)
        val fuelAttr = edAttrs.first { it.key == "nutrition_adherence" }
        assertTrue("ED support softens fuel adherence with zero guilt", fuelAttr.score >= 60)
    }

    @Test
    fun rpgRewardCoordinator_isIdempotentAndReversibleViaUndo() = runBlocking {
        repo.ensurePhase7RpgSeeded("2026-12-15")
        val firstAward = repo.awardIdempotentRpgReward(
            sourceType = "QUEST",
            sourceRefId = "daily_hydration_2026-12-15",
            xpAwarded = 40,
            cosmeticAwardedId = "aura_electric_lime",
            reactionClip = "victory_celebration",
            description = "Hydration quest",
            localDate = "2026-12-15"
        )
        val duplicateAward = repo.awardIdempotentRpgReward(
            sourceType = "QUEST",
            sourceRefId = "daily_hydration_2026-12-15",
            xpAwarded = 40,
            cosmeticAwardedId = "aura_electric_lime",
            reactionClip = "victory_celebration",
            description = "Hydration quest",
            localDate = "2026-12-15"
        )
        assertTrue(firstAward)
        assertFalse("Duplicate reward event must be rejected", duplicateAward)
        assertEquals(40, db.dao().getXpTransactionsOnce().sumOf { it.xpAmount })

        val eventId = AscensionRpgEngine.buildIdempotentRewardEventId("QUEST", "daily_hydration_2026-12-15")
        repo.undoRpgRewardEvent(eventId)
        assertEquals(0, db.dao().getXpTransactionsOnce().sumOf { it.xpAmount })
        assertTrue(db.dao().getRpgRewardEventById(eventId)?.undone == true)
    }

    @Test
    fun skillTreeQuestsAndPausableCampaigns_persistAndNeverLockCoreFeatures() = runBlocking {
        repo.ensurePhase7RpgSeeded("2026-12-15")
        val nodes = db.dao().getSkillTreeNodesOnce()
        assertEquals(18, nodes.size)
        assertEquals(6, nodes.map { it.branch }.distinct().size)

        val campaigns = db.dao().getRpgCampaignsOnce()
        assertEquals(6, campaigns.size)

        val paused = repo.toggleCampaignActiveOrPaused("camp_discipline", pause = true, todayIso = "2026-12-15")
        assertTrue(paused?.isPaused == true)

        val resumed = repo.toggleCampaignActiveOrPaused("camp_discipline", pause = false, todayIso = "2026-12-15")
        assertTrue(resumed?.isPaused == false)

        val quests = db.dao().getRpgQuestsOnce().filter { it.status == "ACTIVE" }
        assertTrue(quests.isNotEmpty())
        val firstQuest = quests.first()
        val swapped = repo.replaceRpgQuest(firstQuest.questId, "2026-12-15")
        assertNotNull(swapped)
        assertEquals("ACTIVE", swapped?.status)
    }
}
