package com.lira.tracker.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.tracker.data.model.ListenerRecord
import com.lira.tracker.ui.theme.DeltaNegative
import com.lira.tracker.ui.theme.DeltaPositive
import com.lira.tracker.ui.theme.DeltaZero
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ListenersChart(
    records: List<ListenerRecord>,
    modifier: Modifier = Modifier
) {
    val periodOptions = listOf(90, 30, 7)
    var selectedDays by remember { mutableIntStateOf(30) }

    val filteredRecords = remember(records, selectedDays) {
        val cutoff = System.currentTimeMillis() - selectedDays * 24L * 60L * 60L * 1000L
        records.filter { it.timestamp >= cutoff }
    }

    var selectedRecord by remember(filteredRecords) {
        mutableStateOf<ListenerRecord?>(filteredRecords.lastOrNull())
    }

    val themePrimary = MaterialTheme.colorScheme.primary
    val themeSurface = MaterialTheme.colorScheme.surface
    val themeSurfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val themeOnSurface = MaterialTheme.colorScheme.onSurface
    val themeOnSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val themeOutline = MaterialTheme.colorScheme.outline

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = themeSurface),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.horizontalGradient(listOf(themeOutline.copy(alpha = 0.6f), themeOutline.copy(alpha = 0.6f)))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Динамика",
                        style = MaterialTheme.typography.titleMedium,
                        color = themeOnSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (selectedRecord != null) {
                            "Выбрано: ${selectedRecord?.dateString}"
                        } else {
                            "За $selectedDays дн."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = themeOnSurfaceVariant
                    )
                }

                if (selectedRecord != null) {
                    val record = selectedRecord!!
                    val numberFormatted = NumberFormat.getNumberInstance(Locale.FRANCE).format(record.listeners)
                    val deltaFormatted = formatDeltaValue(record.delta)
                    val deltaColor = when {
                        record.delta > 0 -> DeltaPositive
                        record.delta < 0 -> DeltaNegative
                        else -> DeltaZero
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = numberFormatted,
                            style = MaterialTheme.typography.titleMedium,
                            color = themePrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = deltaFormatted,
                            style = MaterialTheme.typography.labelSmall,
                            color = deltaColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Переключатель периода: 90 / 30 / 7 дней
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(themeSurfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                periodOptions.forEach { days ->
                    val isSelected = selectedDays == days
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) themePrimary else Color.Transparent)
                            .clickable { selectedDays = days }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$days дн.",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) Color.White else themeOnSurfaceVariant,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Сводка за выбранный период
            if (filteredRecords.size > 1) {
                val firstVal = filteredRecords.first().listeners
                val lastVal = filteredRecords.last().listeners
                val periodDelta = lastVal - firstVal
                val periodPct = if (firstVal > 0) (periodDelta.toDouble() / firstVal.toDouble()) * 100.0 else 0.0
                val pctStr = String.format(Locale.US, "%.1f", periodPct)
                val periodMin = filteredRecords.minOf { it.listeners }
                val periodMax = filteredRecords.maxOf { it.listeners }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(themeSurfaceVariant.copy(alpha = 0.6f))
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Прирост", style = MaterialTheme.typography.labelSmall, color = themeOnSurfaceVariant)
                        val sign = if (periodDelta >= 0) "+" else ""
                        Text(
                            text = "${formatDeltaValue(periodDelta)} ($sign$pctStr%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (periodDelta >= 0) DeltaPositive else DeltaNegative,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Мин", style = MaterialTheme.typography.labelSmall, color = themeOnSurfaceVariant)
                        Text(
                            text = formatCompactNumber(periodMin),
                            style = MaterialTheme.typography.labelSmall,
                            color = themeOnSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Пик", style = MaterialTheme.typography.labelSmall, color = themeOnSurfaceVariant)
                        Text(
                            text = formatCompactNumber(periodMax),
                            style = MaterialTheme.typography.labelSmall,
                            color = themeOnSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (filteredRecords.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (records.isEmpty()) {
                            "Данных пока нет.\nНажмите «Получить данные сейчас», чтобы зафиксировать первую точку."
                        } else {
                            "Нет измерений за последние $selectedDays дн."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = themeOnSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else if (filteredRecords.size == 1) {
                val record = filteredRecords.first()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Зафиксирована первая точка (${record.dateString})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = themeOnSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${NumberFormat.getNumberInstance(Locale.FRANCE).format(record.listeners)} слушателей",
                            style = MaterialTheme.typography.headlineSmall,
                            color = themePrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Линия динамики появится после следующих измерений",
                            style = MaterialTheme.typography.labelSmall,
                            color = themeOnSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            } else {
                val minVal = filteredRecords.minOf { it.listeners }
                val maxVal = filteredRecords.maxOf { it.listeners }
                val range = if (maxVal == minVal) 10L else (maxVal - minVal)
                val padding = (range * 0.15f).toLong().coerceAtLeast(1L)
                val chartMin = (minVal - padding).coerceAtLeast(0L)
                val chartMax = maxVal + padding
                val totalSpan = (chartMax - chartMin).toFloat().coerceAtLeast(1f)

                val labelColorArgb = themeOnSurfaceVariant.toArgb()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(filteredRecords) {
                                val leftPadPx = 42.dp.toPx()
                                val rightPadPx = 6.dp.toPx()
                                val plotW = (size.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
                                val count = filteredRecords.size
                                val stepX = plotW / (count - 1)

                                fun selectByX(xPos: Float) {
                                    val idx = ((xPos - leftPadPx) / stepX)
                                        .roundToInt()
                                        .coerceIn(0, count - 1)
                                    selectedRecord = filteredRecords[idx]
                                }

                                detectTapGestures { offset -> selectByX(offset.x) }
                            }
                            .pointerInput(filteredRecords) {
                                val leftPadPx = 42.dp.toPx()
                                val rightPadPx = 6.dp.toPx()
                                val plotW = (size.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
                                val count = filteredRecords.size
                                val stepX = plotW / (count - 1)

                                fun selectByX(xPos: Float) {
                                    val idx = ((xPos - leftPadPx) / stepX)
                                        .roundToInt()
                                        .coerceIn(0, count - 1)
                                    selectedRecord = filteredRecords[idx]
                                }

                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    selectByX(change.position.x)
                                }
                            }
                    ) {
                        val leftPad = 42.dp.toPx()
                        val rightPad = 6.dp.toPx()
                        val topPad = 8.dp.toPx()
                        val bottomMargin = 28.dp.toPx()
                        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val plotH = (size.height - topPad - bottomMargin).coerceAtLeast(1f)
                        val count = filteredRecords.size
                        val stepX = plotW / (count - 1)

                        val textPaint = Paint().apply {
                            isAntiAlias = true
                            color = labelColorArgb
                            textSize = 11.sp.toPx()
                            textAlign = Paint.Align.RIGHT
                        }

                        // Пунктирная сетка и подписи оси Y
                        val gridLines = 3
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        for (i in 0..gridLines) {
                            val ratio = i.toFloat() / gridLines
                            val y = topPad + plotH * ratio
                            drawLine(
                                color = themeOnSurface.copy(alpha = 0.08f),
                                start = Offset(leftPad, y),
                                end = Offset(leftPad + plotW, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dashEffect
                            )

                            val yValue = (chartMax - totalSpan * ratio).roundToInt().toLong()
                            drawContext.canvas.nativeCanvas.drawText(
                                formatCompactNumber(yValue),
                                leftPad - 6.dp.toPx(),
                                y + 4.dp.toPx(),
                                textPaint
                            )
                        }

                        // Координаты точек
                        val points = filteredRecords.mapIndexed { index, rec ->
                            val x = leftPad + index * stepX
                            val normalizedY = (rec.listeners - chartMin) / totalSpan
                            val y = topPad + plotH - (normalizedY * plotH)
                            Offset(x, y)
                        }

                        // Кривая Безье
                        val strokePath = Path().apply {
                            if (points.isNotEmpty()) {
                                moveTo(points[0].x, points[0].y)
                                for (i in 1 until points.size) {
                                    val prev = points[i - 1]
                                    val curr = points[i]
                                    val cx = (prev.x + curr.x) / 2f
                                    cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                                }
                            }
                        }

                        // Градиентная заливка
                        val fillPath = Path().apply {
                            addPath(strokePath)
                            lineTo(points.last().x, topPad + plotH)
                            lineTo(points.first().x, topPad + plotH)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    themePrimary.copy(alpha = 0.35f),
                                    themePrimary.copy(alpha = 0.04f),
                                    Color.Transparent
                                ),
                                startY = topPad,
                                endY = topPad + plotH
                            )
                        )

                        // Линия графика
                        drawPath(
                            path = strokePath,
                            color = themePrimary,
                            style = Stroke(
                                width = 3.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        )

                        // Выбранная точка и направляющая
                        val selIndex = filteredRecords.indexOf(selectedRecord)
                        if (selIndex in points.indices) {
                            val pt = points[selIndex]
                            drawLine(
                                color = themeOnSurface.copy(alpha = 0.35f),
                                start = Offset(pt.x, topPad),
                                end = Offset(pt.x, topPad + plotH),
                                strokeWidth = 1.5.dp.toPx()
                            )
                            drawCircle(
                                color = themePrimary.copy(alpha = 0.3f),
                                radius = 10.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = themePrimary,
                                radius = 5.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = themeSurface,
                                radius = 2.5.dp.toPx(),
                                center = pt
                            )
                        }
                    }

                    // Подписи крайних дат снизу (с отступом слева под ось Y)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(start = 42.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = filteredRecords.first().dateString,
                            style = MaterialTheme.typography.labelSmall,
                            color = themeOnSurfaceVariant,
                            fontSize = 11.sp
                        )
                        if (filteredRecords.size > 2) {
                            Text(
                                text = filteredRecords[filteredRecords.size / 2].dateString,
                                style = MaterialTheme.typography.labelSmall,
                                color = themeOnSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = filteredRecords.last().dateString,
                            style = MaterialTheme.typography.labelSmall,
                            color = themeOnSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

private fun formatDeltaValue(delta: Long): String {
    return when {
        delta > 0 -> "+${NumberFormat.getNumberInstance(Locale.FRANCE).format(delta)}"
        delta < 0 -> "-${NumberFormat.getNumberInstance(Locale.FRANCE).format(kotlin.math.abs(delta))}"
        else -> "0"
    }
}

private fun formatCompactNumber(value: Long): String {
    return when {
        value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0).replace(".0M", "M")
        value >= 10_000 -> String.format(Locale.US, "%.1fk", value / 1_000.0).replace(".0k", "k")
        else -> NumberFormat.getNumberInstance(Locale.FRANCE).format(value)
    }
}
