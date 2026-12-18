package com.example.data.local

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Database(
    entities = [
        PlaylistEntity::class,
        ChannelEntity::class,
        EpgChannelEntity::class,
        EpgProgramEntity::class,
        WatchHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class IpTvDatabase : RoomDatabase() {
    abstract fun ipTvDao(): IpTvDao

    fun runReadOnlySqlQuery(rawQuery: String, maxRows: Int = 50): SqlQueryResult {
        val trimmed = sanitizeReadOnlyQuery(rawQuery)
            ?: return SqlQueryResult(error = "Sadece tek satırlık SELECT, PRAGMA veya EXPLAIN sorgularına izin verilir.")

        return runCatching {
            val db = openHelper.readableDatabase
            db.query(trimmed).use { cursor ->
                val cols = cursor.columnNames.toList()
                val rows = ArrayList<List<String>>()
                var truncated = false
                while (cursor.moveToNext()) {
                    if (rows.size >= maxRows) {
                        truncated = true
                        break
                    }
                    val row = ArrayList<String>(cols.size)
                    for (i in cols.indices) {
                        val value = if (cursor.isNull(i)) "NULL" else runCatching { cursor.getString(i) }.getOrDefault("[BLOB]")
                        row.add(value)
                    }
                    rows.add(row)
                }
                SqlQueryResult(columns = cols, rows = rows, truncated = truncated)
            }
        }.getOrElse { err ->
            SqlQueryResult(error = err.localizedMessage ?: "SQL sorgu hatası")
        }
    }

    fun vacuumDatabase() {
        openHelper.writableDatabase.execSQL("VACUUM")
    }

    fun getDatabaseFile(context: Context): File = context.getDatabasePath(DATABASE_NAME)

    fun exportBackupFile(context: Context): File {
        // Flush WAL before copying the database file
        runCatching {
            openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        }
        val sourceDb = getDatabaseFile(context)
        val backupDir = (context.getExternalFilesDir("backups") ?: File(context.filesDir, "backups")).apply {
            if (!exists()) mkdirs()
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val target = File(backupDir, "tivon_backup_$stamp.db")
        sourceDb.copyTo(target, overwrite = true)
        return target
    }

    companion object {
        const val DATABASE_NAME = "iptv_database.db"

        @Volatile
        private var INSTANCE: IpTvDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `playlistId` INTEGER NOT NULL,
                        `channelId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `groupTitle` TEXT NOT NULL,
                        `tvgLogo` TEXT NOT NULL,
                        `userAgent` TEXT,
                        `referer` TEXT,
                        `isSingleMedia` INTEGER NOT NULL,
                        `watchedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_watch_history_streamUrl` ON `watch_history` (`streamUrl`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_watch_history_watchedAtMs` ON `watch_history` (`watchedAtMs`)")
            }
        }

        fun sanitizeReadOnlyQuery(rawQuery: String): String? {
            val cleaned = rawQuery.trim().trimEnd(';').trim()
            if (cleaned.isEmpty()) return null
            if (';' in cleaned) return null
            val upper = cleaned.uppercase(Locale.US)
            val allowedStart = upper.startsWith("SELECT ") ||
                upper.startsWith("PRAGMA ") ||
                upper.startsWith("EXPLAIN ") ||
                upper == "PRAGMA TABLE_INFO"
            if (!allowedStart) return null
            val forbidden = Regex("\\b(INSERT|UPDATE|DELETE|DROP|ALTER|CREATE|REPLACE|ATTACH|DETACH|VACUUM|REINDEX)\\b")
            if (forbidden.containsMatchIn(upper)) return null
            return cleaned
        }

        fun createBackupShareIntent(context: Context, backupFile: File): Intent {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                backupFile
            )
            return Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, backupFile.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        fun getInstance(context: Context): IpTvDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IpTvDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
