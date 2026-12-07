package com.lira.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.tracker.data.model.ListenerRecord
import com.lira.tracker.ui.theme.DeltaNegative
import com.lira.tracker.ui.theme.DeltaPositive
import com.lira.tracker.ui.theme.DeltaZero
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetricCard(
    record: ListenerRecord?,
    likes: Long,
    alsoAlbumsCount: Int,
    chartPosition: Int,
    lastReleaseTitle: String,
    lastSyncTimestamp: Long,
    onReleaseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                Text(
                    text = "СЛУШАТЕЛИ ЗА МЕСЯЦ",
                    style = MaterialTheme.typography.labelSmall,
                    color = themeOnSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )

                if (record != null) {
                    DeltaBadge(delta = record.delta)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val listenerFormatted = if (record != null) {
                NumberFormat.getNumberInstance(Locale.FRANCE).format(record.listeners)
            } else {
                "—"
            }

            Text(
                text = listenerFormatted,
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp),
                color = themeOnSurface,
                fontWeight = FontWeight.ExtraBold
            )

            // Единая чистая строка счётчиков (лайки, фиты, позиция в чарте)
            if (record != null || alsoAlbumsCount > 0 || chartPosition > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (record != null) {
                        val likesFormatted = NumberFormat.getNumberInstance(Locale.FRANCE).format(likes)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = themePrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$likesFormatted лайков",
                                style = MaterialTheme.typography.labelSmall,
                                color = themeOnSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (alsoAlbumsCount > 0) {
                        Text(
                            text = "• 🤝 $alsoAlbumsCount фитов",
                            style = MaterialTheme.typography.labelSmall,
                            color = themeOnSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (chartPosition > 0) {
                        Text(
                            text = "• 🏆 Чарт #$chartPosition",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeltaPositive,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Отдельная кликабельная плашка последнего релиза
            if (lastReleaseTitle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(themeSurfaceVariant)
                        .border(1.dp, themeOutline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .clickable { onReleaseClick() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(themePrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Album,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Последний релиз",
                                style = MaterialTheme.typography.labelSmall,
                                color = themeOnSurfaceVariant
                            )
                            Text(
                                text = lastReleaseTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = themeOnSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "↗",
                        style = MaterialTheme.typography.bodyMedium,
                        color = themePrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalDivider(
                color = themeOutline.copy(alpha = 0.4f),
                thickness = 1.dp
            )

            Spacer(modifier = Modifier.height(12.dp))

            val lastUpdateStr = if (lastSyncTimestamp > 0) {
                val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                "Обновлено: ${dateFormat.format(Date(lastSyncTimestamp))} в ${timeFormat.format(Date(lastSyncTimestamp))}"
            } else if (record != null) {
                "Дата фиксации: ${record.dateString}"
            } else {
                "Данные ещё не запрашивались"
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (record != null) DeltaPositive else themeOnSurfaceVariant)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = lastUpdateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = themeOnSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DeltaBadge(delta: Long) {
    val (bg, fg, icon, text) = when {
        delta > 0 -> {
            val formatted = "+${NumberFormat.getNumberInstance(Locale.FRANCE).format(delta)} за сутки"
            Quad(DeltaPositive.copy(alpha = 0.15f), DeltaPositive, Icons.Default.ArrowUpward, formatted)
        }
        delta < 0 -> {
            val formatted = "-${NumberFormat.getNumberInstance(Locale.FRANCE).format(kotlin.math.abs(delta))} за сутки"
            Quad(DeltaNegative.copy(alpha = 0.15f), DeltaNegative, Icons.Default.ArrowDownward, formatted)
        }
        else -> {
            Quad(MaterialTheme.colorScheme.surfaceVariant, DeltaZero, Icons.Default.Equalizer, "0 за сутки")
        }
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold
        )
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
