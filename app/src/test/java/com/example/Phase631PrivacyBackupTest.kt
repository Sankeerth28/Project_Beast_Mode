package com.example
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.*
import com.example.data.db.*
import com.example.data.backup.BackupExportManager as Backup
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase631PrivacyBackupTest {
 private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
 private fun memory() = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java).allowMainThreadQueries().build()
 @Test fun upgrade() = runBlocking {
  val name = "synthetic-sync.db"
  val db = Room.databaseBuilder(context,BeastDatabase::class.java,name).allowMainThreadQueries().build()
  db.dao().insertInBodyReport(InBodyReportEntity(testDate="2025-01-01",weightKg=71.0))
  val raw=db.openHelper.writableDatabase
  raw.execSQL("DROP TABLE exercise_timer_states")
  raw.execSQL("ALTER TABLE app_settings RENAME TO old_app_settings")
  raw.execSQL("CREATE TABLE IF NOT EXISTS `app_settings` (`id` INTEGER NOT NULL, `darkTheme` INTEGER NOT NULL, `aiCoachEnabled` INTEGER NOT NULL, `aiConsentGranted` INTEGER NOT NULL, `aiShareSummaryLogs` INTEGER NOT NULL, `gamificationEnabled` INTEGER NOT NULL, `hiddenDashboardCardsCsv` TEXT NOT NULL, `dashboardCardOrderCsv` TEXT NOT NULL, `remindersEnabled` INTEGER NOT NULL, `aiDailyRequestDate` TEXT NOT NULL, `aiDailyRequestCount` INTEGER NOT NULL, `aiDailyCap` INTEGER NOT NULL, `healthConnectEnabled` INTEGER NOT NULL, `selectedThemeId` TEXT NOT NULL, `motivationStyle` TEXT NOT NULL, `dailySplashEnabled` INTEGER NOT NULL, `lastSplashDate` TEXT NOT NULL, `reducedMotion` INTEGER NOT NULL, `rankUpSoundEnabled` INTEGER NOT NULL, `rankUpHapticsEnabled` INTEGER NOT NULL, `biometricLockEnabled` INTEGER NOT NULL, `privacyHideWeight` INTEGER NOT NULL, `privacyHideNutrition` INTEGER NOT NULL, `privacyHideFinance` INTEGER NOT NULL, `privacyHidePhotos` INTEGER NOT NULL, `privacyHideJournal` INTEGER NOT NULL, `widgetPrivacyHideWeight` INTEGER NOT NULL, `widgetPrivacyHideNutrition` INTEGER NOT NULL, `widgetPrivacyHideFinance` INTEGER NOT NULL, `quietHoursStartHour` INTEGER NOT NULL, `quietHoursEndHour` INTEGER NOT NULL, `maxDailyNotifications` INTEGER NOT NULL, `notificationSoundEnabled` INTEGER NOT NULL, `notificationVibrateEnabled` INTEGER NOT NULL, `comebackThresholdDays` INTEGER NOT NULL, `aiMealPhotoEnabled` INTEGER NOT NULL, `aiMealPhotoConsent` INTEGER NOT NULL, `lastHealthConnectSyncMs` INTEGER NOT NULL, `customRankThresholdsCsv` TEXT NOT NULL, `selectedEmblemStyle` TEXT NOT NULL, `selectedTitleOverride` TEXT NOT NULL, `widgetThemeId` TEXT NOT NULL, `cultLocationReminderEnabled` INTEGER NOT NULL, `cultLocationRadiusMeters` INTEGER NOT NULL, `widgetPrivacyHideCultValue` INTEGER NOT NULL, `lastHealthConnectOriginsCsv` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
  raw.execSQL("INSERT INTO app_settings (`id`, `darkTheme`, `aiCoachEnabled`, `aiConsentGranted`, `aiShareSummaryLogs`, `gamificationEnabled`, `hiddenDashboardCardsCsv`, `dashboardCardOrderCsv`, `remindersEnabled`, `aiDailyRequestDate`, `aiDailyRequestCount`, `aiDailyCap`, `healthConnectEnabled`, `selectedThemeId`, `motivationStyle`, `dailySplashEnabled`, `lastSplashDate`, `reducedMotion`, `rankUpSoundEnabled`, `rankUpHapticsEnabled`, `biometricLockEnabled`, `privacyHideWeight`, `privacyHideNutrition`, `privacyHideFinance`, `privacyHidePhotos`, `privacyHideJournal`, `widgetPrivacyHideWeight`, `widgetPrivacyHideNutrition`, `widgetPrivacyHideFinance`, `quietHoursStartHour`, `quietHoursEndHour`, `maxDailyNotifications`, `notificationSoundEnabled`, `notificationVibrateEnabled`, `comebackThresholdDays`, `aiMealPhotoEnabled`, `aiMealPhotoConsent`, `lastHealthConnectSyncMs`, `customRankThresholdsCsv`, `selectedEmblemStyle`, `selectedTitleOverride`, `widgetThemeId`, `cultLocationReminderEnabled`, `cultLocationRadiusMeters`, `widgetPrivacyHideCultValue`, `lastHealthConnectOriginsCsv`, `updatedAt`) SELECT `id`, `darkTheme`, `aiCoachEnabled`, `aiConsentGranted`, `aiShareSummaryLogs`, `gamificationEnabled`, `hiddenDashboardCardsCsv`, `dashboardCardOrderCsv`, `remindersEnabled`, `aiDailyRequestDate`, `aiDailyRequestCount`, `aiDailyCap`, `healthConnectEnabled`, `selectedThemeId`, `motivationStyle`, `dailySplashEnabled`, `lastSplashDate`, `reducedMotion`, `rankUpSoundEnabled`, `rankUpHapticsEnabled`, `biometricLockEnabled`, `privacyHideWeight`, `privacyHideNutrition`, `privacyHideFinance`, `privacyHidePhotos`, `privacyHideJournal`, `widgetPrivacyHideWeight`, `widgetPrivacyHideNutrition`, `widgetPrivacyHideFinance`, `quietHoursStartHour`, `quietHoursEndHour`, `maxDailyNotifications`, `notificationSoundEnabled`, `notificationVibrateEnabled`, `comebackThresholdDays`, `aiMealPhotoEnabled`, `aiMealPhotoConsent`, `lastHealthConnectSyncMs`, `customRankThresholdsCsv`, `selectedEmblemStyle`, `selectedTitleOverride`, `widgetThemeId`, `cultLocationReminderEnabled`, `cultLocationRadiusMeters`, `widgetPrivacyHideCultValue`, `lastHealthConnectOriginsCsv`, `updatedAt` FROM old_app_settings")
  raw.execSQL("DROP TABLE old_app_settings")
  raw.execSQL("ALTER TABLE inbody_reports RENAME TO old_inbody_reports")
  raw.execSQL("CREATE TABLE IF NOT EXISTS `inbody_reports` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `testDate` TEXT NOT NULL, `testTime` TEXT NOT NULL, `deviceName` TEXT NOT NULL, `isConfirmed` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `heightCm` REAL, `bmi` REAL, `bodyFatPct` REAL, `fatMassKg` REAL, `skeletalMuscleKg` REAL, `fatFreeMassKg` REAL, `totalBodyWaterL` REAL, `bodyProteinKg` REAL, `mineralsKg` REAL, `bmrKcal` INTEGER, `recommendedCalories` INTEGER, `inBodyScore` INTEGER, `waistHipRatio` REAL, `visceralFatLevel` INTEGER, `smi` REAL, `obesityDegreePct` INTEGER, `targetWeightKg` REAL, `suggestedFatReductionKg` REAL, `suggestedMuscleAdjustmentKg` REAL, `segLeanLeftArm` REAL, `segLeanRightArm` REAL, `segLeanTrunk` REAL, `segLeanLeftLeg` REAL, `segLeanRightLeg` REAL, `segFatLeftArm` REAL, `segFatRightArm` REAL, `segFatTrunk` REAL, `segFatLeftLeg` REAL, `segFatRightLeg` REAL, `photoPath` TEXT, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
  raw.execSQL("INSERT INTO inbody_reports (`id`, `testDate`, `testTime`, `deviceName`, `isConfirmed`, `weightKg`, `heightCm`, `bmi`, `bodyFatPct`, `fatMassKg`, `skeletalMuscleKg`, `fatFreeMassKg`, `totalBodyWaterL`, `bodyProteinKg`, `mineralsKg`, `bmrKcal`, `recommendedCalories`, `inBodyScore`, `waistHipRatio`, `visceralFatLevel`, `smi`, `obesityDegreePct`, `targetWeightKg`, `suggestedFatReductionKg`, `suggestedMuscleAdjustmentKg`, `segLeanLeftArm`, `segLeanRightArm`, `segLeanTrunk`, `segLeanLeftLeg`, `segLeanRightLeg`, `segFatLeftArm`, `segFatRightArm`, `segFatTrunk`, `segFatLeftLeg`, `segFatRightLeg`, `photoPath`, `notes`, `createdAt`) SELECT `id`, `testDate`, `testTime`, `deviceName`, `isConfirmed`, `weightKg`, `heightCm`, `bmi`, `bodyFatPct`, `fatMassKg`, `skeletalMuscleKg`, `fatFreeMassKg`, `totalBodyWaterL`, `bodyProteinKg`, `mineralsKg`, `bmrKcal`, `recommendedCalories`, `inBodyScore`, `waistHipRatio`, `visceralFatLevel`, `smi`, `obesityDegreePct`, `targetWeightKg`, `suggestedFatReductionKg`, `suggestedMuscleAdjustmentKg`, `segLeanLeftArm`, `segLeanRightArm`, `segLeanTrunk`, `segLeanLeftLeg`, `segLeanRightLeg`, `segFatLeftArm`, `segFatRightArm`, `segFatTrunk`, `segFatLeftLeg`, `segFatRightLeg`, `photoPath`, `notes`, `createdAt` FROM old_inbody_reports")
  raw.execSQL("DROP TABLE old_inbody_reports")
  raw.execSQL("CREATE INDEX IF NOT EXISTS `index_inbody_reports_testDate` ON `inbody_reports` (`testDate`)")
  raw.execSQL("ALTER TABLE exercise_library RENAME TO old_exercise_library")
  raw.execSQL("CREATE TABLE IF NOT EXISTS `exercise_library` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `primaryMuscle` TEXT NOT NULL, `secondaryMuscles` TEXT NOT NULL, `equipment` TEXT NOT NULL, `loadType` TEXT NOT NULL, `isCompound` INTEGER NOT NULL, `defaultRestSec` INTEGER NOT NULL, `techniqueCues` TEXT NOT NULL, `commonMistakes` TEXT NOT NULL, `safetyNotes` TEXT NOT NULL, `alternatives` TEXT NOT NULL, `isCustom` INTEGER NOT NULL, PRIMARY KEY(`id`))")
  raw.execSQL("INSERT INTO exercise_library (`id`, `name`, `primaryMuscle`, `secondaryMuscles`, `equipment`, `loadType`, `isCompound`, `defaultRestSec`, `techniqueCues`, `commonMistakes`, `safetyNotes`, `alternatives`, `isCustom`) SELECT `id`, `name`, `primaryMuscle`, `secondaryMuscles`, `equipment`, `loadType`, `isCompound`, `defaultRestSec`, `techniqueCues`, `commonMistakes`, `safetyNotes`, `alternatives`, `isCustom` FROM old_exercise_library")
  raw.execSQL("DROP TABLE old_exercise_library")
  raw.execSQL("ALTER TABLE workout_sets RENAME TO old_workout_sets")
  raw.execSQL("CREATE TABLE IF NOT EXISTS `workout_sets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `exerciseId` TEXT NOT NULL, `exerciseName` TEXT NOT NULL, `primaryMuscle` TEXT NOT NULL, `loadType` TEXT NOT NULL, `exerciseOrder` INTEGER NOT NULL, `setNumber` INTEGER NOT NULL, `isWarmup` INTEGER NOT NULL, `targetRepMin` INTEGER NOT NULL, `targetRepMax` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, `rir` INTEGER, `isCompleted` INTEGER NOT NULL, `isPr` INTEGER NOT NULL, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
  raw.execSQL("INSERT INTO workout_sets (`id`, `sessionId`, `exerciseId`, `exerciseName`, `primaryMuscle`, `loadType`, `exerciseOrder`, `setNumber`, `isWarmup`, `targetRepMin`, `targetRepMax`, `weightKg`, `reps`, `rir`, `isCompleted`, `isPr`, `notes`, `timestamp`) SELECT `id`, `sessionId`, `exerciseId`, `exerciseName`, `primaryMuscle`, `loadType`, `exerciseOrder`, `setNumber`, `isWarmup`, `targetRepMin`, `targetRepMax`, `weightKg`, `reps`, `rir`, `isCompleted`, `isPr`, `notes`, `timestamp` FROM old_workout_sets")
  raw.execSQL("DROP TABLE old_workout_sets")
  raw.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_sessionId` ON `workout_sets` (`sessionId`)")
  raw.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_exerciseId` ON `workout_sets` (`exerciseId`)")
  raw.execSQL("ALTER TABLE personal_records RENAME TO old_personal_records")
  raw.execSQL("CREATE TABLE IF NOT EXISTS `personal_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `exerciseId` TEXT NOT NULL, `exerciseName` TEXT NOT NULL, `loadType` TEXT NOT NULL, `recordType` TEXT NOT NULL, `value` REAL NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, `localDate` TEXT NOT NULL, `sessionId` INTEGER NOT NULL)")
  raw.execSQL("INSERT INTO personal_records (`id`, `exerciseId`, `exerciseName`, `loadType`, `recordType`, `value`, `weightKg`, `reps`, `localDate`, `sessionId`) SELECT `id`, `exerciseId`, `exerciseName`, `loadType`, `recordType`, `value`, `weightKg`, `reps`, `localDate`, `sessionId` FROM old_personal_records")
  raw.execSQL("DROP TABLE old_personal_records")
  raw.execSQL("CREATE INDEX IF NOT EXISTS `index_personal_records_exerciseId` ON `personal_records` (`exerciseId`)")
  raw.execSQL("DROP TABLE room_master_table")
  raw.version=8
  db.close()
  val next=Room.databaseBuilder(context,BeastDatabase::class.java,name).allowMainThreadQueries().addMigrations(*BeastDatabase.ALL_MIGRATIONS).build()
  val row=next.dao().getInBodyReportsOnce().single()
  assertEquals(71.0,row.weightKg,0.001)
  assertEquals("MANUAL",row.dataSource)
  assertEquals(9,next.openHelper.writableDatabase.version)
  next.close()
 }
 @Test fun backup() = runBlocking {
  val a=memory()
  val b=memory()
  val legacy="""{"app":"PROJECT_BEAST_MODE","schemaVersion":8,"inbodyReports":[{"testDate":"2025-01-01","weightKg":71.0}]}"""
  assertTrue(Backup.restoreBackupJson(a.dao(),legacy,a).success)
  assertEquals("MANUAL",a.dao().getInBodyReportsOnce().single().dataSource)
  a.dao().insertInBodyReport(InBodyReportEntity(testDate="2025-01-02",weightKg=72.0,fingerprintHash="synthetic",icwL=24.0))
  val text=Backup.exportFullBackupJson(a.dao(),false)
  assertEquals(9,Backup.validateBackupJson(text).schemaVersion)
  repeat(2){assertTrue(Backup.restoreBackupJson(b.dao(),text,b).success)}
  val rows=b.dao().getInBodyReportsOnce()
  assertEquals(2,rows.size)
  assertEquals(24.0,rows.single{it.fingerprintHash=="synthetic"}.icwL!!,0.001)
  a.close()
  b.close()
 }
 @Test fun scan(){
  val input="Name: Synthetic Person\nInBody 570\nWeight (kg) 72.5\nBody Fat Mass (kg) 12.0\nBody Composition History\nWeight 91.0"
  val report=InBodyScannerEngine.parseOcrText(input,InBodyScannerEngine.DataSource.CAMERA_OCR)
  val preview = requireNotNull(report.sanitizedOcrText)
  assertTrue(preview.contains("[REDACTED_IDENTIFIER]"))
  assertFalse(preview.contains("Synthetic"))
  assertEquals(72.5,report.weightKg!!,0.01)
 }
 @Test fun restoredCloudPermissionsRequireNewConsent() = runBlocking {
  val db=memory()
  try {
   for (version in listOf(8, 9)) {
    for (enabled in listOf(true, false)) {
     val settings = org.json.JSONObject()
     for (key in listOf("aiCoachEnabled", "aiConsentGranted", "aiShareSummaryLogs", "aiMealPhotoEnabled", "aiMealPhotoConsent", "aiInBodyEnabled", "aiInBodyConsent")) {
      settings.put(key, enabled)
     }
     val backup = org.json.JSONObject().put("app", "PROJECT_BEAST_MODE").put("schemaVersion", version).put("settings", settings)
     assertTrue(Backup.restoreBackupJson(db.dao(), backup.toString(), db).success)
     val current = requireNotNull(db.dao().getSettingsOnce())
     assertFalse(current.aiCoachEnabled || current.aiConsentGranted || current.aiShareSummaryLogs)
     assertFalse(current.aiMealPhotoEnabled || current.aiMealPhotoConsent)
     assertFalse(current.aiInBodyEnabled || current.aiInBodyConsent)
    }
   }
  } finally {
   db.close()
  }
 }
}
