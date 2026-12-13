package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SavedQuestionEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MasterSolveDatabase : RoomDatabase() {
    abstract fun savedQuestionDao(): SavedQuestionDao

    companion object {
        @Volatile
        private var INSTANCE: MasterSolveDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE saved_questions ADD COLUMN originalQuestionText TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE saved_questions ADD COLUMN diagramSvgMarkup TEXT"
                )
                db.execSQL(
                    "ALTER TABLE saved_questions ADD COLUMN solutionSheetSvgMarkup TEXT"
                )
            }
        }

        fun getInstance(context: Context): MasterSolveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MasterSolveDatabase::class.java,
                    "mastersolve_ai.db"
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
