package com.example.data

import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class WorkoutDay(
    val dayCode: Int,
    val shortLabel: String,
    val fullName: String,
    val focusTitle: String,
) {
    MONDAY(1, "SEG", "Segunda", "Peito e Tríceps"),
    TUESDAY(2, "TER", "Terça", "Costas e Bíceps"),
    WEDNESDAY(3, "QUA", "Quarta", "Só Cardio"),
    THURSDAY(4, "QUI", "Quinta", "Pernas"),
    FRIDAY(5, "SEX", "Sexta", "Ombros e Abdômen");

    companion object {
        fun fromCode(code: Int): WorkoutDay = entries.firstOrNull { it.dayCode == code } ?: MONDAY

        fun fromCalendarDayOfWeek(calendarDayOfWeek: Int): WorkoutDay? = when (calendarDayOfWeek) {
            Calendar.MONDAY -> MONDAY
            Calendar.TUESDAY -> TUESDAY
            Calendar.WEDNESDAY -> WEDNESDAY
            Calendar.THURSDAY -> THURSDAY
            Calendar.FRIDAY -> FRIDAY
            else -> null
        }

        fun today(): WorkoutDay {
            val cal = Calendar.getInstance()
            return fromCalendarDayOfWeek(cal.get(Calendar.DAY_OF_WEEK)) ?: MONDAY
        }
    }
}

enum class StepCategory(val dbValue: String) {
    WARMUP("WARMUP"), // Mantido apenas para compatibilidade de leitura de registros legados no Room
    EXERCISE("EXERCISE"),
    CARDIO("CARDIO");

    companion object {
        fun fromDb(value: String): StepCategory = entries.firstOrNull { it.dbValue == value } ?: EXERCISE
    }
}

object LightWarmupSets {
    // IDs negativos para não deslocar as séries de trabalho 1..N já salvas no Room
    const val SET_1_NUMBER = -1
    const val SET_1_PERCENT = 50
    const val SET_1_REPS = "12"

    const val SET_2_NUMBER = -2
    const val SET_2_PERCENT = 70
    const val SET_2_REPS = "6"

    fun hasLightSets(exercise: ExerciseEntity, dayExercises: List<ExerciseEntity>): Boolean {
        if (exercise.category != StepCategory.EXERCISE.dbValue) return false
        val day = WorkoutDay.fromCode(exercise.dayCode)
        if (day == WorkoutDay.WEDNESDAY) return false
        return dayExercises.firstOrNull { it.category == StepCategory.EXERCISE.dbValue }?.id == exercise.id
    }

    fun isLightSetNumber(setNumber: Int): Boolean = setNumber == SET_1_NUMBER || setNumber == SET_2_NUMBER
}

data class WednesdayCardioPlan(
    val weekNumber: Int,
    val targetKm: Int,
)

object WorkoutScheduleCalculator {
    // Semana 1 começa em 14/12/2026
    fun wednesdayPlan(todayMillis: Long = System.currentTimeMillis()): WednesdayCardioPlan {
        val startCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 14, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayCal = Calendar.getInstance().apply {
            timeInMillis = todayMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMillis = todayCal.timeInMillis - startCal.timeInMillis
        val diffDays = diffMillis / (24L * 60L * 60L * 1000L)
        val week = if (diffDays < 0) 1 else (diffDays / 7L).toInt() + 1
        val km = when {
            week <= 2 -> 7
            week <= 4 -> 8
            else -> 9
        }
        return WednesdayCardioPlan(weekNumber = week, targetKm = km)
    }

    fun parseLoadKg(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    fun calculateWarmupLoadKg(baseLoadRaw: String, percent: Int): String? {
        val base = parseLoadKg(baseLoadRaw) ?: return null
        val target = base * (percent / 100.0)
        val roundedHalfKg = (target * 2.0).roundToInt() / 2.0
        return formatKg(roundedHalfKg)
    }

    fun calculateDropLoadKg(baseLoadRaw: String, dropPercent: Int = 20): String? {
        val base = parseLoadKg(baseLoadRaw) ?: return null
        val target = base * (1.0 - dropPercent / 100.0)
        val roundedHalfKg = (target * 2.0).roundToInt() / 2.0
        return formatKg(roundedHalfKg)
    }

    fun formatKg(value: Double): String {
        return if (value % 1.0 == 0.0) {
            "${value.toInt()} kg"
        } else {
            String.format(Locale.forLanguageTag("pt-BR"), "%.1f kg", value)
        }
    }
}

object WorkoutProgression {
    fun findCurrentStepId(items: List<ExerciseEntity>): Long? {
        val visible = items.filter { it.category != StepCategory.WARMUP.dbValue }
        val exercises = visible.filter { it.category == StepCategory.EXERCISE.dbValue }
        var idx = 0
        while (idx < exercises.size) {
            val current = exercises[idx]
            val group = current.biSetGroup
            if (group != null) {
                val partners = exercises.filter { it.biSetGroup == group }.sortedBy { it.biSetPosition }
                if (partners.size == 2) {
                    val first = partners[0]
                    val second = partners[1]
                    val maxSets = maxOf(first.sets, second.sets)
                    for (round in 0 until maxSets) {
                        if (round < first.sets && first.completedSets <= round) {
                            return first.id
                        }
                        if (round < second.sets && second.completedSets <= round) {
                            return second.id
                        }
                    }
                    while (idx < exercises.size && exercises[idx].biSetGroup == group) {
                        idx++
                    }
                    continue
                }
            }
            if (current.completedSets < current.sets) {
                return current.id
            }
            idx++
        }

        val cardio = visible.filter { it.category == StepCategory.CARDIO.dbValue }
        cardio.firstOrNull { it.completedSets < it.sets }?.let { return it.id }

        return null
    }

    fun shouldStartRestTimer(target: ExerciseEntity, allDayItems: List<ExerciseEntity>): Boolean {
        val category = StepCategory.fromDb(target.category)
        if (category == StepCategory.CARDIO) return false
        if (category == StepCategory.WARMUP && target.warmupPercent == null) return false

        val group = target.biSetGroup
        if (group != null) {
            val partners = allDayItems
                .filter { it.biSetGroup == group && it.category != StepCategory.WARMUP.dbValue }
                .sortedBy { it.biSetPosition }
            if (partners.size == 2) {
                val lastPartnerId = partners.last().id
                return target.id == lastPartnerId
            }
        }
        return true
    }
}

enum class CalendarDayStatus {
    COMPLETE,        // Treino completo
    PARTIAL,         // Treino parcial
    MISSED,          // Falta (seg-sex, >= primeiro uso, < hoje, sem série feita)
    FUTURE,          // Treino futuro (seg-sex, > hoje)
    TODAY_PENDING,   // Hoje, ainda sem séries
    REST_WEEKEND,    // Sábado e domingo (nunca conta como falta)
    BEFORE_FIRST_USE // Dia útil anterior ao primeiro uso (não conta como falta)
}

data class CalendarDayCell(
    val dateIso: String,
    val dayOfMonth: Int,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isWeekend: Boolean,
    val scheduledDay: WorkoutDay?,
    val status: CalendarDayStatus,
    val completedSetsCount: Int = 0,
    val totalSetsCount: Int = 0,
)

object CalendarMonthBuilder {
    fun monthTitlePt(year: Int, monthZeroBased: Int): String {
        val names = listOf(
            "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
            "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro",
        )
        val name = names.getOrElse(monthZeroBased) { "" }
        return "$name $year"
    }

    fun formatDateIso(year: Int, monthZeroBased: Int, dayOfMonth: Int): String =
        String.format(Locale.ROOT, "%04d-%02d-%02d", year, monthZeroBased + 1, dayOfMonth)

    fun buildMonthCells(
        year: Int,
        monthZeroBased: Int,
        todayIso: String,
        firstUseDateIso: String,
        workoutCompletedByDate: Map<String, Pair<Int, Int>>, // dateIso -> (doneSets, totalSets)
    ): List<CalendarDayCell> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, 1, 12, 0, 0)
        }
        val firstDayDow = cal.get(Calendar.DAY_OF_WEEK)
        // Semana começa no domingo: D(0) S(1) T(2) Q(3) Q(4) S(5) S(6)
        val leadingEmpty = when (firstDayDow) {
            Calendar.SUNDAY -> 0
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 0
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val cells = mutableListOf<CalendarDayCell>()
        repeat(leadingEmpty) { idx ->
            cells.add(
                CalendarDayCell(
                    dateIso = "empty_$idx",
                    dayOfMonth = 0,
                    isCurrentMonth = false,
                    isToday = false,
                    isWeekend = false,
                    scheduledDay = null,
                    status = CalendarDayStatus.BEFORE_FIRST_USE,
                )
            )
        }

        for (day in 1..daysInMonth) {
            val dayCal = Calendar.getInstance().apply {
                clear()
                set(year, monthZeroBased, day, 12, 0, 0)
            }
            val dow = dayCal.get(Calendar.DAY_OF_WEEK)
            val isWeekend = dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
            val scheduledDay = WorkoutDay.fromCalendarDayOfWeek(dow)
            val dateIso = formatDateIso(year, monthZeroBased, day)
            val isToday = dateIso == todayIso
            val (doneSets, totalSets) = workoutCompletedByDate[dateIso] ?: (0 to 0)

            val status = when {
                isWeekend -> CalendarDayStatus.REST_WEEKEND
                doneSets > 0 && totalSets > 0 && doneSets >= totalSets -> CalendarDayStatus.COMPLETE
                doneSets > 0 -> CalendarDayStatus.PARTIAL
                dateIso > todayIso -> CalendarDayStatus.FUTURE
                isToday -> CalendarDayStatus.TODAY_PENDING
                dateIso < firstUseDateIso -> CalendarDayStatus.BEFORE_FIRST_USE
                else -> CalendarDayStatus.MISSED
            }

            cells.add(
                CalendarDayCell(
                    dateIso = dateIso,
                    dayOfMonth = day,
                    isCurrentMonth = true,
                    isToday = isToday,
                    isWeekend = isWeekend,
                    scheduledDay = scheduledDay,
                    status = status,
                    completedSetsCount = doneSets,
                    totalSetsCount = totalSets,
                )
            )
        }
        return cells
    }
}
