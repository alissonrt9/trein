package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ExerciseEntity
import com.example.data.FirstUseStore
import com.example.data.StepCategory
import com.example.data.WorkoutDay
import com.example.timer.RestTimerAlarmHelper
import com.example.ui.theme.DialogGlassBg
import com.example.ui.theme.GlassRimTopBright
import com.example.ui.theme.GlassTintActive
import com.example.ui.theme.TextWhite
import com.example.ui.theme.TextWhiteMuted
import com.example.ui.theme.TextWhiteSecondary

@Composable
fun WorkoutScreen(
    viewModel: WorkoutViewModel,
) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val calendarState by viewModel.calendarUiState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailUiState.collectAsStateWithLifecycle()
    val selectedExerciseId by viewModel.selectedExerciseId.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showAddDialog by remember { mutableStateOf(false) }
    var exerciseToRemove by remember { mutableStateOf<ExerciseEntity?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var bannerDismissed by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var canExactAlarm by remember {
        mutableStateOf(RestTimerAlarmHelper.canScheduleExactAlarms(context))
    }
    var ignoringBattery by remember {
        mutableStateOf(RestTimerAlarmHelper.isIgnoringBatteryOptimizations(context))
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    // Na primeira abertura, pede a permissão de notificação uma única vez (Android 13+)
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotificationPermission &&
            FirstUseStore.shouldPromptNotificationOnFirstLaunch(context)
        ) {
            FirstUseStore.markNotificationPrompted(context)
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Botão voltar do Android na aba Calendário retorna para a aba Treino
    BackHandler(enabled = selectedExerciseId == null && activeTab == AppTab.CALENDAR) {
        viewModel.selectTab(AppTab.WORKOUT)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTimerOnResume()
                hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                canExactAlarm = RestTimerAlarmHelper.canScheduleExactAlarms(context)
                ignoringBattery = RestTimerAlarmHelper.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val showPermissionBanner = !bannerDismissed &&
        (!hasNotificationPermission || !canExactAlarm || !ignoringBattery)

    LiquidGlassBackdrop {
        // Expansão estilo One UI (mola curta 220-300 ms, interrompível) ao abrir exercício
        AnimatedContent(
            targetState = selectedExerciseId != null,
            transitionSpec = {
                if (targetState) {
                    (scaleIn(
                        initialScale = 0.92f,
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 460f),
                    ) + fadeIn(tween(220))) togetherWith
                        (scaleOut(targetScale = 0.96f, animationSpec = tween(180)) + fadeOut(tween(180)))
                } else {
                    (scaleIn(initialScale = 0.96f, animationSpec = tween(220)) + fadeIn(tween(200))) togetherWith
                        (scaleOut(
                            targetScale = 0.92f,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 480f),
                        ) + fadeOut(tween(200)))
                }
            },
            label = "expandExerciseTransition",
        ) { showingDetail ->
            if (showingDetail) {
                ExerciseDetailScreen(
                    detailState = detailState,
                    selectedDay = uiState.selectedDay,
                    timerState = timerState,
                    onBack = viewModel::closeExerciseDetail,
                    onCompleteSet = viewModel::onCompleteSet,
                    onUndoSet = viewModel::onUndoSet,
                    onSkipTimer = viewModel::onSkipTimer,
                    onRestartTimer = viewModel::onRestartTimer,
                    onStopAlarm = viewModel::onStopAlarm,
                )
            } else {
                val glassState = LocalLiquidGlassState.current
                val contentBackdropLayer = rememberGraphicsLayer()
                DisposableEffect(glassState, contentBackdropLayer) {
                    glassState?.contentBackdropLayer = contentBackdropLayer
                    onDispose {
                        if (glassState?.contentBackdropLayer === contentBackdropLayer) {
                            glassState.contentBackdropLayer = null
                        }
                    }
                }
                val layoutDirection = LocalLayoutDirection.current

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (timerState.isRunning || timerState.isRinging) {
                                InlineRestTimerGlassCard(
                                    timerState = timerState,
                                    useDynamicContentBlur = true,
                                    onSkip = viewModel::onSkipTimer,
                                    onRestart = viewModel::onRestartTimer,
                                    onStopAlarm = viewModel::onStopAlarm,
                                    modifier = Modifier.widthIn(max = 640.dp),
                                )
                            }
                            MainTabGlassBar(
                                activeTab = activeTab,
                                onSelectTab = viewModel::selectTab,
                                modifier = Modifier.widthIn(max = 420.dp),
                            )
                        }
                    },
                ) { innerPadding ->
                    val bottomBarInset = innerPadding.calculateBottomPadding() + 14.dp
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                glassState?.contentOriginInRoot = coords.positionInRoot()
                            }
                            .drawWithContent {
                                if (size.width <= 0f || size.height <= 0f) return@drawWithContent
                                if (!contentBackdropLayer.isReleased) {
                                    contentBackdropLayer.record {
                                        this@drawWithContent.drawContent()
                                    }
                                    drawLayer(contentBackdropLayer)
                                } else {
                                    drawContent()
                                }
                            }
                            .padding(
                                top = innerPadding.calculateTopPadding(),
                                start = innerPadding.calculateStartPadding(layoutDirection),
                                end = innerPadding.calculateEndPadding(layoutDirection),
                            ),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 16.dp),
                        ) {
                            // Cabeçalho
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.app_name).uppercase(),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = TextWhite,
                                    )
                                    val sub = if (activeTab == AppTab.WORKOUT) {
                                        "${uiState.selectedDay.fullName} • ${uiState.selectedDay.focusTitle}"
                                    } else {
                                        calendarState.monthTitle
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = TextWhiteSecondary,
                                    )
                                }
                                if (activeTab == AppTab.WORKOUT && uiState.completedSetsCount > 0) {
                                    TextButton(
                                        onClick = { showResetDialog = true },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("reset_day_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = TextWhiteSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.reset_day),
                                            color = TextWhiteSecondary,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }

                            // Conteúdo deslizante entre Treino e Calendário (One UI 220-280ms)
                            AnimatedContent(
                                targetState = activeTab,
                                transitionSpec = {
                                    if (targetState == AppTab.CALENDAR) {
                                        (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220))) togetherWith
                                            (slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(180)))
                                    } else {
                                        (slideInHorizontally(tween(260)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                                            (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(180)))
                                    }
                                },
                                label = "mainTabContent",
                            ) { tab ->
                                if (tab == AppTab.CALENDAR) {
                                    CalendarTabContent(
                                        state = calendarState,
                                        bottomContentPadding = bottomBarInset,
                                        onPreviousMonth = viewModel::previousCalendarMonth,
                                        onNextMonth = viewModel::nextCalendarMonth,
                                        onSelectCell = viewModel::selectCalendarCell,
                                    )
                                } else {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        DaySelectorStrip(
                                            selectedDay = uiState.selectedDay,
                                            onSelectDay = viewModel::selectDay,
                                        )
                                        Spacer(Modifier.height(10.dp))

                                        if (uiState.isLoading) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CircularProgressIndicator(color = TextWhite)
                                            }
                                        } else {
                                            val isWednesday = uiState.selectedDay == WorkoutDay.WEDNESDAY
                                            LazyColumn(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .testTag("workout_list"),
                                                contentPadding = PaddingValues(bottom = bottomBarInset),
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                if (uiState.isWorkoutComplete) {
                                                    item(key = "workout_done_banner") {
                                                        LiquidGlassSurface(
                                                            variant = GlassVariant.ACTIVE,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("workout_complete_banner"),
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(18.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.CheckCircle,
                                                                    contentDescription = null,
                                                                    tint = TextWhite,
                                                                    modifier = Modifier.size(32.dp),
                                                                )
                                                                Spacer(Modifier.width(12.dp))
                                                                Column {
                                                                    Text(
                                                                        text = stringResource(R.string.workout_done_title),
                                                                        style = MaterialTheme.typography.titleLarge,
                                                                        color = TextWhite,
                                                                    )
                                                                    Text(
                                                                        text = stringResource(R.string.workout_done_subtitle),
                                                                        style = MaterialTheme.typography.bodyMedium,
                                                                        color = TextWhiteSecondary,
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                // Sem seção de aquecimento separada: apenas EXERCÍCIOS
                                                if (uiState.exerciseItems.isNotEmpty() || !isWednesday) {
                                                    item(key = "header_exercises") {
                                                        val done = uiState.exerciseItems.sumOf { it.completedSets }
                                                        val total = uiState.exerciseItems.sumOf { it.sets }
                                                        SectionHeaderRow(
                                                            title = stringResource(R.string.section_exercises),
                                                            icon = categoryIcon(StepCategory.EXERCISE),
                                                            trailing = "$done/$total",
                                                        )
                                                    }
                                                    items(
                                                        items = uiState.exerciseItems,
                                                        key = { "exercise_${it.id}" },
                                                    ) { item ->
                                                        ExerciseSummaryGlassCard(
                                                            item = item,
                                                            isCurrent = item.id == uiState.currentStepId,
                                                            hasLightSets = item.id == uiState.firstStrengthExerciseId,
                                                            wednesdayPlan = uiState.wednesdayPlan,
                                                            isWednesday = isWednesday,
                                                            onClick = { viewModel.openExerciseDetail(item.id) },
                                                            onRequestRemove = { exerciseToRemove = item },
                                                        )
                                                    }
                                                }

                                                // Botão "+ Exercício"
                                                item(key = "add_exercise_button") {
                                                    LiquidGlassSurface(
                                                        variant = GlassVariant.PRIMARY_CTA,
                                                        shape = RoundedCornerShape(22.dp),
                                                        cornerRadiusForSpec = 22.dp,
                                                        realBlur = true,
                                                        onClick = { showAddDialog = true },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 56.dp)
                                                            .testTag("add_exercise_button"),
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 15.dp),
                                                            horizontalArrangement = Arrangement.Center,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Add,
                                                                contentDescription = null,
                                                                tint = TextWhite,
                                                                modifier = Modifier.size(22.dp),
                                                            )
                                                            Spacer(Modifier.width(8.dp))
                                                            Text(
                                                                text = stringResource(R.string.add_exercise),
                                                                style = MaterialTheme.typography.titleMedium,
                                                                color = TextWhite,
                                                            )
                                                        }
                                                    }
                                                }

                                                // Único cartão de CARDIO com os km do dia
                                                if (uiState.cardioItems.isNotEmpty()) {
                                                    item(key = "header_cardio") {
                                                        SectionHeaderRow(
                                                            title = stringResource(R.string.section_cardio),
                                                            icon = categoryIcon(StepCategory.CARDIO),
                                                            trailing = if (isWednesday) {
                                                                "Semana ${uiState.wednesdayPlan.weekNumber}"
                                                            } else {
                                                                "3 km total"
                                                            },
                                                        )
                                                    }
                                                    items(
                                                        items = uiState.cardioItems,
                                                        key = { "cardio_${it.id}" },
                                                    ) { item ->
                                                        ExerciseSummaryGlassCard(
                                                            item = item,
                                                            isCurrent = item.id == uiState.currentStepId,
                                                            hasLightSets = false,
                                                            wednesdayPlan = uiState.wednesdayPlan,
                                                            isWednesday = isWednesday,
                                                            onClick = { viewModel.openExerciseDetail(item.id) },
                                                            onRequestRemove = { exerciseToRemove = item },
                                                        )
                                                    }
                                                } else if (uiState.selectedDay == WorkoutDay.THURSDAY) {
                                                    item(key = "no_cardio_note") {
                                                        Text(
                                                            text = "Sem cardio na quinta-feira.",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = TextWhiteMuted,
                                                            modifier = Modifier.padding(top = 6.dp, bottom = 12.dp, start = 4.dp),
                                                        )
                                                    }
                                                }

                                                if (showPermissionBanner) {
                                                    item(key = "battery_banner") {
                                                        PermissionBatteryBanner(
                                                            needsNotification = !hasNotificationPermission,
                                                            needsExactAlarm = !canExactAlarm,
                                                            needsBatteryUnrestricted = !ignoringBattery,
                                                            onRequestNotification = {
                                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                                }
                                                            },
                                                            onOpenExactAlarm = {
                                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                                    runCatching {
                                                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                                            data = Uri.parse("package:${context.packageName}")
                                                                        }
                                                                        context.startActivity(intent)
                                                                    }
                                                                }
                                                            },
                                                            onOpenBatterySettings = {
                                                                runCatching {
                                                                    context.startActivity(
                                                                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                                                    )
                                                                }
                                                            },
                                                            onDismiss = { bannerDismissed = true },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddExerciseDialog(
            initialDay = uiState.selectedDay,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, sets, reps, day ->
                viewModel.onAddExercise(name, sets, reps, day)
                showAddDialog = false
                if (day != uiState.selectedDay) {
                    viewModel.selectDay(day)
                }
            },
        )
    }

    exerciseToRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { exerciseToRemove = null },
            containerColor = DialogGlassBg,
            titleContentColor = TextWhite,
            shape = RoundedCornerShape(30.dp),
            title = { Text(stringResource(R.string.remove_exercise_title)) },
            text = {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextWhiteSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.onRemoveExercise(target.id)
                        exerciseToRemove = null
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GlassTintActive,
                        contentColor = TextWhite,
                    ),
                    border = BorderStroke(1.dp, GlassRimTopBright),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_remove_exercise_button"),
                ) {
                    Text(stringResource(R.string.dialog_remove))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { exerciseToRemove = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.dialog_cancel), color = TextWhiteSecondary)
                }
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = DialogGlassBg,
            titleContentColor = TextWhite,
            shape = RoundedCornerShape(30.dp),
            title = { Text(stringResource(R.string.reset_day_confirm_title)) },
            text = {
                Text(
                    text = stringResource(R.string.reset_day_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextWhiteSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.onResetCurrentDay()
                        showResetDialog = false
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GlassTintActive,
                        contentColor = TextWhite,
                    ),
                    border = BorderStroke(1.dp, GlassRimTopBright),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_reset_day_button"),
                ) {
                    Text(stringResource(R.string.dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.dialog_cancel), color = TextWhiteSecondary)
                }
            },
        )
    }
}
