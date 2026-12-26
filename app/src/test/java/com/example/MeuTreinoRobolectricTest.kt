package com.example

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.LightWarmupSets
import com.example.data.StepCategory
import com.example.data.WorkoutDay
import com.example.data.WorkoutRepository
import com.example.timer.RestTimerAlarmHelper
import com.example.timer.RestTimerAlarmReceiver
import com.example.timer.RestTimerController
import com.example.timer.RestTimerState
import com.example.ui.WorkoutScreen
import com.example.ui.WorkoutViewModel
import com.example.ui.theme.MeuTreinoTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MeuTreinoRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Application
    private lateinit var db: AppDatabase
    private lateinit var repository: WorkoutRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        RestTimerController.stopAlarm(context, notifyService = false)
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorkoutRepository(db.exerciseDao())
    }

    @After
    fun tearDown() {
        RestTimerController.stopAlarm(context, notifyService = false)
        db.close()
    }

    @Test
    fun `persists working sets, light warmup sets, and cardio km without shifting set numbers`() = runTest {
        repository.ensureSeeded()
        val mondayBefore = repository.getDay(WorkoutDay.MONDAY)
        val bench = mondayBefore.first { it.name == "Supino reto" }
        val treadmill = mondayBefore.first { it.category == StepCategory.CARDIO.dbValue }

        // Série leve 1 (-1) não deve sobrescrever a carga de trabalho nem contar como série 1/4
        repository.completeSet(bench, setNumber = LightWarmupSets.SET_1_NUMBER, loadKg = "30", reps = "12")
        assertEquals(0, repository.getDay(WorkoutDay.MONDAY).first { it.id == bench.id }.completedSets)

        // Série de trabalho 1 salva carga padrão e incrementa progresso
        val shouldStart = repository.completeSet(bench, setNumber = 1, loadKg = "60", reps = "8")
        assertTrue(shouldStart)

        val cardioStart = repository.completeSet(treadmill, setNumber = 1, loadKg = "", reps = "", distanceKm = "3,2")
        assertFalse(cardioStart)

        val reopenedRepo = WorkoutRepository(db.exerciseDao())
        val benchAfter = reopenedRepo.getDay(WorkoutDay.MONDAY).first { it.name == "Supino reto" }
        assertEquals("60", benchAfter.loadKg)
        assertEquals(1, benchAfter.completedSets)

        val cardioSets = reopenedRepo.observeCurrentSetsForExercise(WorkoutDay.MONDAY, treadmill.id).first()
        assertEquals("3,2", cardioSets.single().distanceKm)
    }

    @Test
    fun `new week starts unchecked while keeping previous workout history`() = runTest {
        val week1Millis = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val week2Millis = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 21, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val repoWeek1 = WorkoutRepository(db.exerciseDao()) { week1Millis }
        repoWeek1.ensureSeeded()
        val bench = repoWeek1.getDay(WorkoutDay.MONDAY).first { it.name == "Supino reto" }
        repoWeek1.completeSet(bench, setNumber = 1, loadKg = "60", reps = "8")
        repoWeek1.completeSet(bench, setNumber = 2, loadKg = "62", reps = "6")
        assertEquals(2, repoWeek1.getDay(WorkoutDay.MONDAY).first { it.id == bench.id }.completedSets)

        val repoWeek2 = WorkoutRepository(db.exerciseDao()) { week2Millis }
        val benchWeek2 = repoWeek2.getDay(WorkoutDay.MONDAY).first { it.id == bench.id }
        assertEquals(0, benchWeek2.completedSets)

        val lastSession = repoWeek2.observeLastSessionForExercise(WorkoutDay.MONDAY, bench.id).first()
        assertNotNull(lastSession)
        assertEquals("2026-12-14", lastSession!!.workoutDateIso)
        assertEquals(2, lastSession.sets.size)
    }

    @Test
    fun `migration 1 to 2 preserves existing exercises and completed sets`() = runTest {
        val dbName = "migration_test.db"
        context.deleteDatabase(dbName)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `exercises` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `dayCode` INTEGER NOT NULL,
                            `category` TEXT NOT NULL,
                            `sortOrder` INTEGER NOT NULL,
                            `name` TEXT NOT NULL,
                            `sets` INTEGER NOT NULL,
                            `reps` TEXT NOT NULL,
                            `completedSets` INTEGER NOT NULL,
                            `loadKg` TEXT NOT NULL,
                            `biSetGroup` TEXT,
                            `biSetPosition` INTEGER NOT NULL,
                            `isDropSetLast` INTEGER NOT NULL,
                            `warmupPercent` INTEGER,
                            `isCustom` INTEGER NOT NULL,
                            `notes` TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO `exercises`
                        (`id`, `dayCode`, `category`, `sortOrder`, `name`, `sets`, `reps`, `completedSets`, `loadKg`, `biSetGroup`, `biSetPosition`, `isDropSetLast`, `warmupPercent`, `isCustom`, `notes`)
                        VALUES (1, 1, 'EXERCISE', 10, 'Supino reto', 4, '6-8', 2, '70', NULL, 0, 0, NULL, 0, '')
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val rawHelper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        val rawDb = rawHelper.writableDatabase
        AppDatabase.MIGRATION_1_2.migrate(rawDb)

        val migratedSets = rawDb.query("SELECT exerciseId, setNumber, loadKg FROM completed_sets ORDER BY setNumber ASC")
        assertEquals(2, migratedSets.count)
        assertTrue(migratedSets.moveToFirst())
        assertEquals("70", migratedSets.getString(2))
        migratedSets.close()

        rawHelper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `rest timer 2-30 enters ringing state on alarm and clears on stopAlarm`() {
        val startMs = 1_798_320_000_000L
        RestTimerController.start(context, nowMs = startMs, notifyService = false)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        assertNotNull(Shadows.shadowOf(alarmManager).nextScheduledAlarm)

        RestTimerController.restoreFromPrefs(context, nowMs = startMs + 90_000L)
        assertEquals("1:00", RestTimerController.state.value.formattedTime())

        val endMs = startMs + RestTimerState.REST_DURATION_MS
        val receiver = RestTimerAlarmReceiver()
        val intent = Intent(context, RestTimerAlarmReceiver::class.java).apply {
            putExtra(RestTimerAlarmHelper.EXTRA_END_TIME_MS, endMs)
        }
        receiver.onReceive(context, intent)

        assertFalse(RestTimerController.state.value.isRunning)
        assertTrue(RestTimerController.state.value.isRinging)

        RestTimerController.stopAlarm(context, notifyService = false)
        assertFalse(RestTimerController.state.value.isRinging)
    }

    @Test
    fun `restoreFromPrefs triggers ringing when timer expired within 60s`() {
        val startMs = 1_798_320_000_000L
        RestTimerController.start(context, nowMs = startMs, notifyService = false)
        val endMs = startMs + RestTimerState.REST_DURATION_MS

        // Simula retorno ao app 10 s após o término (ex.: Doze atrasou o receiver)
        RestTimerController.restoreFromPrefs(context, nowMs = endMs + 10_000L)
        assertFalse(RestTimerController.state.value.isRunning)
        assertTrue(RestTimerController.state.value.isRinging)

        RestTimerController.stopAlarm(context, notifyService = false)
    }

    @Test
    fun `removeExercise preserves history while syncing workout completion and calendar summary`() = runTest {
        val monMillis = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
        }.timeInMillis
        val repo = WorkoutRepository(db.exerciseDao()) { monMillis }
        repo.ensureSeeded()

        val initialMon = repo.getDay(WorkoutDay.MONDAY)
        val initialTotal = initialMon.sumOf { it.sets }

        // Adiciona exercício extra e conclui uma série
        val extraId = repo.addExercise("Crucifixo reto", sets = 2, reps = "12", day = WorkoutDay.MONDAY)
        val monWithExtra = repo.getDay(WorkoutDay.MONDAY)
        val extraEx = monWithExtra.first { it.id == extraId }
        repo.completeSet(extraEx, setNumber = 1, loadKg = "20", reps = "12")
        val afterAdd = repo.observeCalendarSummary().first()
        assertEquals(1 to (initialTotal + 2), afterAdd["2026-12-14"])

        // Remove o exercício extra: histórico fica preservado e o total ativo volta ao original
        repo.removeExercise(extraId)
        val afterRemove = repo.observeCalendarSummary().first()
        assertEquals(0 to initialTotal, afterRemove["2026-12-14"])
        val preservedSets = db.exerciseDao().getSetsForWorkout(
            repo.getOrCreateCurrentWorkout(WorkoutDay.MONDAY).id
        ).filter { it.exerciseId == extraId }
        assertEquals(1, preservedSets.size)
        assertEquals("20", preservedSets.single().loadKg)
    }

    @Test
    fun `calendar detail uses clicked Wednesday date instead of today for km target`() = runTest {
        val decMillis = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 16, 10, 0, 0) // Semana 1 = 7 km
        }.timeInMillis
        val repo = WorkoutRepository(db.exerciseDao()) { decMillis }
        repo.ensureSeeded()

        val futureWedCell = com.example.data.CalendarDayCell(
            dateIso = "2027-01-13", // Semana 5 = 9 km
            dayOfMonth = 13,
            isCurrentMonth = true,
            isToday = false,
            isWeekend = false,
            scheduledDay = WorkoutDay.WEDNESDAY,
            status = com.example.data.CalendarDayStatus.FUTURE,
        )
        val detail = repo.getCalendarDayDetail(futureWedCell)
        assertTrue(detail.plannedLines.any { it.contains("9 km") })
    }

    @Test
    fun `tapping Leg press shows light sets inside detail screen and calendar tab renders month view`() {
        runBlocking { repository.ensureSeeded() }
        val viewModel = WorkoutViewModel(context, repository)

        composeRule.setContent {
            MeuTreinoTheme {
                WorkoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Vai para Quinta e garante que não existe seção "AQUECIMENTO"
        composeRule.onNodeWithTag("day_tab_qui").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText("Leg press")).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeRule.onAllNodes(hasText("AQUECIMENTO")).fetchSemanticsNodes().isEmpty())

        // Abre Leg press e verifica as 2 séries leves internas
        composeRule.onNodeWithText("Leg press").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText("Último treino")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("detail_sets_list").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Série leve 1 (50%)").assertExists()

        // Volta e abre aba Calendário
        composeRule.onNodeWithTag("detail_back_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText("Quinta • Pernas")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("main_tab_calendar").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("calendar_screen"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("calendar_screen").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Completo").assertExists()
        composeRule.onNodeWithTag("calendar_screen").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_day_detail_card").assertExists()
    }
}
