package com.lira.tracker.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.lira.tracker.data.model.ListenerRecord
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareCardGenerator {

    fun shareArtistCard(
        context: Context,
        artistName: String,
        latestRecord: ListenerRecord?,
        recordsAsc: List<ListenerRecord>,
        bgColor: Int,
        surfaceColor: Int,
        primaryColor: Int,
        textColor: Int,
        textSecColor: Int
    ) {
        val size = 1080
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Градиентный фон
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                bgColor, surfaceColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // 2. Декоративное свечение
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            alpha = 36
        }
        canvas.drawCircle(size - 160f, 180f, 340f, glowPaint)

        // 3. Логотип LU
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(80f, 80f, 192f, 192f), 28f, 28f, badgePaint)

        val luTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E1E1E")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("LU", 136f, 152f, luTextPaint)

        // 4. Имя артиста и подзаголовок
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 56f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(artistName.take(24), 228f, 126f, namePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecColor
            textSize = 34f
        }
        canvas.drawText("Яндекс Музыка • Слушатели в месяц", 228f, 178f, subPaint)

        // 5. Главное число слушателей
        val listenersStr = if (latestRecord != null) {
            NumberFormat.getNumberInstance(Locale.FRANCE).format(latestRecord.listeners)
        } else {
            "—"
        }
        val mainNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 136f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(listenersStr, 80f, 390f, mainNumPaint)

        // 6. Дельта за сутки
        val delta = latestRecord?.delta ?: 0L
        val deltaStr = when {
            delta > 0 -> "+${NumberFormat.getNumberInstance(Locale.FRANCE).format(delta)} за сутки"
            delta < 0 -> "-${NumberFormat.getNumberInstance(Locale.FRANCE).format(kotlin.math.abs(delta))} за сутки"
            else -> "0 за сутки"
        }
        val deltaColor = when {
            delta > 0 -> Color.parseColor("#4EBA6F")
            delta < 0 -> Color.parseColor("#FF5252")
            else -> textSecColor
        }
        val deltaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deltaColor
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(deltaStr, 80f, 470f, deltaPaint)

        // 7. Мини-график за последние 30 точек
        val slice = recordsAsc.takeLast(30)
        if (slice.size > 1) {
            val minV = slice.minOf { it.listeners }
            val maxV = slice.maxOf { it.listeners }
            val span = (maxV - minV).coerceAtLeast(1L).toFloat()
            val gx = 80f
            val gy = 580f
            val gw = 920f
            val gh = 320f

            val linePath = Path()
            slice.forEachIndexed { idx, rec ->
                val px = gx + (idx.toFloat() / (slice.size - 1)) * gw
                val py = gy + gh - ((rec.listeners - minV) / span) * gh
                if (idx == 0) linePath.moveTo(px, py) else linePath.lineTo(px, py)
            }

            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryColor
                style = Paint.Style.STROKE
                strokeWidth = 12f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(linePath, linePaint)
        }

        // 8. Подпись снизу
        val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecColor
            textSize = 32f
        }
        canvas.drawText("LIRA • $dateStr", 80f, 995f, footerPaint)

        // Сохранение и отправка
        val cardsDir = File(context.cacheDir, "cards").apply { mkdirs() }
        val file = File(cardsDir, "lira_share_card.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Поделиться карточкой LIRA"))
    }
}
