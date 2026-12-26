package com.example.data

import android.content.Context
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.util.Calendar
import java.util.Locale

data class LastExerciseSession(
    val workoutDateIso: String,
    val sets: List<CompletedSetEntity>,
) {
    fun formattedDateBr(): String {
        val parts = workoutDateIso.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else workoutDateIso
    }
}

data class CalendarDayDetail(
    val dateIso: String,
    val scheduledDay: WorkoutDay?,
    val isWeekend: Boolean,
    val status: CalendarDayStatus,
    val loggedLines: List<String>,
    val plannedLines: List<String>,
)

object FirstUseStore {
    private const val PREFS_NAME = "meu_treino_app_prefs"
    private const val KEY_FIRST_USE_DATE_ISO = "first_use_date_iso"
    private const val KEY_NOTIF_PROMPTED = "first_launch_notif_prompted"

    fun getOrInitFirstUseDateIso(context: Context, todayMillis: Long = System.currentTimeMillis()): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_FIRST_USE_DATE_ISO, null)
        if (!existing.isNullOrBlank()) return existing
        val todayIso = WeekClock.currentDateIso(todayMillis)
        prefs.edit().putString(KEY_FIRST_USE_DATE_ISO, todayIso).apply()
        return todayIso
    }

    fun shouldPromptNotificationOnFirstLaunch(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(KEY_NOTIF_PROMPTED, false)
    }

    fun markNotificationPrompted(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIF_PROMPTED, true)
            .apply()
    }
}

object WeekClock {
    fun currentDateIso(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return String.format(
            Locale.ROOT,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun currentWeekStartIso(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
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

    /**
     * Calcula a data exata (yyyy-MM-dd) de um dia da semana (dayCode 1..5) dentro de uma semana.
     */
    fun dateIsoForDayInWeek(weekStartIso: String, dayCode: Int): String {
        val parts = weekStartIso.split("-")
        if (parts.size != 3) return weekStartIso
        val year = parts[0].toIntOrNull() ?: return weekStartIso
        val month = (parts[1].toIntOrNull() ?: 1) - 1
        val day = parts[2].toIntOrNull() ?: 1
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month, day, 12, 0, 0)
            add(Calendar.DAY_OF_MONTH, (dayCode - 1).coerceIn(0, 4))
        }
        return currentDateIso(cal.timeInMillis)
    }

    fun millisUntilNextMidnight(nowMillis: Long = System.currentTimeMillis()): Long {
        val next = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
        return (next.timeInMillis - nowMillis).coerceAtLeast(1_000L)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutRepository(
    private val dao: ExerciseDao,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun ensureSeeded() {
        if (dao.countAll() == 0) {
            dao.insertAll(FactoryWorkouts.buildAll())
        }
    }

    suspend fun getOrCreateCurrentWorkout(day: WorkoutDay): WorkoutSessionEntity {
        val now = nowProvider()
        val weekStart = WeekClock.currentWeekStartIso(now)
        val existing = dao.getWorkoutForWeekAndDay(weekStart, day.dayCode)
        if (existing != null) return existing

        val dateIso = WeekClock.dateIsoForDayInWeek(weekStart, day.dayCode)
        val id = dao.insertWorkout(
            WorkoutSessionEntity(
                date = dateIso,
                weekStartDate = weekStart,
                dayCode = day.dayCode,
                completed = false,
                createdAtMillis = now,
            )
        )
        return WorkoutSessionEntity(
            id = id,
            date = dateIso,
            weekStartDate = weekStart,
            dayCode = day.dayCode,
            completed = false,
            createdAtMillis = now,
        )
    }

    /**
     * Observa os exercícios visíveis do dia (sem seção de aquecimento separada,
     * mantendo todo o histórico e registros do banco intactos).
     */
    fun observeDayWithCurrentProgress(day: WorkoutDay): Flow<List<ExerciseEntity>> {
        val weekStart = WeekClock.currentWeekStartIso(nowProvider())
        val exercisesFlow = dao.observeByDay(day.dayCode)
        val setsFlow = dao.observeWorkoutForWeekAndDay(weekStart, day.dayCode)
            .flatMapLatest { workout ->
                if (workout == null) flowOf(emptyList())
                else dao.observeSetsForWorkout(workout.id)
            }
        return combine(exercisesFlow, setsFlow) { exercises, completedSets ->
            val visible = exercises.filter { it.category != StepCategory.WARMUP.dbValue }
            val workingCounts = completedSets
                .filter { !LightWarmupSets.isLightSetNumber(it.setNumber) }
                .groupingBy { it.exerciseId }
                .eachCount()
            visible.map { ex ->
                ex.copy(completedSets = (workingCounts[ex.id] ?: 0).coerceAtMost(ex.sets))
            }
        }
    }

    fun observeCurrentSetsForExercise(day: WorkoutDay, exerciseId: Long): Flow<List<CompletedSetEntity>> {
        val weekStart = WeekClock.currentWeekStartIso(nowProvider())
        return dao.observeWorkoutForWeekAndDay(weekStart, day.dayCode)
            .flatMapLatest { workout ->
                if (workout == null) flowOf(emptyList())
                else dao.observeSetsForWorkoutExercise(workout.id, exerciseId)
            }
    }

    fun observeLastSessionForExercise(day: WorkoutDay, exerciseId: Long): Flow<LastExerciseSession?> {
        val weekStart = WeekClock.currentWeekStartIso(nowProvider())
        return dao.observeWorkoutForWeekAndDay(weekStart, day.dayCode)
            .flatMapLatest { currentWorkout ->
                val excludeId = currentWorkout?.id ?: -1L
                dao.observePreviousSetsForExercise(exerciseId, excludeId)
                    .flatMapLatest { previousSets ->
                        val workingSets = previousSets.filter { !LightWarmupSets.isLightSetNumber(it.setNumber) }
                        if (workingSets.isEmpty()) {
                            flowOf(null)
                        } else {
                            val latestWorkoutId = workingSets.first().workoutId
                            val workoutSets = workingSets
                                .filter { it.workoutId == latestWorkoutId }
                                .sortedBy { it.setNumber }
                            val latestWorkout = dao.getWorkoutById(latestWorkoutId)
                            val dateIso = latestWorkout?.date ?: ""
                            flowOf(LastExerciseSession(workoutDateIso = dateIso, sets = workoutSets))
                        }
                    }
            }
    }

    /**
     * Observa um resumo por data (yyyy-MM-dd) -> (sériesFeitas, totalSériesPrevistas)
     * para alimentar o calendário mensal sem travar.
     */
    fun observeCalendarSummary(): Flow<Map<String, Pair<Int, Int>>> {
        return combine(
            dao.observeAllExercises(),
            dao.observeAllWorkouts(),
            dao.observeAllCompletedSets(),
        ) { allExercisesRaw, workouts, allSets ->
            val allExercises = allExercisesRaw.filter { it.category != StepCategory.WARMUP.dbValue }
            val totalByDayCode = allExercises.groupBy { it.dayCode }
                .mapValues { (_, list) -> list.sumOf { it.sets } }
            val exerciseById = allExercises.associateBy { it.id }

            val workingSetsByWorkout = allSets
                .filter { !LightWarmupSets.isLightSetNumber(it.setNumber) && exerciseById.containsKey(it.exerciseId) }
                .groupBy { it.workoutId }

            val map = mutableMapOf<String, Pair<Int, Int>>()
            workouts.forEach { workout ->
                val dateKey = WeekClock.dateIsoForDayInWeek(workout.weekStartDate, workout.dayCode)
                val setsInWorkout = workingSetsByWorkout[workout.id].orEmpty()
                val doneCount = setsInWorkout
                    .groupingBy { it.exerciseId }
                    .eachCount()
                    .entries
                    .sumOf { (exId, count) ->
                        val maxSets = exerciseById[exId]?.sets ?: 0
                        count.coerceAtMost(maxSets)
                    }
                val totalCount = totalByDayCode[workout.dayCode] ?: 0
                val prevDone = map[dateKey]?.first ?: 0
                if (doneCount >= prevDone) {
                    map[dateKey] = doneCount to totalCount
                }
            }
            map
        }
    }

    suspend fun getCalendarDayDetail(cell: CalendarDayCell): CalendarDayDetail {
        val scheduled = cell.scheduledDay
        if (cell.isWeekend || scheduled == null) {
            return CalendarDayDetail(
                dateIso = cell.dateIso,
                scheduledDay = null,
                isWeekend = true,
                status = CalendarDayStatus.REST_WEEKEND,
                loggedLines = emptyList(),
                plannedLines = emptyList(),
            )
        }

        val dayExercises = dao.getByDay(scheduled.dayCode)
            .filter { it.category != StepCategory.WARMUP.dbValue }
        val cellMillis = dateIsoToMillis(cell.dateIso) ?: nowProvider()
        val wedPlan = WorkoutScheduleCalculator.wednesdayPlan(cellMillis)
        val plannedLines = dayExercises.map { ex ->
            when {
                ex.category == StepCategory.CARDIO.dbValue && scheduled == WorkoutDay.WEDNESDAY ->
                    "${ex.name} • ${wedPlan.targetKm} km (máx. 6 km/h)"
                ex.sets == 1 -> "${ex.name} • ${ex.reps}"
                else -> "${ex.name} • ${ex.sets}x ${ex.reps}"
            }
        }

        // Busca séries feitas correspondentes à semana/dia da célula
        val weekStart = weekStartFromDateIso(cell.dateIso)
        val workout = dao.getWorkoutForWeekAndDay(weekStart, scheduled.dayCode)
        val sets = if (workout != null) dao.getSetsForWorkout(workout.id) else emptyList()
        val groupedByEx = sets.groupBy { it.exerciseId }

        val loggedLines = dayExercises.mapNotNull { ex ->
            val exSets = groupedByEx[ex.id].orEmpty()
                .filter { !LightWarmupSets.isLightSetNumber(it.setNumber) }
                .sortedBy { it.setNumber }
            if (exSets.isEmpty()) return@mapNotNull null
            if (ex.category == StepCategory.CARDIO.dbValue) {
                val km = exSets.last().distanceKm.ifBlank { ex.reps }
                "${ex.name}: $km km"
            } else {
                val summary = exSets.joinToString(", ") { s ->
                    val kg = s.loadKg.ifBlank { "—" }
                    val r = s.reps.ifBlank { "—" }
                    "${kg}kg×$r"
                }
                "${ex.name} (${exSets.size}/${ex.sets}): $summary"
            }
        }

        return CalendarDayDetail(
            dateIso = cell.dateIso,
            scheduledDay = scheduled,
            isWeekend = false,
            status = cell.status,
            loggedLines = loggedLines,
            plannedLines = plannedLines,
        )
    }

    suspend fun getDay(day: WorkoutDay): List<ExerciseEntity> {
        val exercises = dao.getByDay(day.dayCode).filter { it.category != StepCategory.WARMUP.dbValue }
        val weekStart = WeekClock.currentWeekStartIso(nowProvider())
        val workout = dao.getWorkoutForWeekAndDay(weekStart, day.dayCode)
            ?: return exercises.map { it.copy(completedSets = 0) }
        val completedSets = dao.getSetsForWorkout(workout.id)
        val workingCounts = completedSets
            .filter { !LightWarmupSets.isLightSetNumber(it.setNumber) }
            .groupingBy { it.exerciseId }
            .eachCount()
        return exercises.map { ex ->
            ex.copy(completedSets = (workingCounts[ex.id] ?: 0).coerceAtMost(ex.sets))
        }
    }

    suspend fun completeSet(
        item: ExerciseEntity,
        setNumber: Int,
        loadKg: String,
        reps: String,
        distanceKm: String = "",
    ): Boolean {
        val day = WorkoutDay.fromCode(item.dayCode)
        val workout = getOrCreateCurrentWorkout(day)
        val now = nowProvider()
        val isCardio = item.category == StepCategory.CARDIO.dbValue
        val cleanLoad = if (isCardio) "" else loadKg.trim()
        val cleanReps = if (isCardio) "" else reps.trim()
        val cleanKm = if (isCardio) distanceKm.trim() else ""

        val existing = dao.getCompletedSet(workout.id, item.id, setNumber)
        val entity = CompletedSetEntity(
            id = existing?.id ?: 0L,
            workoutId = workout.id,
            exerciseId = item.id,
            setNumber = setNumber,
            loadKg = cleanLoad,
            reps = cleanReps,
            distanceKm = cleanKm,
            completedAtMillis = now,
        )
        dao.insertCompletedSet(entity)

        // Salva a carga padrão apenas quando for série de trabalho (não série leve 50%/70%)
        if (!isCardio && !LightWarmupSets.isLightSetNumber(setNumber) && cleanLoad.isNotEmpty()) {
            dao.updateLoadKg(item.id, cleanLoad)
        }

        syncWorkoutCompletedFlag(workout.id, day)

        val allDay = getDay(day)
        return WorkoutProgression.shouldStartRestTimer(item, allDay)
    }

    suspend fun undoSet(item: ExerciseEntity, setNumber: Int) {
        val day = WorkoutDay.fromCode(item.dayCode)
        val weekStart = WeekClock.currentWeekStartIso(nowProvider())
        val workout = dao.getWorkoutForWeekAndDay(weekStart, day.dayCode) ?: return
        dao.deleteCompletedSet(workout.id, item.id, setNumber)
        syncWorkoutCompletedFlag(workout.id, day)
    }

    suspend fun addExercise(name: String, sets: Int, reps: String, day: WorkoutDay): Long {
        val nextSort = dao.getMaxSortOrder(day.dayCode, StepCategory.EXERCISE.dbValue) + 10
        val entity = ExerciseEntity(
            dayCode = day.dayCode,
            category = StepCategory.EXERCISE.dbValue,
            sortOrder = nextSort,
            name = name.trim(),
            sets = sets.coerceIn(1, 10),
            reps = reps.trim(),
            isCustom = true,
        )
        return dao.insert(entity)
    }

    suspend fun removeExercise(id: Long) {
        val existing = dao.getById(id)
        dao.deleteById(id)
        if (existing != null) {
            val day = WorkoutDay.fromCode(existing.dayCode)
            val weekStart = WeekClock.currentWeekStartIso(nowProvider())
            val workout = dao.getWorkoutForWeekAndDay(weekStart, day.dayCode)
            if (workout != null) {
                syncWorkoutCompletedFlag(workout.id, day)
            }
        }
    }

    suspend fun resetCurrentWeekDay(day: WorkoutDay) {
        val weekStart = WeekClock.currentWeekStartIso(nowProvider())
        val workout = dao.getWorkoutForWeekAndDay(weekStart, day.dayCode) ?: return
        dao.deleteAllSetsForWorkout(workout.id)
        dao.updateWorkoutCompleted(workout.id, false)
        dao.resetDayProgress(day.dayCode)
    }

    private suspend fun syncWorkoutCompletedFlag(workoutId: Long, day: WorkoutDay) {
        val exercises = dao.getByDay(day.dayCode).filter { it.category != StepCategory.WARMUP.dbValue }
        val completedSets = dao.getSetsForWorkout(workoutId)
        val workingCounts = completedSets
            .filter { !LightWarmupSets.isLightSetNumber(it.setNumber) }
            .groupingBy { it.exerciseId }
            .eachCount()
        val total = exercises.sumOf { it.sets }
        val done = exercises.sumOf { (workingCounts[it.id] ?: 0).coerceAtMost(it.sets) }
        dao.updateWorkoutCompleted(workoutId, total > 0 && done >= total)
        exercises.forEach { ex ->
            dao.updateCompletedSets(ex.id, (workingCounts[ex.id] ?: 0).coerceAtMost(ex.sets))
        }
    }

    private fun dateIsoToMillis(dateIso: String): Long? {
        val parts = dateIso.split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = (parts[1].toIntOrNull() ?: return null) - 1
        val day = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }.timeInMillis
    }

    private fun weekStartFromDateIso(dateIso: String): String {
        val millis = dateIsoToMillis(dateIso) ?: return dateIso
        return WeekClock.currentWeekStartIso(millis)
    }
}
