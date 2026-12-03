package io.github.wouter075.zwerk.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import androidx.core.graphics.createBitmap
import io.github.wouter075.zwerk.domain.RainPoint
import io.github.wouter075.zwerk.ui.common.formatClock
import io.github.wouter075.zwerk.ui.radar.RAIN_GUIDES
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tekent dezelfde neerslaggrafiek als [io.github.wouter075.zwerk.ui.radar.RainChart] op een Bitmap,
 * omdat een widget geen Compose Canvas kan tonen.
 */
internal object RainChartBitmap {
    private const val MAX_WIDTH_PX = 1400f
    private const val MAX_HEIGHT_PX = 700f
    private const val RAIN_BLUE = 0xFF2E86E0.toInt()

    /** @param highContrast sterkere lijnen en labels, voor als de achtergrondfoto erdoorheen schijnt. */
    fun draw(
        context: Context,
        points: List<RainPoint>,
        widthDp: Float,
        heightDp: Float,
        lightText: Boolean,
        highContrast: Boolean,
    ): Bitmap {
        val metrics = context.resources.displayMetrics
        // Pixels per dp, begrensd zodat de bitmap klein blijft (widgets hebben een geheugenlimiet).
        val scale = min(metrics.density, min(MAX_WIDTH_PX / widthDp, MAX_HEIGHT_PX / heightDp))
        val fontScale = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f, metrics) / metrics.density
        fun dp(v: Float) = v * scale

        val bitmap = createBitmap(max(1, (widthDp * scale).roundToInt()), max(1, (heightDp * scale).roundToInt()))
        if (points.isEmpty()) return bitmap
        val canvas = Canvas(bitmap)

        val labelColor = when {
            highContrast -> if (lightText) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
            lightText -> 0xFFC4C7C5.toInt()
            else -> 0xFF5F6368.toInt()
        }
        val gridColor = when {
            highContrast -> if (lightText) 0xB3FFFFFF.toInt() else 0xB3000000.toInt()
            lightText -> 0x40FFFFFF
            else -> 0x33000000
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = labelColor; textSize = dp(10f) * fontScale }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gridColor; strokeWidth = dp(1f) }
        val dashed = Paint(line).apply { pathEffect = DashPathEffect(floatArrayOf(dp(3f), dp(3f)), 0f) }
        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RAIN_BLUE }

        val axisLabelHeight = text.textSize + dp(4f)
        val rightPad = RAIN_GUIDES.maxOf { text.measureText(it.second) } + dp(6f)
        val chartW = bitmap.width - rightPad
        val chartH = bitmap.height - axisLabelHeight
        val maxValue = max(6f, points.maxOf { it.mmPerHour } * 1.1f)
        fun yFor(v: Float) = chartH - (v.coerceAtMost(maxValue) / maxValue) * chartH

        RAIN_GUIDES.forEach { (value, label) ->
            val y = yFor(value)
            canvas.drawLine(0f, y, chartW, y, dashed)
            canvas.drawText(label, chartW + dp(4f), y + text.textSize / 3, text)
        }
        canvas.drawLine(0f, chartH, chartW, chartH, line)

        val slot = chartW / points.size
        val barW = slot * 0.7f
        val radius = dp(1.5f)
        points.forEachIndexed { i, p ->
            if (p.mmPerHour < 0.05f) return@forEachIndexed
            val x = i * slot + (slot - barW) / 2
            canvas.drawRoundRect(RectF(x, yFor(p.mmPerHour), x + barW, chartH), radius, radius, bar)
        }

        // Tijdlabels: elk half uur
        points.forEachIndexed { i, p ->
            if (i % 6 != 0) return@forEachIndexed
            val label = if (i == 0) "nu" else formatClock(p.time)
            val w = text.measureText(label)
            val x = (i * slot + slot / 2 - w / 2).coerceIn(0f, bitmap.width - w)
            canvas.drawText(label, x, bitmap.height.toFloat() - dp(1f), text)
        }
        return bitmap
    }
}
