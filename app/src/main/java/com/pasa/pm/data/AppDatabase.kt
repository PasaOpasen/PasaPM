package com.pasa.pm.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TeamEntity::class,
        ProjectEntity::class,
        EstimateEntity::class,
        CandidateEntity::class,
        HistoryEntity::class,
        MetaEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pmDao(): PmDao

    companion object {
        const val NAME = "pasa_pm.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN comment TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE projects ADD COLUMN deadlineAt INTEGER")
                db.execSQL("ALTER TABLE estimates ADD COLUMN requestSentAt INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE candidates ADD COLUMN grade TEXT NOT NULL DEFAULT 'MIDDLE'")
                db.execSQL("ALTER TABLE candidates ADD COLUMN interview1Interviewer TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE candidates ADD COLUMN interview1Team TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE candidates ADD COLUMN interview2Interviewer TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE candidates ADD COLUMN interview2Team TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE candidates ADD COLUMN interview1Feedback TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE candidates ADD COLUMN interview2Feedback TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE candidates ADD COLUMN rejectedAt INTEGER")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
