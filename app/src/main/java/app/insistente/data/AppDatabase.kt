package app.insistente.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.insistente.routine.RoutineDao
import app.insistente.day.DayDao
import app.insistente.day.DayItem
import app.insistente.routine.RoutineEntity
import app.insistente.routine.RoutineItem
import app.insistente.routine.RoutineLog

@Database(
    entities = [
        TaskEntity::class, ProgressEntry::class,
        RoutineEntity::class, RoutineItem::class, RoutineLog::class,
        DayItem::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun routineDao(): RoutineDao
    abstract fun dayDao(): DayDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(DirectBoot.databaseContext(context, NAME), AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()

        const val NAME = "insistente.db"

        /** Versión 2: las rutinas se pueden repetir cada N horas. Las rutinas que ya tenías quedan igual. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routines ADD COLUMN everyHours INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Versión 3: "Voy a tomarla" y luego la pregunta "¿Ya la tomaste?". */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routines ADD COLUMN goingSlot INTEGER")
            }
        }
    
        /** Versión 4: "Tu día", la lista de lo que quieres hacer hoy. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `day_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`day` INTEGER NOT NULL, `title` TEXT NOT NULL, `doneAt` INTEGER, `createdAt` INTEGER NOT NULL)",
                )
            }
        }
    }
}
