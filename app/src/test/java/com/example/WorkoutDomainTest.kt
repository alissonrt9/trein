package com.example

import com.example.data.CalendarDayStatus
import com.example.data.CalendarMonthBuilder
import com.example.data.FactoryWorkouts
import com.example.data.LightWarmupSets
import com.example.data.StepCategory
import com.example.data.WorkoutDay
import com.example.data.WorkoutProgression
import com.example.data.WorkoutScheduleCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WorkoutDomainTest {

    private fun dateMillis(year: Int, monthZeroBased: Int, day: Int): Long {
        return Calendar.getInstance().apply {
            set(year, monthZeroBased, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `wednesday cardio target progresses from week 1 starting 14-12-2026`() {
        assertEquals(7, WorkoutScheduleCalculator.wednesdayPlan(dateMillis(2026, Calendar.DECEMBER, 10)).targetKm)
        val w1 = WorkoutScheduleCalculator.wednesdayPlan(dateMillis(2026, Calendar.DECEMBER, 14))
        assertEquals(1, w1.weekNumber)
        assertEquals(7, w1.targetKm)
        val w2 = WorkoutScheduleCalculator.wednesdayPlan(dateMillis(2026, Calendar.DECEMBER, 23))
        assertEquals(2, w2.weekNumber)
        assertEquals(7, w2.targetKm)
        val w3 = WorkoutScheduleCalculator.wednesdayPlan(dateMillis(2026, Calendar.DECEMBER, 28))
        assertEquals(3, w3.weekNumber)
        assertEquals(8, w3.targetKm)
        val w5 = WorkoutScheduleCalculator.wednesdayPlan(dateMillis(2027, Calendar.JANUARY, 11))
        assertEquals(5, w5.weekNumber)
        assertEquals(9, w5.targetKm)
    }

    @Test
    fun `warmup and drop set weights calculate and round cleanly`() {
        assertEquals("30 kg", WorkoutScheduleCalculator.calculateWarmupLoadKg("60", 50))
        assertEquals("42 kg", WorkoutScheduleCalculator.calculateWarmupLoadKg("60", 70))
        assertEquals("44 kg", WorkoutScheduleCalculator.calculateWarmupLoadKg("62,5", 70))
        assertEquals("20 kg", WorkoutScheduleCalculator.calculateDropLoadKg("25", 20))
        assertEquals("19 kg", WorkoutScheduleCalculator.calculateDropLoadKg("25", 25))
        assertNull(WorkoutScheduleCalculator.calculateWarmupLoadKg("", 50))
        assertNull(WorkoutScheduleCalculator.calculateWarmupLoadKg("0", 50))
    }

    @Test
    fun `factory workouts have no separate warmup section and fold light sets into first strength exercise`() {
        val all = FactoryWorkouts.buildAll()

        // Nenhuma linha de aquecimento separado
        assertFalse(all.any { it.category == StepCategory.WARMUP.dbValue })

        val mon = all.filter { it.dayCode == WorkoutDay.MONDAY.dayCode }
            .mapIndexed { i, e -> e.copy(id = i.toLong() + 1L) }
        val bench = mon.first { it.name == "Supino reto" }
        val incline = mon.first { it.name == "Inclinado com halteres" }
        assertTrue(LightWarmupSets.hasLightSets(bench, mon))
        assertFalse(LightWarmupSets.hasLightSets(incline, mon))
        assertEquals(1, mon.count { it.category == StepCategory.CARDIO.dbValue })
        assertTrue(mon.any { it.name == "Crossover" && it.isDropSetLast })
        assertEquals(2, mon.count { it.biSetGroup == "seg_triceps" })

        val wed = all.filter { it.dayCode == WorkoutDay.WEDNESDAY.dayCode }
        assertTrue(wed.all { it.category == StepCategory.CARDIO.dbValue })
        assertEquals(1, wed.size)

        val thu = all.filter { it.dayCode == WorkoutDay.THURSDAY.dayCode }
            .mapIndexed { i, e -> e.copy(id = i.toLong() + 1L) }
        val legPress = thu.first { it.name == "Leg press" }
        assertTrue(LightWarmupSets.hasLightSets(legPress, thu))
        assertFalse(thu.any { it.category == StepCategory.CARDIO.dbValue })
        assertEquals(5, thu.count { it.category == StepCategory.EXERCISE.dbValue })

        val fri = all.filter { it.dayCode == WorkoutDay.FRIDAY.dayCode }
        assertEquals(1, fri.count { it.category == StepCategory.CARDIO.dbValue })
        assertTrue(fri.any { it.name == "Elevação lateral" && it.isDropSetLast })
    }

    @Test
    fun `calendar marks complete, partial, missed only after first use, future, today, and ignores weekends`() {
        val cells = CalendarMonthBuilder.buildMonthCells(
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            todayIso = "2026-12-23",        // Quarta
            firstUseDateIso = "2026-12-16", // Quarta anterior
            workoutCompletedByDate = mapOf(
                "2026-12-16" to (1 to 1),  // Completo
                "2026-12-17" to (5 to 18), // Parcial
                "2026-12-21" to (16 to 16),// Completo
            ),
        ).filter { it.isCurrentMonth }

        fun statusOf(iso: String) = cells.first { it.dateIso == iso }.status

        // Antes do primeiro uso -> nunca conta como falta
        assertEquals(CalendarDayStatus.BEFORE_FIRST_USE, statusOf("2026-12-14"))
        assertEquals(CalendarDayStatus.BEFORE_FIRST_USE, statusOf("2026-12-15"))
        // Histórico real
        assertEquals(CalendarDayStatus.COMPLETE, statusOf("2026-12-16"))
        assertEquals(CalendarDayStatus.PARTIAL, statusOf("2026-12-17"))
        // Dia útil sem treino após primeiro uso e antes de hoje -> FALTA
        assertEquals(CalendarDayStatus.MISSED, statusOf("2026-12-18"))
        assertEquals(CalendarDayStatus.MISSED, statusOf("2026-12-22"))
        // Sábado e domingo -> DESCANSO (nunca falta)
        assertEquals(CalendarDayStatus.REST_WEEKEND, statusOf("2026-12-19"))
        assertEquals(CalendarDayStatus.REST_WEEKEND, statusOf("2026-12-20"))
        // Hoje
        assertEquals(CalendarDayStatus.TODAY_PENDING, statusOf("2026-12-23"))
        // Futuro
        assertEquals(CalendarDayStatus.FUTURE, statusOf("2026-12-24"))
    }

    @Test
    fun `calendar uses Sunday-Saturday columns with Jan 1 2027 on Friday column 5`() {
        val jan2027 = CalendarMonthBuilder.buildMonthCells(
            year = 2027,
            monthZeroBased = Calendar.JANUARY,
            todayIso = "2027-01-05",
            firstUseDateIso = "2026-12-14",
            workoutCompletedByDate = emptyMap(),
        )
        // D(0) S(1) T(2) Q(3) Q(4) S(5) S(6): 1º de janeiro de 2027 é sexta -> índice 5
        val jan1Index = jan2027.indexOfFirst { it.dateIso == "2027-01-01" }
        assertEquals(5, jan1Index)
        assertEquals(WorkoutDay.FRIDAY, jan2027[jan1Index].scheduledDay)
        // Sábado (2/jan) = índice 6, Domingo (3/jan) = índice 7 (col 0)
        assertTrue(jan2027[6].isWeekend)
        assertTrue(jan2027[7].isWeekend)

        val dec2026 = CalendarMonthBuilder.buildMonthCells(
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            todayIso = "2026-12-26",
            firstUseDateIso = "2026-12-26",
            workoutCompletedByDate = emptyMap(),
        )
        // 1º de dezembro de 2026 é terça -> índice 2
        val dec1Index = dec2026.indexOfFirst { it.dateIso == "2026-12-01" }
        assertEquals(2, dec1Index)
        assertEquals(WorkoutDay.TUESDAY, dec2026[dec1Index].scheduledDay)
    }

    @Test
    fun `bi-set alternates A then B and only triggers timer after second partner`() {
        val raw = FactoryWorkouts.buildAll()
            .filter { it.dayCode == WorkoutDay.MONDAY.dayCode }
            .mapIndexed { idx, e -> e.copy(id = idx.toLong() + 1L) }

        val onlyBiSet = raw.filter { it.biSetGroup == "seg_triceps" }
        val rope = onlyBiSet.first { it.biSetPosition == 0 }
        val skull = onlyBiSet.first { it.biSetPosition == 1 }

        assertEquals(rope.id, WorkoutProgression.findCurrentStepId(onlyBiSet))
        assertFalse(WorkoutProgression.shouldStartRestTimer(rope, onlyBiSet))

        val afterRope1 = listOf(rope.copy(completedSets = 1), skull)
        assertEquals(skull.id, WorkoutProgression.findCurrentStepId(afterRope1))
        assertTrue(WorkoutProgression.shouldStartRestTimer(skull, afterRope1))

        assertTrue(WorkoutProgression.shouldStartRestTimer(rope, listOf(rope)))

        val finalCardio = raw.first { it.category == StepCategory.CARDIO.dbValue }
        assertFalse(WorkoutProgression.shouldStartRestTimer(finalCardio, raw))
        assertNotNull(finalCardio.id)
    }
}
