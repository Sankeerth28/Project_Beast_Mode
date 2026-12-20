package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.InBodyScannerEngine as Scanner
import com.example.core.InBodyScannerEngine.DataSource
import com.example.core.InBodyScannerEngine.SegmentalRegion
import com.example.data.BeastRepository
import com.example.data.ai.BeastCoachEngine
import com.example.data.ai.CoachContextSnapshot
import com.example.data.backup.BackupExportManager
import com.example.data.db.BeastDatabase
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.ui.scanner.InBodyDocumentPipeline
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InBodyPrivacyTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val fixture = """
        Name: Synthetic Canary
        Patient ID: TEST-XY-4481
        DOB: 2001-09-08
        +1 (202) 555-0143
        Example Unlabelled
        ZX-9988-Q
        synthetic@example.invalid
        InBody 570
        Test Date: 2025-04-03
        Weight (kg) 72.5
        Segmental Lean Analysis
        Left Arm 3.2 kg 101% Normal
        Segmental Fat Analysis
        Right Leg 2.4 kg 102% Normal
        Body Composition History
        2024-01-01 2024-02-01
        Weight 70.1 71.2
    """.trimIndent()

    private fun assertNoIdentifiers(value: String) {
        listOf("Synthetic", "Canary", "TEST-XY", "2001-09-08", "555-0143", "Unlabelled",
            "ZX-9988", "example.invalid").forEach { assertFalse(value.contains(it, ignoreCase = true)) }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun localGalleryAndCameraDecodeTheSameSyntheticBytes() {
        val file = File.createTempFile("fixture", ".png", context.cacheDir)
        try {
            val image = Bitmap.createBitmap(32, 16, Bitmap.Config.ARGB_8888)
            file.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val camera = requireNotNull(InBodyDocumentPipeline.decodeOrientedBitmap(file))
            assertEquals(32, camera.width)
            assertEquals(16, camera.height)
            val (gallery, hash) = InBodyDocumentPipeline.decodeOrientedBitmap(context, Uri.fromFile(file))
            assertNotNull(gallery)
            assertEquals(camera.width, gallery!!.width)
            assertEquals(camera.height, gallery.height)
            assertEquals(Scanner.sha256Hex(file.readBytes()), hash)
        } finally {
            file.delete()
        }
    }

    @Test fun malformedPdfErrorsDoNotEchoContentsOrFileNames() = runBlocking {
        val file = File.createTempFile("Synthetic", ".pdf", context.cacheDir)
        try {
            for (payload in listOf(fixture, "%PDF-1.7\n/Encrypt\n" + fixture)) {
                file.writeText(payload)
                val error = InBodyDocumentPipeline.extractPdfDocument(context, Uri.fromFile(file))
                assertTrue(error is InBodyDocumentPipeline.PdfExtractionResult.Error)
                assertNoIdentifiers((error as InBodyDocumentPipeline.PdfExtractionResult.Error).message)
            }
        } finally {
            file.delete()
        }
    }

    @Test fun everyImportUsesLocalFieldsWithoutFreeText() {
        for (source in DataSource.entries.filterNot { it == DataSource.MANUAL }) {
            val draft = Scanner.parseOcrText(fixture, source)
            assertEquals("2025-04-03", draft.testDate)
            assertEquals(72.5, draft.weightKg!!, 0.01)
            assertTrue(draft.aiAssistedFields.isEmpty())
            assertNoIdentifiers(draft.sanitizedOcrText)
            assertNoIdentifiers(requireNotNull(Scanner.draftToEntity(draft)).toString())
        }
    }

    @Test fun missingMeasurementCannotBorrowPatientNumberOrHistory() {
        val draft = Scanner.parseOcrText(
            "Weight (kg)\nPatient ID: 83\nDOB\n2001-09-08\nBody Composition History\nWeight 81.0",
            DataSource.PDF_TEXT_OCR, fallbackDateIso = "2025-02-01"
        )
        assertNull(draft.weightKg)
        assertNull(Scanner.draftToEntity(draft))
        assertEquals("2025-02-01", draft.testDate)
        assertEquals(81.0, draft.historicalSeries.single().weightKg!!, 0.01)
    }

    @Test fun mixedHeaderAndUnlabelledDateDoNotOverrideExplicitTestDate() {
        val draft = Scanner.parseOcrText(
            "2001-09-08\nPatient ID: 83 DOB: 2001-09-08 Test Date: 2025-04-03\nName: Synthetic Weight (kg) 72.5",
            DataSource.GALLERY_OCR
        )
        assertEquals("2025-04-03", draft.testDate)
        assertEquals(72.5, draft.weightKg!!, 0.01)
        assertNoIdentifiers(draft.sanitizedOcrText)
    }

    @Test fun malformedAndAmbiguousInputStaysLocalAndEditable() {
        for (text in listOf("", "\u0000??\r\nWeight --.-\nSynthetic", "Weight (kg) (56.8~76.8)\nZX-9988-Q")) {
            val draft = Scanner.parseOcrText(text, DataSource.SCREENSHOT_OCR)
            assertNoIdentifiers(draft.sanitizedOcrText)
            assertTrue(draft.aiAssistedFields.isEmpty())
            assertNull(Scanner.draftToEntity(draft))
            val reviewed = Scanner.validateAndDerive(draft.copy(weightKg = 67.5))
            assertEquals(67.5, requireNotNull(Scanner.draftToEntity(reviewed)).weightKg, 0.01)
        }
    }

    @Test fun reviewedMetricsAndHistoryRoundTripWithoutOcrOrAttachment() = runBlocking {
        ShadowLog.clear()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java).allowMainThreadQueries().build()
        val restored = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java).allowMainThreadQueries().build()
        try {
            val draft = Scanner.parseOcrText(fixture, DataSource.CAMERA_OCR)
            val edited = Scanner.validateAndDerive(draft.copy(weightKg = 72.8))
            val report = requireNotNull(Scanner.draftToEntity(edited))
            val service = BeastCentralLoggingService(context, BeastRepository(db.dao(), db))
            assertTrue(service.saveInBodyScanAtomic(report).success)
            assertTrue(db.dao().getMeasurementsOnce().isEmpty())
            val feedback = WidgetPreferencesStore.getLastFeedback(context)
            assertFalse(feedback.contains(report.testDate))
            assertFalse(feedback.contains(report.deviceName))
            val json = BackupExportManager.exportFullBackupJson(db.dao(), false)
            assertNoIdentifiers(json)
            assertFalse(json.contains("[REDACTED_IDENTIFIER]"))
            assertTrue(BackupExportManager.restoreBackupJson(restored.dao(), json, restored).success)
            val row = restored.dao().getInBodyReportsOnce().single()
            assertNull(row.photoPath)
            val result = Scanner.entityToDraft(row)
            assertEquals(72.8, result.weightKg!!, 0.01)
            assertEquals(3.2, result.segmentalLean.getValue(SegmentalRegion.LEFT_ARM).kg!!, 0.01)
            assertEquals(2.4, result.segmentalFat.getValue(SegmentalRegion.RIGHT_LEG).kg!!, 0.01)
            assertEquals(listOf(70.1, 71.2), result.historicalSeries.map { it.weightKg })
            ShadowLog.getLogs().forEach { entry ->
                assertNoIdentifiers(entry.msg.orEmpty())
                assertNoIdentifiers(entry.throwable?.stackTraceToString().orEmpty())
            }
        } finally {
            db.close()
            restored.close()
        }
    }

    @Test fun bothCloudBackupPoliciesExcludeActualAttachmentDirectoryAndDatabase() {
        for (resource in listOf(R.xml.backup_rules, R.xml.data_extraction_rules)) {
            val exclusions = mutableSetOf<Pair<String, String>>()
            context.resources.getXml(resource).use { xml ->
                var cloud = resource == R.xml.backup_rules
                while (xml.next() != XmlPullParser.END_DOCUMENT) {
                    if (xml.eventType != XmlPullParser.START_TAG) continue
                    when (xml.name) {
                        "cloud-backup" -> cloud = true
                        "device-transfer" -> cloud = false
                        "exclude" -> if (cloud) exclusions.add(
                            xml.getAttributeValue(null, "domain") to xml.getAttributeValue(null, "path")
                        )
                    }
                }
            }
            assertTrue(("file" to "inbody_scans") in exclusions)
            assertTrue(("database" to ".") in exclusions)
        }
    }

    @Test fun coachFormatterOmitsIdentityAndOfflineReportFieldsEvenWhenSharing() {
        val context = CoachContextSnapshot(
            userName = "Synthetic Canary", todayCalories = 0.0, calorieTarget = 2000,
            todayProteinG = 0.0, proteinMinG = 60, proteinTargetG = 80, todayWaterMl = 0,
            waterTargetMl = 2000, todaySteps = 0, stepsTarget = 5000, recentAvgSleepHours = null,
            latestWeightKg = null, rolling7dWeightKg = null, prev7dWeightKg = null, latestWaistCm = null,
            workoutsThisWeek = 0, workoutsTarget = 3, disciplineScore = 0, disciplineLabel = "Test",
            monthSpentInr = 0.0, monthlyBudgetInr = 0.0, disposableIncomeInr = 0.0,
            latestVisceralFat = 17, latestWhr = 0.937, prCount = 0, isFirstTwoWeeksRampUp = false
        )
        val coach = BeastCoachEngine()
        assertEquals("", coach.formatAuthorizedPromptContextForVerification(context, false))
        val summary = coach.formatAuthorizedPromptContextForVerification(context, true)
        assertNoIdentifiers(summary)
        assertEquals(summary, coach.formatAuthorizedPromptContextForVerification(
            context.copy(userName = "Other", latestVisceralFat = null, latestWhr = null), true
        ))
    }
}
