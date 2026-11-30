package io.github.soraminnzzz.studyscope.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [StudySession::class, ProblemLog::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessions(): StudySessionDao
    abstract fun problems(): ProblemLogDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "studyscope.db")
                // v1 は分野・メモ付きの試作（実データなし）。v1 からだけは作り直しを許す。
                // これより後の変更は必ず Migration を書く。
                .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)
                .build()
    }
}
