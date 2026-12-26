package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CalendarDayCell
import com.example.data.CalendarDayStatus
import com.example.ui.theme.GlassRimBottom
import com.example.ui.theme.GlassRimSide
import com.example.ui.theme.GlassTintActive
import com.example.ui.theme.GlassTintDefault
import com.example.ui.theme.TextWhite
import com.example.ui.theme.TextWhiteMuted
import com.example.ui.theme.TextWhiteSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarTabContent(
    state: CalendarUiState,
    bottomContentPadding: Dp = 110.dp,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectCell: (CalendarDayCell) -> Unit,
) {
    // Semana de domingo a sábado: D S T Q Q S S
    val weekHeaders = listOf("D", "S", "T", "Q", "Q", "S", "S")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("calendar_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Cabeçalho de mês em vidro transparente com blur real
        item(key = "calendar_header") {
            LiquidGlassSurface(
                variant = GlassVariant.DEFAULT,
                shape = RoundedCornerShape(24.dp),
                cornerRadiusForSpec = 24.dp,
                realBlur = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassSurface(
                        shape = CircleShape,
                        variant = GlassVariant.SUBTLE,
                        cornerRadiusForSpec = 24.dp,
                        onClick = onPreviousMonth,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("calendar_prev_month"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.calendar_prev_month),
                                tint = TextWhite,
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = state.monthTitle,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInHorizontally { it / 5 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally { -it / 5 })
                        },
                        modifier = Modifier.weight(1f),
                        label = "monthTitle",
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp),
                            color = TextWhite,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .testTag("calendar_month_title"),
                        )
                    }

                    LiquidGlassSurface(
                        shape = CircleShape,
                        variant = GlassVariant.SUBTLE,
                        cornerRadiusForSpec = 24.dp,
                        onClick = onNextMonth,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("calendar_next_month"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.calendar_next_month),
                                tint = TextWhite,
                            )
                        }
                    }
                }
            }
        }

        // Cartão inteiro do calendário: UM único blur real (NUNCA blur separado por dia!)
        item(key = "calendar_grid") {
            LiquidGlassSurface(
                variant = GlassVariant.DEFAULT,
                shape = RoundedCornerShape(28.dp),
                cornerRadiusForSpec = 28.dp,
                realBlur = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        weekHeaders.forEachIndexed { idx, label ->
                            val isWeekendHeader = idx == 0 || idx == 6
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = if (isWeekendHeader) {
                                    TextWhiteMuted.copy(alpha = 0.34f)
                                } else {
                                    TextWhiteSecondary
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calendar_header_col_$idx"),
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    val rows = state.cells.chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEachIndexed { rowIdx, week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                week.forEach { cell ->
                                    CalendarDayCellItem(
                                        cell = cell,
                                        isSelected = cell.isCurrentMonth && cell.dateIso == state.selectedDateIso,
                                        onClick = { onSelectCell(cell) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(7 - week.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Legenda com FlowRow para não cortar nem estourar em telas de 360 dp
        item(key = "calendar_legend") {
            LiquidGlassSurface(
                variant = GlassVariant.SUBTLE,
                shape = RoundedCornerShape(22.dp),
                cornerRadiusForSpec = 22.dp,
                realBlur = false,
                modifier = Modifier.fillMaxWidth(),
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LegendChip(CalendarDayStatus.COMPLETE, stringResource(R.string.calendar_legend_complete))
                    LegendChip(CalendarDayStatus.PARTIAL, stringResource(R.string.calendar_legend_partial))
                    LegendChip(CalendarDayStatus.MISSED, stringResource(R.string.calendar_legend_missed))
                    LegendChip(CalendarDayStatus.FUTURE, stringResource(R.string.calendar_legend_future))
                    LegendChip(CalendarDayStatus.TODAY_PENDING, stringResource(R.string.calendar_legend_today))
                }
            }
        }

        // Cartão expansível com o que foi feito ou previsto no dia selecionado do mês exibido
        item(key = "calendar_detail") {
            val detail = state.selectedDetail
            LiquidGlassSurface(
                variant = GlassVariant.ACTIVE,
                shape = RoundedCornerShape(26.dp),
                cornerRadiusForSpec = 26.dp,
                realBlur = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                    )
                    .testTag("calendar_day_detail_card"),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    if (detail == null) {
                        val fallbackDateParts = state.selectedDateIso.split("-")
                        val fallbackDateBr = if (fallbackDateParts.size == 3) {
                            "${fallbackDateParts[2]}/${fallbackDateParts[1]}/${fallbackDateParts[0]}"
                        } else {
                            state.selectedDateIso
                        }
                        Text(
                            text = fallbackDateBr,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Carregando dia selecionado…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextWhiteSecondary,
                        )
                    } else {
                        val dateParts = detail.dateIso.split("-")
                        val dateBr = if (dateParts.size == 3) {
                            "${dateParts[2]}/${dateParts[1]}/${dateParts[0]}"
                        } else {
                            detail.dateIso
                        }
                        val title = when {
                            detail.isWeekend -> "$dateBr • ${stringResource(R.string.calendar_rest_day)}"
                            detail.scheduledDay != null -> "$dateBr • ${detail.scheduledDay.fullName}"
                            else -> dateBr
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextWhite,
                        )
                        if (!detail.isWeekend && detail.scheduledDay != null) {
                            Text(
                                text = detail.scheduledDay.focusTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextWhiteSecondary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))

                        when {
                            detail.isWeekend -> {
                                Text(
                                    text = stringResource(R.string.calendar_rest_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextWhiteSecondary,
                                )
                            }
                            detail.loggedLines.isNotEmpty() -> {
                                Text(
                                    text = "Feito:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextWhite,
                                )
                                Spacer(Modifier.height(4.dp))
                                detail.loggedLines.forEach { line ->
                                    Text(
                                        text = "• $line",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextWhiteSecondary,
                                        modifier = Modifier.padding(vertical = 2.dp),
                                    )
                                }
                            }
                            else -> {
                                val header = when (detail.status) {
                                    CalendarDayStatus.MISSED -> "Falta • Previsto para este dia:"
                                    CalendarDayStatus.FUTURE -> "Treino previsto:"
                                    CalendarDayStatus.TODAY_PENDING -> "Previsto para hoje:"
                                    else -> "Sem registro (previsto):"
                                }
                                Text(
                                    text = header,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextWhite,
                                )
                                Spacer(Modifier.height(4.dp))
                                detail.plannedLines.forEach { line ->
                                    Text(
                                        text = "• $line",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextWhiteSecondary,
                                        modifier = Modifier.padding(vertical = 2.dp),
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

@Composable
private fun CalendarDayCellItem(
    cell: CalendarDayCell,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!cell.isCurrentMonth) {
        Box(
            modifier = modifier
                .heightIn(min = 50.dp)
                .aspectRatio(0.84f),
        )
        return
    }

    val hairlineDp = with(LocalDensity.current) { 1.toDp() }
    val shape = RoundedCornerShape(15.dp)

    // Tinta neutra ultra-transparente (<=5% branco), SEM blur por dia
    val bgColor = when {
        isSelected -> GlassTintActive
        cell.isToday -> GlassTintDefault
        else -> Color.Transparent
    }
    val borderBrush = when {
        isSelected -> Brush.verticalGradient(
            colors = listOf(Color(0xE6FFFFFF), Color(0x52FFFFFF), Color(0x88FFFFFF)),
        )
        cell.isToday -> Brush.verticalGradient(
            colors = listOf(Color(0x88FFFFFF), GlassRimSide, GlassRimBottom),
        )
        else -> null
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 50.dp)
            .aspectRatio(0.84f)
            .clip(shape)
            .background(bgColor)
            .let { m ->
                if (borderBrush != null) m.border(width = hairlineDp, brush = borderBrush, shape = shape)
                else m
            }
            .clickable(onClick = onClick)
            .testTag("calendar_day_${cell.dateIso}"),
    ) {
        Text(
            text = "${cell.dayOfMonth}",
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (cell.isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp,
            ),
            color = when {
                cell.isWeekend && !isSelected -> TextWhiteMuted.copy(alpha = 0.34f)
                cell.isWeekend && isSelected -> TextWhiteMuted.copy(alpha = 0.72f)
                cell.isToday || isSelected -> TextWhite
                else -> TextWhiteSecondary
            },
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        CalendarStatusGlyph(status = cell.status, sizeDp = 11)
    }
}

@Composable
private fun LegendChip(status: CalendarDayStatus, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CalendarStatusGlyph(status = status, sizeDp = 10)
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = TextWhiteSecondary,
            maxLines = 1,
        )
    }
}

@Composable
fun CalendarStatusGlyph(
    status: CalendarDayStatus,
    sizeDp: Int = 12,
) {
    val drawSize = sizeDp.dp
    Canvas(modifier = Modifier.size(drawSize)) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        when (status) {
            CalendarDayStatus.COMPLETE -> {
                drawCircle(color = Color.White, radius = r, center = center)
            }
            CalendarDayStatus.PARTIAL -> {
                drawCircle(
                    color = Color.White,
                    radius = r - 1f,
                    center = center,
                    style = Stroke(width = 2.0f),
                )
                drawCircle(color = Color.White, radius = r * 0.42f, center = center)
            }
            CalendarDayStatus.MISSED -> {
                val pad = size.minDimension * 0.16f
                drawLine(
                    color = Color(0xCCFFFFFF),
                    start = Offset(pad, pad),
                    end = Offset(size.width - pad, size.height - pad),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color(0xCCFFFFFF),
                    start = Offset(size.width - pad, pad),
                    end = Offset(pad, size.height - pad),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
            }
            CalendarDayStatus.FUTURE -> {
                drawCircle(color = Color(0x52FFFFFF), radius = r * 0.42f, center = center)
            }
            CalendarDayStatus.TODAY_PENDING -> {
                drawCircle(
                    color = Color.White,
                    radius = r - 1f,
                    center = center,
                    style = Stroke(width = 1.8f),
                )
            }
            CalendarDayStatus.REST_WEEKEND,
            CalendarDayStatus.BEFORE_FIRST_USE -> {
                // Domingo/sábado e dias antes do primeiro uso ficam sem símbolo
            }
        }
    }
}
