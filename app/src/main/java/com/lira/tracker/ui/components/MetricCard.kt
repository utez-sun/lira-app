package com.lira.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
    lastReleaseCoverUrl: String,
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
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            if (lastReleaseCoverUrl.isNotBlank()) {
                Box(modifier = Modifier.matchParentSize()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    ) {
                        RemoteCoverImage(
                            url = lastReleaseCoverUrl,
                            fallbackText = "",
                            modifier = Modifier.fillMaxSize(),
                            fallbackBg = themeSurface
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to themeSurface,
                                        0.24f to themeSurface.copy(alpha = 0.80f),
                                        0.62f to themeSurface.copy(alpha = 0.20f),
                                        1.0f to themeSurface.copy(alpha = 0.10f)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.35f to Color.Transparent,
                                        1.0f to themeSurface.copy(alpha = 0.80f)
                                    )
                                )
                        )
                    }
                }
            }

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

            // Название последнего трека без бокса, обычным шрифтом, выровнено влево
            if (lastReleaseTitle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clickable { onReleaseClick() }
                        .padding(end = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = lastReleaseTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.25.sp
                        ),
                        color = themeOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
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
