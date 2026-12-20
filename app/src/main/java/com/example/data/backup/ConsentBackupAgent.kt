package com.example.data.backup

import android.app.backup.BackupAgentHelper
import android.content.Context
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

/** Full backup follows the existing XML policies. No database work in the backup process. */
class ConsentBackupAgent : BackupAgentHelper() {
    override fun onRestoreFinished() {
        ConsentInstallGuard.invalidate(this)
        super.onRestoreFinished()
    }
}

internal object ConsentInstallGuard {
    private fun marker(context: Context) = File(context.noBackupFilesDir, "external-consent-v1")

    fun invalidate(context: Context) {
        val file = marker(context)
        check(!file.exists() || file.delete())
    }

    // Also covers a transferred database arriving without a restore callback on a new installation.
    // First upgrade to this guard deliberately requires consent again.
    fun callback(context: Context) = object : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            val file = marker(context)
            if (file.isFile) return
            db.beginTransaction()
            try {
                db.execSQL("""UPDATE app_settings SET aiCoachEnabled=0, aiConsentGranted=0,
                    aiShareSummaryLogs=0, aiMealPhotoEnabled=0, aiMealPhotoConsent=0,
                    aiInBodyEnabled=0, aiInBodyConsent=0""")
                db.execSQL("UPDATE womens_wellness_preferences SET shareWithAiConsent=0")
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            // A failed marker write just forces another reset on next open.
            runCatching { file.createNewFile() }
        }
    }
}
