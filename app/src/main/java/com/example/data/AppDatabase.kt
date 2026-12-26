package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.Calendar
import java.util.Locale

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutSessionEntity::class,
        CompletedSetEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /**
         * Migração não destrutiva 1 -> 2:
         * - Mantém a tabela `exercises` intacta com todas as cargas e exercícios customizados.
         * - Cria `workouts` (treinos) e `completed_sets` (séries feitas).
         * - Migra qualquer série já marcada (completedSets > 0) e carga salva para a sessão
         *   da semana atual para não perder nenhum progresso do usuário.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workouts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `date` TEXT NOT NULL,
                        `weekStartDate` TEXT NOT NULL,
                        `dayCode` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `completed_sets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `workoutId` INTEGER NOT NULL,
                        `exerciseId` INTEGER NOT NULL,
                        `setNumber` INTEGER NOT NULL,
                        `loadKg` TEXT NOT NULL,
                        `reps` TEXT NOT NULL,
                        `distanceKm` TEXT NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                val nowMillis = System.currentTimeMillis()
                val weekStart = formatWeekStartIso(nowMillis)
                val todayIso = formatDateIso(nowMillis)

                val cursor = db.query(
                    "SELECT id, dayCode, category, completedSets, loadKg, reps FROM exercises WHERE completedSets > 0"
                )
                val migratedRows = mutableListOf<MigratedSetSeed>()
                cursor.use { c ->
                    while (c.moveToNext()) {
                        migratedRows.add(
                            MigratedSetSeed(
                                exerciseId = c.getLong(0),
                                dayCode = c.getInt(1),
                                category = c.getString(2),
                                completedSets = c.getInt(3),
                                loadKg = c.getString(4),
                                reps = c.getString(5),
                            )
                        )
                    }
                }

                val workoutIdsByDay = mutableMapOf<Int, Long>()
                migratedRows.groupBy { it.dayCode }.forEach { (dayCode, rows) ->
                    db.execSQL(
                        "INSERT INTO `workouts` (`date`, `weekStartDate`, `dayCode`, `completed`, `createdAtMillis`) VALUES (?, ?, ?, ?, ?)",
                        arrayOf<Any>(todayIso, weekStart, dayCode, 0, nowMillis),
                    )
                    val idCursor = db.query("SELECT last_insert_rowid()")
                    val workoutId = idCursor.use {
                        if (it.moveToFirst()) it.getLong(0) else 0L
                    }
                    if (workoutId > 0L) {
                        workoutIdsByDay[dayCode] = workoutId
                        rows.forEach { row ->
                            val isCardio = row.category == StepCategory.CARDIO.dbValue
                            val distanceKm = if (isCardio) row.reps.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } else ""
                            for (setNum in 1..row.completedSets) {
                                db.execSQL(
                                    """
                                    INSERT INTO `completed_sets` (`workoutId`, `exerciseId`, `setNumber`, `loadKg`, `reps`, `distanceKm`, `completedAtMillis`)
                                    VALUES (?, ?, ?, ?, ?, ?, ?)
                                    """.trimIndent(),
                                    arrayOf<Any>(
                                        workoutId,
                                        row.exerciseId,
                                        setNum,
                                        if (isCardio) "" else row.loadKg,
                                        if (isCardio) "" else row.reps,
                                        distanceKm,
                                        nowMillis,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        private data class MigratedSetSeed(
            val exerciseId: Long,
            val dayCode: Int,
            val category: String,
            val completedSets: Int,
            val loadKg: String,
            val reps: String,
        )

        private fun formatDateIso(millis: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return String.format(
                Locale.ROOT,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        private fun formatWeekStartIso(millis: Long): String {
            val cal = Calendar.getInstance().apply {
                timeInMillis = millis
                firstDayOfWeek = Calendar.MONDAY
                val dow = get(Calendar.DAY_OF_WEEK)
                val offset = when (dow) {
                    Calendar.MONDAY -> 0
                    Calendar.TUESDAY -> -1
                    Calendar.WEDNESDAY -> -2
                    Calendar.THURSDAY -> -3
                    Calendar.FRIDAY -> -4
                    Calendar.SATURDAY -> -5
                    Calendar.SUNDAY -> -6
                    else -> 0
                }
                add(Calendar.DAY_OF_MONTH, offset)
            }
            return String.format(
                Locale.ROOT,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "meu_treino.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
