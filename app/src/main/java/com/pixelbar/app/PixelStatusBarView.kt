package com.pixelbar.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * Barra de status estilo Pixel / Android 16 (QPR1) desenhada em Canvas.
 * Relógio e data à esquerda, câmera no centro, sinal + Wi-Fi + bateria à direita.
 */
class PixelStatusBarView(context: Context) : View(context) {

    var data: StatusData = StatusData()
        set(v) {
            field = v
            invalidate()
        }

    var dark = true
    var showDate = true
    var showPercent = false
    var format24 = false
    var drawCamera = true
    var roundedTop = true
    var textDp = 13f
    var baseTypeface: Typeface = Typeface.DEFAULT

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)

    fun applyPrefs(pr: Prefs, overlay: Boolean) {
        dark = pr.dark
        showDate = pr.showDate
        showPercent = pr.showPercent
        format24 = pr.format24
        textDp = pr.textDp
        drawCamera = if (overlay) false else pr.drawCamera
        roundedTop = !overlay
        baseTypeface = pr.typeface()
        invalidate()
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    private fun weighted(w: Int): Typeface {
        return if (Build.VERSION.SDK_INT >= 28) {
            Typeface.create(baseTypeface, w, false)
        } else if (w >= 500) {
            Typeface.create(baseTypeface, Typeface.BOLD)
        } else {
            baseTypeface
        }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val k = min(1.25f, h / dp(42f))
        fun u(v: Float): Float = dp(v) * k

        val fg = if (dark) Color.WHITE else 0xFF1B1B1F.toInt()
        val bg = if (dark) 0xFF25262B.toInt() else 0xFFF1F0F7.toInt()

        paint.style = Paint.Style.FILL
        paint.color = bg
        val r = if (roundedTop) u(34f) else 0f
        if (r > 0f) {
            c.drawRoundRect(0f, 0f, w, h + r, r, r, paint)
        } else {
            c.drawRect(0f, 0f, w, h, paint)
        }
        val cy = h / 2f + (if (roundedTop) u(2f) else 0f)

        // ---- esquerda: hora e data
        val now = Date(data.timeMillis)
        val timeStr = SimpleDateFormat(if (format24) "HH:mm" else "h:mm", Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now)
        tp.textAlign = Paint.Align.LEFT
        tp.textSize = dp(textDp) * k
        tp.color = fg
        tp.typeface = weighted(500)
        val fm = tp.fontMetrics
        val base = cy - (fm.ascent + fm.descent) / 2f
        var x = u(30f)
        c.drawText(timeStr, x, base, tp)
        x += tp.measureText(timeStr) + u(7f)
        if (showDate) {
            tp.typeface = weighted(400)
            c.drawText(dateStr, x, base, tp)
        }

        // ---- direita: bateria
        var rx = w - u(26f)
        val bw = u(24f)
        val bh = u(13f)
        val nubW = u(1.7f)
        val bodyW = bw - nubW - u(0.8f)
        val bodyL = rx - bw
        val bodyR = bodyL + bodyW
        val top = cy - bh / 2f
        val rad = u(4.8f)
        val body = RectF(bodyL, top, bodyR, top + bh)
        val lvl = data.battery.coerceIn(0, 100) / 100f
        val low = data.battery <= 15 && !data.charging
        val fillColor = if (low) 0xFFE5534B.toInt() else fg

        val clip = Path()
        clip.addRoundRect(body, rad, rad, Path.Direction.CW)
        paint.color = fg
        paint.alpha = 90
        c.drawPath(clip, paint)

        c.save()
        c.clipPath(clip)
        paint.color = fillColor
        paint.alpha = 255
        val fillR = bodyL + bodyW * lvl
        c.drawRect(bodyL, top, fillR, top + bh, paint)
        c.restore()

        paint.color = fg
        paint.alpha = 255
        c.drawRoundRect(rx - nubW, cy - u(2.5f), rx, cy + u(2.5f), nubW / 2f, nubW / 2f, paint)

        if (showPercent) {
            val s = data.battery.toString()
            tp.textAlign = Paint.Align.CENTER
            tp.textSize = u(10.5f)
            tp.typeface = weighted(500)
            val f2 = tp.fontMetrics
            val ty = cy - (f2.ascent + f2.descent) / 2f
            val tx = body.centerX()
            c.save()
            c.clipRect(bodyL, top, fillR, top + bh)
            tp.color = bg
            c.drawText(s, tx, ty, tp)
            c.restore()
            c.save()
            c.clipRect(fillR, top, bodyR, top + bh)
            tp.color = fg
            c.drawText(s, tx, ty, tp)
            c.restore()
            tp.textAlign = Paint.Align.LEFT
        }
        rx -= bw + u(5f)

        // ---- direita: Wi-Fi (3 segmentos)
        if (data.wifiLevel >= 0) {
            val ww = u(16f)
            val s = ww / 18f
            val ox = rx - ww
            val oy = cy - (16f * s) / 2f
            drawWifi(c, ox, oy, s, data.wifiLevel.coerceIn(1, 3), fg)
            rx = ox - u(5f)
        }

        // ---- direita: sinal celular (4 barras)
        if (data.cellLevel >= 0) {
            val barW = u(2.4f)
            val gap = u(1.3f)
            val total = 4 * barW + 3 * gap
            val left = rx - total
            val heights = floatArrayOf(4.5f, 6.8f, 9.4f, 12f)
            val bottom = cy + u(6f)
            for (i in 0..3) {
                val x0 = left + i * (barW + gap)
                val hh = u(heights[i])
                paint.color = fg
                paint.alpha = if (i < data.cellLevel) 255 else 80
                c.drawRoundRect(x0, bottom - hh, x0 + barW, bottom, barW / 2f, barW / 2f, paint)
            }
            paint.alpha = 255
        }

        // ---- câmera frontal (só no preview)
        if (drawCamera) {
            val rr = u(10.5f)
            paint.style = Paint.Style.FILL
            paint.color = Color.BLACK
            paint.alpha = 255
            c.drawCircle(w / 2f, cy, rr, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = u(1.5f)
            paint.color = if (dark) 0xFF4A4B52.toInt() else 0xFFC9C9D0.toInt()
            c.drawCircle(w / 2f, cy, rr + u(0.75f), paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawWifi(c: Canvas, ox: Float, oy: Float, s: Float, segs: Int, color: Int) {
        val cx = ox + 9f * s
        val cy = oy + 15f * s
        val inner = floatArrayOf(0f, 5.8f, 10f)
        val outer = floatArrayOf(4f, 8.3f, 12.6f)
        paint.style = Paint.Style.FILL
        for (i in 0..2) {
            val r1 = inner[i] * s
            val r2 = outer[i] * s
            val path = Path()
            val o = RectF(cx - r2, cy - r2, cx + r2, cy + r2)
            if (r1 == 0f) {
                path.moveTo(cx, cy)
                path.arcTo(o, -135f, 90f, false)
                path.close()
            } else {
                val n = RectF(cx - r1, cy - r1, cx + r1, cy + r1)
                path.arcTo(o, -135f, 90f, true)
                path.arcTo(n, -45f, -90f, false)
                path.close()
            }
            paint.color = color
            paint.alpha = if (i < segs) 255 else 80
            c.drawPath(path, paint)
        }
        paint.alpha = 255
    }
} 
