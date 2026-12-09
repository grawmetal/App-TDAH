package app.insistente.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import app.insistente.routine.RoutineDao
import app.insistente.routine.RoutineEntity
import app.insistente.routine.RoutineItem
import app.insistente.routine.RoutineLog

@Database(
    entities = [
        TaskEntity::class, ProgressEntry::class,
        RoutineEntity::class, RoutineItem::class, RoutineLog::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun routineDao(): RoutineDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(DirectBoot.databaseContext(context, NAME), AppDatabase::class.java, NAME).build()

        const val NAME = "insistente.db"
    }
}
