package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ExerciseEntity
import com.example.data.StepCategory
import com.example.data.WednesdayCardioPlan
import com.example.data.WorkoutDay
import com.example.timer.RestTimerState
import com.example.ui.theme.GlassRimBottom
import com.example.ui.theme.GlassRimSide
import com.example.ui.theme.GlassRimSoft
import com.example.ui.theme.GlassRimTopBright
import com.example.ui.theme.GlassTintActive
import com.example.ui.theme.GlassTintDefault
import com.example.ui.theme.GlassTintSubtle
import com.example.ui.theme.TextWhite
import com.example.ui.theme.TextWhiteMuted
import com.example.ui.theme.TextWhiteSecondary

/**
 * Abas por dia com indicador deslizante estilo One UI (vidro transparente <=5% branco + reflexo de 1 px)
 * e blur real APENAS na barra de abas (`realBlur = true`).
 */
@Composable
fun DaySelectorStrip(
    selectedDay: WorkoutDay,
    onSelectDay: (WorkoutDay) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = WorkoutDay.entries.indexOf(selectedDay).coerceAtLeast(0)
    val hairlineDp = with(LocalDensity.current) { 1.toDp() }

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        variant = GlassVariant.DEFAULT,
        cornerRadiusForSpec = 22.dp,
        realBlur = true,
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(4.dp),
        ) {
            val tabWidth = maxWidth / WorkoutDay.entries.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 480f,
                ),
                label = "dayTabSlide",
            )

            // Pílula de vidro transparente (<=5% branco) com reflexo fino de 1 px no topo
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(GlassTintActive)
                    .border(
                        width = hairlineDp,
                        brush = Brush.verticalGradient(
                            colors = listOf(GlassRimTopBright, GlassRimSide, GlassRimBottom),
                        ),
                        shape = RoundedCornerShape(18.dp),
                    ),
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                WorkoutDay.entries.forEach { day ->
                    val selected = day == selectedDay
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectDay(day) },
                            )
                            .testTag("day_tab_${day.shortLabel.lowercase()}"),
                    ) {
                        Text(
                            text = day.shortLabel,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) TextWhite else TextWhiteMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Barra principal flutuante (Treino / Calendário) com indicador deslizante e blur real
 * ao vivo do conteúdo rolável que passa por trás dela.
 */
@Composable
fun MainTabGlassBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = if (activeTab == AppTab.WORKOUT) 0 else 1
    val hairlineDp = with(LocalDensity.current) { 1.toDp() }

    LiquidGlassSurface(
        shape = RoundedCornerShape(30.dp),
        variant = GlassVariant.DEFAULT,
        cornerRadiusForSpec = 30.dp,
        realBlur = true,
        useDynamicContentBlur = true,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(5.dp),
        ) {
            val tabWidth = maxWidth / 2f
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = 460f,
                ),
                label = "mainTabSlide",
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(25.dp))
                    .background(GlassTintActive)
                    .border(
                        width = hairlineDp,
                        brush = Brush.verticalGradient(
                            colors = listOf(GlassRimTopBright, GlassRimSide, GlassRimBottom),
                        ),
                        shape = RoundedCornerShape(25.dp),
                    ),
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                MainTabItem(
                    label = stringResource(R.string.tab_workout),
                    icon = Icons.Rounded.FitnessCenter,
                    selected = activeTab == AppTab.WORKOUT,
                    tag = "main_tab_workout",
                    onClick = { onSelectTab(AppTab.WORKOUT) },
                    modifier = Modifier.weight(1f),
                )
                MainTabItem(
                    label = stringResource(R.string.tab_calendar),
                    icon = Icons.Rounded.CalendarMonth,
                    selected = activeTab == AppTab.CALENDAR,
                    tag = "main_tab_calendar",
                    onClick = { onSelectTab(AppTab.CALENDAR) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MainTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(25.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp)
            .testTag(tag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) TextWhite else TextWhiteMuted,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) TextWhite else TextWhiteMuted,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    icon: ImageVector,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextWhiteSecondary,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 20.sp,
                letterSpacing = 1.2.sp,
            ),
            color = TextWhiteSecondary,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelLarge,
                color = TextWhiteMuted,
            )
        }
    }
}

@Composable
fun PermissionBatteryBanner(
    needsNotification: Boolean,
    needsExactAlarm: Boolean,
    needsBatteryUnrestricted: Boolean,
    onRequestNotification: () -> Unit,
    onOpenExactAlarm: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    LiquidGlassSurface(
        variant = GlassVariant.DEFAULT,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("battery_permission_banner"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.BatteryAlert,
                    contentDescription = null,
                    tint = TextWhite,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.battery_tip_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextWhite,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_battery_banner"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.dismiss_content_desc),
                        tint = TextWhiteSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.battery_tip_body),
                style = MaterialTheme.typography.bodyMedium,
                color = TextWhiteSecondary,
            )
            Spacer(Modifier.height(12.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (needsNotification) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        variant = GlassVariant.ACTIVE,
                        cornerRadiusForSpec = 16.dp,
                        onClick = onRequestNotification,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_allow_notifications"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.notification_open_settings),
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (needsExactAlarm) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        variant = GlassVariant.ACTIVE,
                        cornerRadiusForSpec = 16.dp,
                        onClick = onOpenExactAlarm,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_allow_exact_alarm"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.exact_alarm_open_settings),
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (needsBatteryUnrestricted) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        variant = GlassVariant.PRIMARY_CTA,
                        cornerRadiusForSpec = 16.dp,
                        realBlur = true,
                        onClick = onOpenBatterySettings,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_battery_settings"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.battery_open_settings),
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cartão tocável de exercício na lista (vidro transparente simulado, SEM blur real, para 60 fps).
 */
@Composable
fun ExerciseSummaryGlassCard(
    item: ExerciseEntity,
    isCurrent: Boolean,
    hasLightSets: Boolean,
    wednesdayPlan: WednesdayCardioPlan,
    isWednesday: Boolean,
    onClick: () -> Unit,
    onRequestRemove: () -> Unit,
) {
    val category = StepCategory.fromDb(item.category)
    val isDone = item.completedSets >= item.sets
    val hairlineDp = with(LocalDensity.current) { 1.toDp() }

    val variant = when {
        isDone -> GlassVariant.SUBTLE
        isCurrent -> GlassVariant.ACTIVE
        else -> GlassVariant.DEFAULT
    }

    LiquidGlassSurface(
        variant = variant,
        realBlur = false, // Lista: sempre vidro transparente leve para 60 fps
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exercise_card_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (isCurrent || hasLightSets || item.biSetGroup != null || item.isDropSetLast || isDone) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(bottom = 6.dp),
                    ) {
                        if (isCurrent) {
                            GlassBadgePill(
                                text = stringResource(R.string.section_current_step),
                                emphasized = true,
                            )
                        }
                        if (hasLightSets && !isDone) {
                            GlassBadgePill(text = "2 LEVES", emphasized = false)
                        }
                        if (item.biSetGroup != null) {
                            GlassBadgePill(
                                text = stringResource(R.string.biset_badge) +
                                    if (item.biSetPosition == 0) " 1/2" else " 2/2",
                                emphasized = false,
                            )
                        }
                        if (item.isDropSetLast) {
                            GlassBadgePill(
                                text = stringResource(R.string.dropset_badge),
                                emphasized = false,
                            )
                        }
                        if (isDone) {
                            GlassBadgePill(text = "FEITO", emphasized = false)
                        }
                    }
                }

                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = if (isDone) TextWhiteMuted else TextWhite,
                )
                Spacer(Modifier.height(3.dp))
                val metaText = when {
                    category == StepCategory.CARDIO && isWednesday ->
                        "Semana ${wednesdayPlan.weekNumber} • Meta ${wednesdayPlan.targetKm} km"
                    item.sets == 1 -> item.reps
                    else -> "${item.sets}x ${item.reps}"
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (isDone) TextWhiteMuted else TextWhiteSecondary,
                )
            }

            Spacer(Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDone) GlassTintSubtle else GlassTintDefault)
                        .border(
                            width = hairlineDp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    if (isDone) Color(0x2EFFFFFF) else Color(0x52FFFFFF),
                                    GlassRimSide,
                                ),
                            ),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    if (isDone) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Concluído",
                                tint = TextWhite,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${item.completedSets}/${item.sets}",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                                color = TextWhite,
                            )
                        }
                    } else {
                        Text(
                            text = "${item.completedSets}/${item.sets}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = TextWhite,
                        )
                    }
                }

                if (category == StepCategory.EXERCISE) {
                    IconButton(
                        onClick = onRequestRemove,
                        modifier = Modifier.testTag("remove_exercise_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.remove_content_desc),
                            tint = TextWhiteMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = TextWhiteMuted,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun GlassBadgePill(
    text: String,
    emphasized: Boolean,
) {
    val hairlineDp = with(LocalDensity.current) { 1.toDp() }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (emphasized) GlassTintActive else GlassTintSubtle)
            .border(
                width = hairlineDp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        if (emphasized) GlassRimTopBright else Color(0x40FFFFFF),
                        GlassRimSide,
                    ),
                ),
                shape = RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = if (emphasized) TextWhite else TextWhiteSecondary,
            maxLines = 1,
        )
    }
}

@Composable
fun InlineRestTimerGlassCard(
    timerState: RestTimerState,
    useDynamicContentBlur: Boolean = false,
    onSkip: () -> Unit,
    onRestart: () -> Unit,
    onStopAlarm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Animação de pulso SOMENTE quando o alarme está disparando (nunca em repouso)
    val pulseAlpha = if (timerState.isRinging) {
        val pulseTransition = rememberInfiniteTransition(label = "ringPulse")
        pulseTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 550),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ringAlpha",
        ).value
    } else {
        1f
    }

    LiquidGlassSurface(
        variant = GlassVariant.ACTIVE,
        shape = RoundedCornerShape(28.dp),
        cornerRadiusForSpec = 28.dp,
        realBlur = true,
        useDynamicContentBlur = useDynamicContentBlur,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = pulseAlpha }
            .testTag("inline_rest_timer_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (timerState.isRinging) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = TextWhite,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.timer_finished),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite,
                        )
                        Text(
                            text = stringResource(R.string.timer_ringing_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextWhiteSecondary,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                LiquidGlassSurface(
                    variant = GlassVariant.PRIMARY_CTA,
                    shape = RoundedCornerShape(20.dp),
                    cornerRadiusForSpec = 20.dp,
                    realBlur = true,
                    onClick = onStopAlarm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .testTag("timer_stop_alarm_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            tint = TextWhite,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.timer_stop),
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                            color = TextWhite,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = TextWhiteSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.rest_timer_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhiteSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = timerState.formattedTime(),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp),
                        color = TextWhite,
                        modifier = Modifier.testTag("timer_countdown_text"),
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { timerState.progressFraction },
                    color = TextWhite,
                    trackColor = GlassRimSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LiquidGlassSurface(
                        variant = GlassVariant.DEFAULT,
                        shape = RoundedCornerShape(18.dp),
                        cornerRadiusForSpec = 18.dp,
                        onClick = onRestart,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .testTag("timer_restart_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = null,
                                tint = TextWhiteSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.timer_restart),
                                color = TextWhiteSecondary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }

                    LiquidGlassSurface(
                        variant = GlassVariant.PRIMARY_CTA,
                        shape = RoundedCornerShape(18.dp),
                        cornerRadiusForSpec = 18.dp,
                        realBlur = true,
                        onClick = onSkip,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .testTag("timer_skip_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = null,
                                tint = TextWhite,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.timer_skip),
                                color = TextWhite,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }
}

fun categoryIcon(category: StepCategory): ImageVector = when (category) {
    StepCategory.CARDIO -> Icons.Rounded.DirectionsRun
    else -> Icons.Rounded.FitnessCenter
}
