package com.lira.tracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
                        text = "Динамика слушателей",
                        style = MaterialTheme.typography.titleMedium,
                        color = themeOnSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (selectedRecord != null) {
                            "Точка: ${selectedRecord?.dateString}"
                        } else {
                            "За последние $selectedDays дн."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = themeOnSurfaceVariant
                    )
                }

                if (selectedRecord != null) {
                    val record = selectedRecord!!
                    val numberFormatted = NumberFormat.getNumberInstance(Locale.FRANCE).format(record.listeners)
                    val deltaFormatted = when {
                        record.delta > 0 -> "+${NumberFormat.getNumberInstance(Locale.FRANCE).format(record.delta)}"
                        record.delta < 0 -> "-${NumberFormat.getNumberInstance(Locale.FRANCE).format(kotlin.math.abs(record.delta))}"
                        else -> "0"
                    }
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
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "($deltaFormatted)",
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
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$days дней",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) Color.White else themeOnSurfaceVariant,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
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
                            color = themeOnSurfaceVariant.copy(alpha = 0.7f)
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

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(filteredRecords) {
                                detectTapGestures { tapOffset ->
                                    val count = filteredRecords.size
                                    if (count > 1) {
                                        val stepX = size.width / (count - 1)
                                        val index = (tapOffset.x / stepX)
                                            .toInt()
                                            .coerceIn(0, count - 1)
                                        selectedRecord = filteredRecords[index]
                                    }
                                }
                            }
                    ) {
                        val width = size.width
                        val height = size.height - 30.dp.toPx()
                        val count = filteredRecords.size
                        val stepX = width / (count - 1)

                        val gridLines = 3
                        for (i in 0..gridLines) {
                            val y = height * (i.toFloat() / gridLines)
                            drawLine(
                                color = themeOnSurface.copy(alpha = 0.07f),
                                start = Offset(0f, y),
                                end = Offset(width, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val points = filteredRecords.mapIndexed { index, rec ->
                            val x = index * stepX
                            val normalizedY = (rec.listeners - chartMin) / totalSpan
                            val y = height - (normalizedY * height)
                            Offset(x, y)
                        }

                        val strokePath = Path().apply {
                            if (points.isNotEmpty()) {
                                moveTo(points[0].x, points[0].y)
                                for (i in 1 until points.size) {
                                    val prev = points[i - 1]
                                    val curr = points[i]
                                    val cx1 = prev.x + (curr.x - prev.x) / 2f
                                    val cy1 = prev.y
                                    val cx2 = prev.x + (curr.x - prev.x) / 2f
                                    val cy2 = curr.y
                                    cubicTo(cx1, cy1, cx2, cy2, curr.x, curr.y)
                                }
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(strokePath)
                            lineTo(points.last().x, height)
                            lineTo(points.first().x, height)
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
                                startY = 0f,
                                endY = height
                            )
                        )

                        drawPath(
                            path = strokePath,
                            color = themePrimary,
                            style = Stroke(
                                width = 3.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        )

                        points.forEachIndexed { idx, pt ->
                            val isSelected = filteredRecords[idx] == selectedRecord
                            if (isSelected) {
                                drawLine(
                                    color = themeOnSurface.copy(alpha = 0.35f),
                                    start = Offset(pt.x, 0f),
                                    end = Offset(pt.x, height),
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
                            } else {
                                drawCircle(
                                    color = themeSurface,
                                    radius = 4.5.dp.toPx(),
                                    center = pt
                                )
                                drawCircle(
                                    color = themePrimary,
                                    radius = 2.5.dp.toPx(),
                                    center = pt
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(top = 4.dp),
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
