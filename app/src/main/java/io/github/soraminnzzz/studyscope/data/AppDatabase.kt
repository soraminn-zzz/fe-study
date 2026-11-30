package io.github.soraminnzzz.studyscope.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [StudySession::class, ProblemLog::class], version = 3, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessions(): StudySessionDao
    abstract fun problems(): ProblemLogDao

    companion object {
        /** v3: 同期のため、未送信の印 dirty を足す。今までの記録はまだ送っていないので 1。 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE study_sessions ADD COLUMN dirty INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE problem_logs ADD COLUMN dirty INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "studyscope.db")
                // v1 は分野・メモ付きの試作（実データなし）。v1 からだけは作り直しを許す。
                // これより後の変更は必ず Migration を書く。
                .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)
                .addMigrations(MIGRATION_2_3)
                .build()
    }
}
