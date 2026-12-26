package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.WeekClock
import com.example.data.WorkoutRepository
import com.example.ui.WorkoutScreen
import com.example.ui.WorkoutViewModel
import com.example.ui.theme.MeuTreinoTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class CalendarNarrowScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Application
    private lateinit var db: AppDatabase
    private lateinit var repository: WorkoutRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorkoutRepository(db.exerciseDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `narrow 360dp calendar uses D S T Q Q S S, aligns Jan 1 2027 to Friday, and clamps detail card to displayed month`() {
        runBlocking { repository.ensureSeeded() }
        val viewModel = WorkoutViewModel(context, repository)

        composeRule.setContent {
            MeuTreinoTheme {
                WorkoutScreen(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Abre aba Calendário no mês atual do celular com hoje selecionado
        composeRule.onNodeWithTag("main_tab_calendar").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("calendar_screen")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        val expectedHeaders = listOf("D", "S", "T", "Q", "Q", "S", "S")
        expectedHeaders.forEachIndexed { idx, letter ->
            val node = composeRule.onNodeWithTag("calendar_header_col_$idx")
            node.assertIsDisplayed()
            assertEquals(letter, node.fetchSemanticsNode().config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }.joinToString("") { it.text })
        }

        // Verifica que todas as 7 colunas cabem em 360 dp sem estourar a direita
        val col0Bounds = composeRule.onNodeWithTag("calendar_header_col_0").fetchSemanticsNode().boundsInRoot
        val col6Bounds = composeRule.onNodeWithTag("calendar_header_col_6").fetchSemanticsNode().boundsInRoot
        val density = context.resources.displayMetrics.density
        assertTrue(col0Bounds.left >= 0f)
        assertTrue(col6Bounds.right <= 360f * density + 1f)

        // Confirma que abre no mês atual com hoje selecionado no cartão de detalhes
        val todayIso = WeekClock.currentDateIso()
        val parts = todayIso.split("-")
        val todayBr = "${parts[2]}/${parts[1]}/${parts[0]}"
        assertEquals(todayIso, viewModel.calendarUiState.value.selectedDateIso)
        composeRule.onNodeWithTag("calendar_screen").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNode(
            hasTestTag("calendar_day_detail_card") and
                hasAnyDescendant(hasText(todayBr, substring = true))
        ).assertExists()

        // Navega até Janeiro 2027 (independente da data atual do host)
        val cal = Calendar.getInstance()
        val currentYm = cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
        val targetYm = 2027 * 12 + Calendar.JANUARY
        val delta = targetYm - currentYm
        composeRule.onNodeWithTag("calendar_screen").performScrollToIndex(0)
        composeRule.waitForIdle()
        repeat(abs(delta)) {
            if (delta > 0) {
                composeRule.onNodeWithTag("calendar_next_month").performClick()
            } else {
                composeRule.onNodeWithTag("calendar_prev_month").performClick()
            }
            composeRule.waitForIdle()
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.calendarUiState.value.year == 2027 &&
                viewModel.calendarUiState.value.monthZeroBased == Calendar.JANUARY
        }
        composeRule.waitForIdle()

        // Cartão de detalhes deve mostrar um dia de 01/2027, nunca de outro mês
        val janSelected = viewModel.calendarUiState.value.selectedDateIso
        assertTrue("Expected selected date in 2027-01 but got $janSelected", janSelected.startsWith("2027-01-"))

        // 1º de janeiro de 2027 (sexta) deve estar exatamente alinhado sob a coluna 5 (S)
        composeRule.onNodeWithTag("calendar_screen").performScrollToIndex(1)
        composeRule.waitForIdle()
        val col5Center = composeRule.onNodeWithTag("calendar_header_col_5").fetchSemanticsNode().boundsInRoot.center.x
        val jan1Center = composeRule.onNodeWithTag("calendar_day_2027-01-01").fetchSemanticsNode().boundsInRoot.center.x
        assertTrue("Jan 1 center ($jan1Center) should align with col 5 center ($col5Center)", abs(col5Center - jan1Center) < 4f)

        // Legenda e cartão de detalhes visíveis e dentro de 360 dp
        composeRule.onNodeWithTag("calendar_screen").performScrollToIndex(2)
        composeRule.waitForIdle()
        val legendBounds = composeRule.onNodeWithTag("calendar_screen").fetchSemanticsNode().boundsInRoot
        assertTrue(legendBounds.right <= 360f * density + 1f)

        composeRule.onNodeWithTag("calendar_screen").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNode(
            hasTestTag("calendar_day_detail_card") and
                hasAnyDescendant(hasText("/01/2027", substring = true))
        ).assertExists()
    }

    @Test
    fun `narrow 360dp large font keeps tabs and calendar within bounds and back returns from calendar`() {
        runBlocking { repository.ensureSeeded() }
        val viewModel = WorkoutViewModel(context, repository)
        val density = context.resources.displayMetrics.density
        val maxRightPx = 360f * density + 1f
        lateinit var rootView: android.view.View
        lateinit var backDispatcher: androidx.activity.OnBackPressedDispatcher

        composeRule.setContent {
            rootView = androidx.compose.ui.platform.LocalView.current
            backDispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                    density = density,
                    fontScale = 1.35f,
                )
            ) {
                MeuTreinoTheme {
                    WorkoutScreen(viewModel = viewModel)
                }
            }
        }
        composeRule.waitForIdle()

        // Barra inferior e abas cabem dentro de 360 dp com fonte grande
        val workoutTabBounds = composeRule.onNodeWithTag("main_tab_workout").fetchSemanticsNode().boundsInRoot
        val calendarTabBounds = composeRule.onNodeWithTag("main_tab_calendar").fetchSemanticsNode().boundsInRoot
        assertTrue(workoutTabBounds.left >= -1f)
        assertTrue(calendarTabBounds.right <= maxRightPx)

        // Navega para Calendário e aperta Voltar do Android -> volta para Treino
        composeRule.onNodeWithTag("main_tab_calendar").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("calendar_screen")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.runOnUiThread { backDispatcher.onBackPressed() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("day_tab_seg")).fetchSemanticsNodes().isNotEmpty()
        }

        // Abre um exercício e confirma que keepScreenOn está ativo; ao voltar, desativa
        composeRule.onNodeWithTag("day_tab_seg").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText("Supino reto")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasText("Supino reto")).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("detail_back_button")).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("keepScreenOn should be enabled in exercise detail", rootView.keepScreenOn)

        composeRule.onNodeWithTag("detail_back_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("day_tab_seg")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        assertEquals(false, rootView.keepScreenOn)
    }
}
