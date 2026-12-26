package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MeuTreinoApp
import com.example.data.CalendarDayCell
import com.example.data.CalendarDayDetail
import com.example.data.CalendarMonthBuilder
import com.example.data.CompletedSetEntity
import com.example.data.ExerciseEntity
import com.example.data.FirstUseStore
import com.example.data.LastExerciseSession
import com.example.data.LightWarmupSets
import com.example.data.StepCategory
import com.example.data.WednesdayCardioPlan
import com.example.data.WeekClock
import com.example.data.WorkoutDay
import com.example.data.WorkoutProgression
import com.example.data.WorkoutRepository
import com.example.data.WorkoutScheduleCalculator
import com.example.timer.RestTimerController
import com.example.timer.RestTimerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

enum class AppTab {
    WORKOUT,
    CALENDAR,
}

private data class DetailQueryKey(
    val exerciseId: Long?,
    val day: WorkoutDay,
    val dayState: DayWorkoutUiState,
    val todayIso: String,
)

data class DayWorkoutUiState(
    val selectedDay: WorkoutDay = WorkoutDay.today(),
    val isLoading: Boolean = true,
    val exerciseItems: List<ExerciseEntity> = emptyList(),
    val cardioItems: List<ExerciseEntity> = emptyList(),
    val firstStrengthExerciseId: Long? = null,
    val currentStepId: Long? = null,
    val wednesdayPlan: WednesdayCardioPlan = WorkoutScheduleCalculator.wednesdayPlan(),
    val isWorkoutComplete: Boolean = false,
    val totalSetsCount: Int = 0,
    val completedSetsCount: Int = 0,
) {
    val allItems: List<ExerciseEntity> get() = exerciseItems + cardioItems
}

data class ExerciseDetailUiState(
    val exercise: ExerciseEntity? = null,
    val currentSets: List<CompletedSetEntity> = emptyList(),
    val lastSession: LastExerciseSession? = null,
    val hasLightWarmupSets: Boolean = false,
    val wednesdayPlan: WednesdayCardioPlan = WorkoutScheduleCalculator.wednesdayPlan(),
    val biSetPartnerName: String? = null,
    val willTriggerTimerOnNextSet: Boolean = false,
)

data class CalendarUiState(
    val year: Int = Calendar.getInstance().get(Calendar.YEAR),
    val monthZeroBased: Int = Calendar.getInstance().get(Calendar.MONTH),
    val todayIso: String = WeekClock.currentDateIso(),
    val firstUseDateIso: String = WeekClock.currentDateIso(),
    val cells: List<CalendarDayCell> = emptyList(),
    val selectedDateIso: String = WeekClock.currentDateIso(),
    val selectedDetail: CalendarDayDetail? = null,
) {
    val monthTitle: String get() = CalendarMonthBuilder.monthTitlePt(year, monthZeroBased)
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModel(
    application: Application,
    private val repository: WorkoutRepository,
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        repository = (application as MeuTreinoApp).repository,
    )

    private val _activeTab = MutableStateFlow(AppTab.WORKOUT)
    val activeTab: StateFlow<AppTab> = _activeTab

    private val _selectedDay = MutableStateFlow(WorkoutDay.today())
    val selectedDay: StateFlow<WorkoutDay> = _selectedDay

    private val _selectedExerciseId = MutableStateFlow<Long?>(null)
    val selectedExerciseId: StateFlow<Long?> = _selectedExerciseId

    private val _isSeeded = MutableStateFlow(false)

    private val _todayIso = MutableStateFlow(WeekClock.currentDateIso())
    private val _firstUseDateIso = MutableStateFlow(FirstUseStore.getOrInitFirstUseDateIso(application))

    private val initialCal = Calendar.getInstance()
    private val _calendarMonth = MutableStateFlow(
        initialCal.get(Calendar.YEAR) to initialCal.get(Calendar.MONTH)
    )
    private val _selectedCalendarDateIso = MutableStateFlow(_todayIso.value)
    private val _selectedCalendarDetail = MutableStateFlow<CalendarDayDetail?>(null)
    private var calendarDetailJob: kotlinx.coroutines.Job? = null
    private val _calendarSummaryFlow = repository.observeCalendarSummary()

    val timerState: StateFlow<RestTimerState> = RestTimerController.state

    val uiState: StateFlow<DayWorkoutUiState> = combine(
        _selectedDay,
        _isSeeded,
        combine(_selectedDay, _todayIso) { day, _ -> day }
            .flatMapLatest { day -> repository.observeDayWithCurrentProgress(day) },
        _todayIso,
    ) { day, seeded, items, _ ->
        val exercises = items.filter { it.category == StepCategory.EXERCISE.dbValue }
        val cardio = items.filter { it.category == StepCategory.CARDIO.dbValue }
        val firstStrength = exercises.firstOrNull()?.takeIf { day != WorkoutDay.WEDNESDAY }
        val totalSets = items.sumOf { it.sets }
        val doneSets = items.sumOf { it.completedSets.coerceAtMost(it.sets) }
        val currentStepId = WorkoutProgression.findCurrentStepId(items)

        DayWorkoutUiState(
            selectedDay = day,
            isLoading = !seeded,
            exerciseItems = exercises,
            cardioItems = cardio,
            firstStrengthExerciseId = firstStrength?.id,
            currentStepId = currentStepId,
            wednesdayPlan = WorkoutScheduleCalculator.wednesdayPlan(),
            isWorkoutComplete = totalSets > 0 && doneSets >= totalSets,
            totalSetsCount = totalSets,
            completedSetsCount = doneSets,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DayWorkoutUiState(selectedDay = WorkoutDay.today(), isLoading = true),
    )

    val detailUiState: StateFlow<ExerciseDetailUiState> = combine(
        _selectedExerciseId,
        _selectedDay,
        uiState,
        _todayIso,
    ) { exerciseId, day, dayState, todayIso ->
        DetailQueryKey(exerciseId, day, dayState, todayIso)
    }.flatMapLatest { (exerciseId, day, dayState, _) ->
        if (exerciseId == null) {
            flowOf(ExerciseDetailUiState())
        } else {
            val exercise = dayState.allItems.firstOrNull { it.id == exerciseId }
            val partnerName = exercise?.biSetGroup?.let { group ->
                dayState.allItems.firstOrNull { it.biSetGroup == group && it.id != exercise.id }?.name
            }
            val willTriggerTimer = exercise?.let {
                WorkoutProgression.shouldStartRestTimer(it, dayState.allItems)
            } ?: false
            val hasLightSets = exercise?.let {
                LightWarmupSets.hasLightSets(it, dayState.exerciseItems)
            } ?: false

            combine(
                repository.observeCurrentSetsForExercise(day, exerciseId),
                repository.observeLastSessionForExercise(day, exerciseId),
            ) { currentSets, lastSession ->
                ExerciseDetailUiState(
                    exercise = exercise,
                    currentSets = currentSets,
                    lastSession = lastSession,
                    hasLightWarmupSets = hasLightSets,
                    wednesdayPlan = dayState.wednesdayPlan,
                    biSetPartnerName = partnerName,
                    willTriggerTimerOnNextSet = willTriggerTimer,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExerciseDetailUiState(),
    )

    val calendarUiState: StateFlow<CalendarUiState> = combine(
        _calendarMonth,
        _todayIso,
        _firstUseDateIso,
        _calendarSummaryFlow,
        combine(_selectedCalendarDateIso, _selectedCalendarDetail) { d, det -> d to det },
    ) { (year, month), todayIso, firstUseIso, summaryMap, (selectedDateIso, selectedDetail) ->
        val cells = CalendarMonthBuilder.buildMonthCells(
            year = year,
            monthZeroBased = month,
            todayIso = todayIso,
            firstUseDateIso = firstUseIso,
            workoutCompletedByDate = summaryMap,
        )
        val validSelectedDateIso = resolveDateInsideMonth(
            year = year,
            monthZeroBased = month,
            candidateIso = selectedDateIso,
            todayIso = todayIso,
        )
        // Nunca exibir detalhe de outro mês no cartão de detalhes
        val validSelectedDetail = selectedDetail?.takeIf { it.dateIso == validSelectedDateIso }
        CalendarUiState(
            year = year,
            monthZeroBased = month,
            todayIso = todayIso,
            firstUseDateIso = firstUseIso,
            cells = cells,
            selectedDateIso = validSelectedDateIso,
            selectedDetail = validSelectedDetail,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _isSeeded.value = true
            loadDetailForDisplayedMonth(_calendarMonth.value.first, _calendarMonth.value.second, _selectedCalendarDateIso.value)
        }
        // Atualiza a data automaticamente na virada do dia (sem loop pesado)
        viewModelScope.launch {
            while (isActive) {
                delay(WeekClock.millisUntilNextMidnight())
                refreshDateOnDayRollover()
            }
        }
        // Atualiza contador de pausa enquanto ativo
        viewModelScope.launch {
            RestTimerController.restoreFromPrefs(getApplication())
            while (isActive) {
                val state = RestTimerController.state.value
                if (state.isRunning) {
                    val now = System.currentTimeMillis()
                    RestTimerController.syncRemaining(now)
                    if (state.endTimeEpochMs > 0L && now >= state.endTimeEpochMs) {
                        RestTimerController.triggerAlarmIfDue(
                            context = getApplication(),
                            expectedEndTimeMs = state.endTimeEpochMs,
                            nowMs = now,
                            notifyService = true,
                        )
                    }
                    delay(250L)
                } else {
                    delay(750L)
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        val enteringCalendar = tab == AppTab.CALENDAR && _activeTab.value != AppTab.CALENDAR
        _activeTab.value = tab
        if (enteringCalendar) {
            // Sempre abre no mês atual do celular, com hoje selecionado
            refreshDateOnDayRollover()
            val todayIso = _todayIso.value
            val (todayYear, todayMonth) = yearMonthFromIso(todayIso)
            _calendarMonth.value = todayYear to todayMonth
            _selectedCalendarDateIso.value = todayIso
            _selectedCalendarDetail.value = null
            loadDetailForDisplayedMonth(todayYear, todayMonth, todayIso)
        }
    }

    fun selectDay(day: WorkoutDay) {
        _selectedExerciseId.value = null
        _selectedDay.value = day
    }

    fun openExerciseDetail(exerciseId: Long) {
        _selectedExerciseId.value = exerciseId
    }

    fun closeExerciseDetail() {
        _selectedExerciseId.value = null
    }

    fun previousCalendarMonth() {
        val (year, month) = _calendarMonth.value
        val (nextYear, nextMonth) = if (month == 0) (year - 1) to 11 else year to (month - 1)
        switchToCalendarMonth(nextYear, nextMonth)
    }

    fun nextCalendarMonth() {
        val (year, month) = _calendarMonth.value
        val (nextYear, nextMonth) = if (month == 11) (year + 1) to 0 else year to (month + 1)
        switchToCalendarMonth(nextYear, nextMonth)
    }

    private fun switchToCalendarMonth(year: Int, monthZeroBased: Int) {
        val targetDateIso = resolveDateInsideMonth(
            year = year,
            monthZeroBased = monthZeroBased,
            candidateIso = "",
            todayIso = _todayIso.value,
        )
        _calendarMonth.value = year to monthZeroBased
        _selectedCalendarDateIso.value = targetDateIso
        _selectedCalendarDetail.value = null
        loadDetailForDisplayedMonth(year, monthZeroBased, targetDateIso)
    }

    fun selectCalendarCell(cell: CalendarDayCell) {
        if (!cell.isCurrentMonth) return
        _selectedCalendarDateIso.value = cell.dateIso
        calendarDetailJob?.cancel()
        calendarDetailJob = viewModelScope.launch {
            _selectedCalendarDetail.value = repository.getCalendarDayDetail(cell)
        }
    }

    private fun loadDetailForDisplayedMonth(
        year: Int,
        monthZeroBased: Int,
        preferredDateIso: String,
    ) {
        calendarDetailJob?.cancel()
        val todayIso = _todayIso.value
        val firstUseIso = _firstUseDateIso.value
        val targetDateIso = resolveDateInsideMonth(year, monthZeroBased, preferredDateIso, todayIso)
        _selectedCalendarDateIso.value = targetDateIso

        calendarDetailJob = viewModelScope.launch {
            val summaryMap = _calendarSummaryFlow.first()
            val cells = CalendarMonthBuilder.buildMonthCells(
                year = year,
                monthZeroBased = monthZeroBased,
                todayIso = todayIso,
                firstUseDateIso = firstUseIso,
                workoutCompletedByDate = summaryMap,
            )
            val targetCell = cells.firstOrNull { it.isCurrentMonth && it.dateIso == targetDateIso }
                ?: return@launch
            val detail = repository.getCalendarDayDetail(targetCell)
            if (_selectedCalendarDateIso.value == targetDateIso &&
                _calendarMonth.value == (year to monthZeroBased)
            ) {
                _selectedCalendarDetail.value = detail
            }
        }
    }

    private fun resolveDateInsideMonth(
        year: Int,
        monthZeroBased: Int,
        candidateIso: String,
        todayIso: String,
    ): String {
        val monthPrefix = String.format(java.util.Locale.ROOT, "%04d-%02d-", year, monthZeroBased + 1)
        return when {
            candidateIso.startsWith(monthPrefix) -> candidateIso
            todayIso.startsWith(monthPrefix) -> todayIso
            else -> CalendarMonthBuilder.formatDateIso(year, monthZeroBased, 1)
        }
    }

    private fun yearMonthFromIso(dateIso: String): Pair<Int, Int> {
        val parts = dateIso.split("-")
        val fallback = Calendar.getInstance()
        val year = parts.getOrNull(0)?.toIntOrNull() ?: fallback.get(Calendar.YEAR)
        val month = parts.getOrNull(1)?.toIntOrNull()?.minus(1)?.coerceIn(0, 11)
            ?: fallback.get(Calendar.MONTH)
        return year to month
    }

    private fun refreshDateOnDayRollover() {
        val nowIso = WeekClock.currentDateIso()
        val previousTodayIso = _todayIso.value
        if (previousTodayIso != nowIso) {
            _todayIso.value = nowIso
            val (prevYear, prevMonth) = yearMonthFromIso(previousTodayIso)
            val (nowYear, nowMonth) = yearMonthFromIso(nowIso)
            if (_calendarMonth.value == (prevYear to prevMonth)) {
                _calendarMonth.value = nowYear to nowMonth
                _selectedCalendarDateIso.value = nowIso
                _selectedCalendarDetail.value = null
                loadDetailForDisplayedMonth(nowYear, nowMonth, nowIso)
            }
        }
        _firstUseDateIso.value = FirstUseStore.getOrInitFirstUseDateIso(getApplication())
    }

    fun onCompleteSet(
        item: ExerciseEntity,
        setNumber: Int,
        loadKg: String,
        reps: String,
        distanceKm: String = "",
    ) {
        viewModelScope.launch {
            val shouldStartTimer = repository.completeSet(
                item = item,
                setNumber = setNumber,
                loadKg = loadKg,
                reps = reps,
                distanceKm = distanceKm,
            )
            if (shouldStartTimer) {
                RestTimerController.start(getApplication())
            }
        }
    }

    fun onUndoSet(item: ExerciseEntity, setNumber: Int) {
        viewModelScope.launch {
            repository.undoSet(item, setNumber)
        }
    }

    fun onAddExercise(name: String, sets: Int, reps: String, day: WorkoutDay) {
        viewModelScope.launch {
            repository.addExercise(name, sets, reps, day)
        }
    }

    fun onRemoveExercise(id: Long) {
        viewModelScope.launch {
            if (_selectedExerciseId.value == id) {
                _selectedExerciseId.value = null
            }
            repository.removeExercise(id)
        }
    }

    fun onResetCurrentDay() {
        val day = _selectedDay.value
        viewModelScope.launch {
            repository.resetCurrentWeekDay(day)
        }
    }

    fun onSkipTimer() {
        RestTimerController.skip(getApplication())
    }

    fun onRestartTimer() {
        RestTimerController.restart(getApplication())
    }

    fun onStopAlarm() {
        RestTimerController.stopAlarm(getApplication())
    }

    fun refreshTimerOnResume() {
        RestTimerController.restoreFromPrefs(getApplication())
        refreshDateOnDayRollover()
    }
}
