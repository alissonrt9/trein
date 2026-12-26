package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CompletedSetEntity
import com.example.data.ExerciseEntity
import com.example.data.LightWarmupSets
import com.example.data.StepCategory
import com.example.data.WorkoutDay
import com.example.data.WorkoutScheduleCalculator
import com.example.timer.RestTimerState
import com.example.ui.theme.GlassRimSoft
import com.example.ui.theme.GlassTintActive
import com.example.ui.theme.GlassTintSubtle
import com.example.ui.theme.TextWhite
import com.example.ui.theme.TextWhiteMuted
import com.example.ui.theme.TextWhiteSecondary

@Composable
fun ExerciseDetailScreen(
    detailState: ExerciseDetailUiState,
    selectedDay: WorkoutDay,
    timerState: RestTimerState,
    onBack: () -> Unit,
    onCompleteSet: (item: ExerciseEntity, setNumber: Int, loadKg: String, reps: String, distanceKm: String) -> Unit,
    onUndoSet: (item: ExerciseEntity, setNumber: Int) -> Unit,
    onSkipTimer: () -> Unit,
    onRestartTimer: () -> Unit,
    onStopAlarm: () -> Unit,
) {
    BackHandler(onBack = onBack)

    // Mantém a tela acesa enquanto a tela do exercício estiver aberta
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = previous
        }
    }

    val exercise = detailState.exercise
    val isWednesday = selectedDay == WorkoutDay.WEDNESDAY

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (exercise == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Exercício não encontrado",
                        color = TextWhiteSecondary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                return@Box
            }

            val category = StepCategory.fromDb(exercise.category)
            val isCardio = category == StepCategory.CARDIO

            val defaultTargetKm = if (isCardio) {
                if (isWednesday) detailState.wednesdayPlan.targetKm.toString() else "3"
            } else ""

            val currentByNumber = remember(detailState.currentSets) {
                detailState.currentSets.associateBy { it.setNumber }
            }
            val lastByNumber = remember(detailState.lastSession) {
                detailState.lastSession?.sets?.associateBy { it.setNumber }.orEmpty()
            }

            val workingDoneCount = detailState.currentSets
                .count { !LightWarmupSets.isLightSetNumber(it.setNumber) }
                .coerceAtMost(exercise.sets)

            val lightSetsHint = stringResource(R.string.light_sets_hint)
            val baseLoadForLight = remember(exercise.loadKg, detailState.lastSession, currentByNumber) {
                currentByNumber[1]?.loadKg?.takeIf { it.isNotBlank() }
                    ?: detailState.lastSession?.sets?.firstOrNull()?.loadKg?.takeIf { it.isNotBlank() }
                    ?: exercise.loadKg
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp),
            ) {
                // Topo: voltar + nome + progresso
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassSurface(
                        shape = CircleShape,
                        variant = GlassVariant.DEFAULT,
                        cornerRadiusForSpec = 24.dp,
                        realBlur = true,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("detail_back_button"),
                        onClick = onBack,
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back_content_desc),
                                tint = TextWhite,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = exercise.name,
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp),
                            color = TextWhite,
                        )
                        val subtitle = when {
                            isCardio && isWednesday ->
                                "Semana ${detailState.wednesdayPlan.weekNumber} • Meta ${detailState.wednesdayPlan.targetKm} km"
                            exercise.sets == 1 -> exercise.reps
                            else -> "${exercise.sets}x ${exercise.reps}"
                        }
                        Text(
                            text = "$subtitle • $workingDoneCount/${exercise.sets}",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = TextWhiteSecondary,
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("detail_sets_list"),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Contador grande de pausa 2:30 na própria tela
                    if (timerState.isRunning || timerState.isRinging) {
                        item(key = "detail_timer") {
                            InlineRestTimerGlassCard(
                                timerState = timerState,
                                onSkip = onSkipTimer,
                                onRestart = onRestartTimer,
                                onStopAlarm = onStopAlarm,
                            )
                        }
                    }

                    // Regras de bi-set / drop set / cardio / séries leves
                    val ruleLines = buildList {
                        if (detailState.hasLightWarmupSets && baseLoadForLight.isBlank()) {
                            add(lightSetsHint)
                        }
                        if (exercise.biSetGroup != null && detailState.biSetPartnerName != null) {
                            if (detailState.willTriggerTimerOnNextSet) {
                                add("Bi-set com ${detailState.biSetPartnerName}: concluir aqui inicia pausa de 2:30.")
                            } else {
                                add("Bi-set com ${detailState.biSetPartnerName}: sem pausa até concluir o par.")
                            }
                        }
                        if (exercise.isDropSetLast) {
                            val d25 = WorkoutScheduleCalculator.calculateDropLoadKg(baseLoadForLight, 25)
                            val d20 = WorkoutScheduleCalculator.calculateDropLoadKg(baseLoadForLight, 20)
                            if (d25 != null && d20 != null) {
                                add("Drop set na última: cair para $d25 – $d20 (máx. 2 reduções).")
                            } else {
                                add("Drop set na última: reduzir 20–25% da carga (máx. 2 reduções).")
                            }
                        }
                        if (exercise.notes.isNotBlank()) {
                            add(exercise.notes)
                        }
                    }.distinct()

                    if (ruleLines.isNotEmpty()) {
                        item(key = "detail_rules") {
                            LiquidGlassSurface(
                                variant = GlassVariant.SUBTLE,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    ruleLines.forEach { line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextWhiteSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Histórico: Último treino deste exercício
                    item(key = "detail_last_workout") {
                        LiquidGlassSurface(
                            variant = GlassVariant.DEFAULT,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("last_workout_card"),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = TextWhiteSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.last_workout_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextWhite,
                                    )
                                    val lastDate = detailState.lastSession?.formattedDateBr()
                                    if (!lastDate.isNullOrBlank()) {
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = lastDate,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextWhiteSecondary,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                val lastSets = detailState.lastSession?.sets.orEmpty()
                                if (lastSets.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.last_workout_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextWhiteMuted,
                                    )
                                } else {
                                    val summary = if (isCardio) {
                                        lastSets.joinToString(" • ") {
                                            val km = it.distanceKm.ifBlank { defaultTargetKm }
                                            "$km km"
                                        }
                                    } else {
                                        lastSets.joinToString(" • ") { s ->
                                            val kg = s.loadKg.ifBlank { "—" }
                                            val r = s.reps.ifBlank { "—" }
                                            "S${s.setNumber}: ${kg}kg×$r"
                                        }
                                    }
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = TextWhiteSecondary,
                                    )
                                }
                            }
                        }
                    }

                    // 2 séries LEVES dentro do 1º exercício de força (50% e 70%)
                    if (detailState.hasLightWarmupSets) {
                        val lightSpecs = listOf(
                            Triple(LightWarmupSets.SET_1_NUMBER, LightWarmupSets.SET_1_PERCENT, LightWarmupSets.SET_1_REPS),
                            Triple(LightWarmupSets.SET_2_NUMBER, LightWarmupSets.SET_2_PERCENT, LightWarmupSets.SET_2_REPS),
                        )
                        val lightDone1 = currentByNumber.containsKey(LightWarmupSets.SET_1_NUMBER)
                        items(count = lightSpecs.size, key = { idx -> "light_${exercise.id}_$idx" }) { idx ->
                            val (setNum, pct, repsTarget) = lightSpecs[idx]
                            val saved = currentByNumber[setNum]
                            val autoKg = WorkoutScheduleCalculator.calculateWarmupLoadKg(baseLoadForLight, pct)
                                ?.replace(" kg", "")?.trim().orEmpty()
                            val isNext = saved == null && ((idx == 0) || lightDone1)

                            SetInputGlassRow(
                                exerciseId = exercise.id,
                                setNumber = setNum,
                                headerTitle = "Série leve ${idx + 1} ($pct%)",
                                isCardio = false,
                                isDone = saved != null,
                                isLightSet = true,
                                isDropSetRow = false,
                                isNextSet = isNext,
                                initialLoad = saved?.loadKg ?: autoKg,
                                initialReps = saved?.reps ?: repsTarget,
                                initialKm = "",
                                savedSet = saved,
                                onComplete = { load, reps, _ ->
                                    onCompleteSet(exercise, setNum, load, reps, "")
                                },
                                onUndo = {
                                    onUndoSet(exercise, setNum)
                                },
                            )
                        }
                    }

                    // Séries de trabalho (1..N) com pré-preenchimento da última vez
                    val allLightDone = !detailState.hasLightWarmupSets ||
                        (currentByNumber.containsKey(LightWarmupSets.SET_1_NUMBER) &&
                            currentByNumber.containsKey(LightWarmupSets.SET_2_NUMBER))
                    val firstIncompleteWorking = (1..exercise.sets).firstOrNull { !currentByNumber.containsKey(it) }

                    items(count = exercise.sets, key = { idx -> "set_${exercise.id}_${idx + 1}" }) { index ->
                        val setNumber = index + 1
                        val savedCurrent = currentByNumber[setNumber]
                        val lastForSet = lastByNumber[setNumber]
                            ?: detailState.lastSession?.sets?.lastOrNull()
                        val isDone = savedCurrent != null

                        val initialLoad = when {
                            savedCurrent != null -> savedCurrent.loadKg
                            lastForSet != null && lastForSet.loadKg.isNotBlank() -> lastForSet.loadKg
                            else -> exercise.loadKg
                        }
                        val initialReps = when {
                            savedCurrent != null -> savedCurrent.reps
                            lastForSet != null && lastForSet.reps.isNotBlank() -> lastForSet.reps
                            else -> exercise.reps
                        }
                        val initialKm = when {
                            savedCurrent != null -> savedCurrent.distanceKm
                            lastForSet != null && lastForSet.distanceKm.isNotBlank() -> lastForSet.distanceKm
                            else -> defaultTargetKm
                        }

                        SetInputGlassRow(
                            exerciseId = exercise.id,
                            setNumber = setNumber,
                            headerTitle = if (isCardio) "Cardio" else "Série $setNumber/${exercise.sets}",
                            isCardio = isCardio,
                            isDone = isDone,
                            isLightSet = false,
                            isDropSetRow = exercise.isDropSetLast && setNumber == exercise.sets,
                            isNextSet = !isDone && allLightDone && setNumber == firstIncompleteWorking,
                            initialLoad = initialLoad,
                            initialReps = initialReps,
                            initialKm = initialKm,
                            savedSet = savedCurrent,
                            onComplete = { load, reps, km ->
                                onCompleteSet(exercise, setNumber, load, reps, km)
                            },
                            onUndo = {
                                onUndoSet(exercise, setNumber)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetInputGlassRow(
    exerciseId: Long,
    setNumber: Int,
    headerTitle: String,
    isCardio: Boolean,
    isDone: Boolean,
    isLightSet: Boolean,
    isDropSetRow: Boolean,
    isNextSet: Boolean,
    initialLoad: String,
    initialReps: String,
    initialKm: String,
    savedSet: CompletedSetEntity?,
    onComplete: (load: String, reps: String, km: String) -> Unit,
    onUndo: () -> Unit,
) {
    var loadText by remember(exerciseId, setNumber, savedSet?.id) {
        mutableStateOf(initialLoad)
    }
    var userEditedLoad by remember(exerciseId, setNumber, savedSet?.id) {
        mutableStateOf(false)
    }
    var repsText by remember(exerciseId, setNumber, savedSet?.id) {
        mutableStateOf(initialReps)
    }
    var userEditedReps by remember(exerciseId, setNumber, savedSet?.id) {
        mutableStateOf(false)
    }
    var kmText by remember(exerciseId, setNumber, savedSet?.id) {
        mutableStateOf(initialKm)
    }
    var userEditedKm by remember(exerciseId, setNumber, savedSet?.id) {
        mutableStateOf(false)
    }

    LaunchedEffect(initialLoad) {
        if (!isDone && !userEditedLoad) {
            loadText = initialLoad
        }
    }
    LaunchedEffect(initialReps) {
        if (!isDone && !userEditedReps) {
            repsText = initialReps
        }
    }
    LaunchedEffect(initialKm) {
        if (!isDone && !userEditedKm) {
            kmText = initialKm
        }
    }

    val variant = when {
        isDone -> GlassVariant.SUBTLE
        isNextSet -> GlassVariant.ACTIVE
        else -> GlassVariant.DEFAULT
    }

    LiquidGlassSurface(
        variant = variant,
        realBlur = false,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isLightSet) "detail_light_set_$setNumber" else "detail_set_card_$setNumber"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 21.sp),
                    color = if (isDone) TextWhiteMuted else TextWhite,
                )
                if (isLightSet && !isDone) {
                    Spacer(Modifier.width(8.dp))
                    GlassBadgePill(text = stringResource(R.string.light_badge), emphasized = false)
                }
                if (isDropSetRow && !isDone) {
                    Spacer(Modifier.width(8.dp))
                    GlassBadgePill(text = stringResource(R.string.dropset_badge), emphasized = false)
                }
                Spacer(Modifier.weight(1f))
                if (isDone) {
                    GlassBadgePill(text = "FEITA", emphasized = false)
                }
            }

            Spacer(Modifier.height(12.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TextWhite,
                unfocusedBorderColor = GlassRimSoft,
                focusedLabelColor = TextWhite,
                unfocusedLabelColor = TextWhiteSecondary,
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                disabledBorderColor = GlassRimSoft.copy(alpha = 0.35f),
                disabledTextColor = TextWhiteMuted,
                disabledLabelColor = TextWhiteMuted,
                cursorColor = TextWhite,
                focusedContainerColor = GlassTintActive,
                unfocusedContainerColor = GlassTintSubtle,
            )

            if (isCardio) {
                OutlinedTextField(
                    value = kmText,
                    onValueChange = { raw ->
                        userEditedKm = true
                        kmText = filterSingleDecimal(raw, maxLen = 5)
                    },
                    label = { Text(stringResource(R.string.km_label)) },
                    singleLine = true,
                    enabled = !isDone,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_km_input_$setNumber"),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = loadText,
                        onValueChange = { raw ->
                            userEditedLoad = true
                            loadText = filterSingleDecimal(raw, maxLen = 6)
                        },
                        label = { Text(stringResource(R.string.load_label)) },
                        singleLine = true,
                        enabled = !isDone,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_load_input_$setNumber"),
                    )

                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { raw ->
                            userEditedReps = true
                            repsText = raw.take(12)
                        },
                        label = { Text(stringResource(R.string.reps_label)) },
                        singleLine = true,
                        enabled = !isDone,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_reps_input_$setNumber"),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (!isDone) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    variant = if (isNextSet) GlassVariant.PRIMARY_CTA else GlassVariant.ACTIVE,
                    cornerRadiusForSpec = 18.dp,
                    realBlur = isNextSet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag(if (isLightSet) "complete_light_set_$setNumber" else "complete_set_button_$setNumber"),
                    onClick = { onComplete(loadText, repsText, kmText) },
                ) {
                    val contentColor = if (isNextSet) TextWhite else TextWhiteSecondary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isCardio) {
                                stringResource(R.string.btn_complete_cardio)
                            } else {
                                stringResource(R.string.btn_complete_set)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                            ),
                            color = contentColor,
                        )
                    }
                }
            } else {
                TextButton(
                    onClick = onUndo,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(if (isLightSet) "undo_light_set_$setNumber" else "undo_set_button_$setNumber"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = null,
                        tint = TextWhiteMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Desfazer",
                        color = TextWhiteMuted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

private fun filterSingleDecimal(raw: String, maxLen: Int): String {
    val sb = StringBuilder()
    var hasSeparator = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if ((ch == ',' || ch == '.') && !hasSeparator) {
            hasSeparator = true
            sb.append(ch)
        }
        if (sb.length >= maxLen) break
    }
    return sb.toString()
}
