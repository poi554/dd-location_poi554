package com.duang777.phantomloc.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.duang777.phantomloc.R

/**
 * 选点和路线随主题翻转。真实位置固定蓝白，模拟位置固定红白，便于在日夜地图间辨认。
 */
internal class MarkerIcons(private val context: Context, dark: Boolean) {
    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val ink = if (dark) 0xFFF2F3EE.toInt() else 0xFF111318.toInt()
    private val paper = if (dark) 0xFF15171C.toInt() else 0xFFFFFFFF.toInt()
    private val volt = 0xFFD7FF3F.toInt()

    val inkColor: Int get() = ink
    /** 路线线下面的衬边，取纸面色。 */
    val casing: Int get() = paper
    /** 已走部分的管子，固定深色，Volt 压在上面才看得清。 */
    val tubeColor: Int get() = 0xFF111318.toInt()
    val voltColor: Int get() = volt

    private fun paint(color: Int, block: Paint.() -> Unit = {}) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; block() }

    /** 选中点：Ink 的 ic_dd_pin，36dp 高，下方有一层软阴影。锚点在针尖。 */
    val pin: BitmapDescriptor by lazy {
        val h = dp(36f)
        val w = h * 20f / 26f
        val pad = dp(6f)
        val drawable = DrawableCompat.wrap(ContextCompat.getDrawable(context, R.drawable.ic_dd_pin)!!.mutate())
        DrawableCompat.setTint(drawable, ink)
        val mask = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, mask.width, mask.height)
        drawable.draw(Canvas(mask))

        val bmp = Bitmap.createBitmap((w + pad * 2).toInt(), (h + pad * 2).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val offset = IntArray(2)
        val blurred = mask.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(dp(3f), BlurMaskFilter.Blur.NORMAL) }, offset)
        c.drawBitmap(blurred, pad + offset[0], pad + offset[1] + dp(1.5f), paint(0x59000000))
        c.drawBitmap(mask, pad, pad, null)
        BitmapDescriptorFactory.fromBitmap(bmp)
    }

    /** 与 [pin] 的位图高度配套的锚点 y：针尖在位图底边往上 pad 的位置。 */
    val pinAnchorY: Float get() = (dp(36f) + dp(6f)) / (dp(36f) + dp(12f))

    private val waypointCache = HashMap<String, BitmapDescriptor>()

    /** 路线节点：Ink 圆加白边和白色序号，起点写「起」，终点写「终」。 */
    fun waypoint(number: Int, kind: WaypointKind): BitmapDescriptor = waypointCache.getOrPut("$kind-$number") {
        val size = dp(32f).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val r = dp(13f)
        c.drawCircle(cx, cx + dp(1f), r, paint(0x44000000) { maskFilter = BlurMaskFilter(dp(2f), BlurMaskFilter.Blur.NORMAL) })
        c.drawCircle(cx, cx, r, paint(paper))
        c.drawCircle(cx, cx, r - dp(2f), paint(ink))
        val label = when (kind) {
            WaypointKind.START -> "起"
            WaypointKind.END -> "终"
            WaypointKind.MID -> number.toString()
        }
        val text = paint(paper) {
            textSize = dp(if (kind == WaypointKind.MID && number > 99) 8f else 11f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        c.drawText(label, cx, cx - (text.descent() + text.ascent()) / 2f, text)
        BitmapDescriptorFactory.fromBitmap(bmp)
    }

    /** 蓝色静态圆点，外圈仅用于突出定位，不表示精度范围。 */
    val realDot: BitmapDescriptor by lazy {
        val size = dp(40f).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        c.drawCircle(cx, cx, dp(19f), paint(0x302075FF))
        c.drawCircle(cx, cx + dp(1f), dp(10f), paint(0x44000000) { maskFilter = BlurMaskFilter(dp(2f), BlurMaskFilter.Blur.NORMAL) })
        c.drawCircle(cx, cx, dp(10f), paint(0xFFFFFFFF.toInt()))
        c.drawCircle(cx, cx, dp(7.5f), paint(0xFF176BF5.toInt()))
        BitmapDescriptorFactory.fromBitmap(bmp)
    }

    /** 模拟位置：红色脉冲，白边与白色圆心。 */
    val pulseFrames: ArrayList<BitmapDescriptor> by lazy {
        val red = 0xFFE82A38.toInt()
        val white = 0xFFFFFFFF.toInt()
        val size = dp(104f).toInt()
        val frames = ArrayList<BitmapDescriptor>()
        val count = 20
        for (i in 0 until count) {
            val t = i / count.toFloat()
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val cx = size / 2f
            val ringR = dp(11f) + (dp(50f) - dp(11f)) * t
            val a = ((1f - t) * 255).toInt().coerceIn(0, 255)
            c.drawCircle(cx, cx, ringR, paint((a * 3 / 10 shl 24) or (red and 0x00FFFFFF)))
            c.drawCircle(cx, cx, ringR, paint((a shl 24) or (red and 0x00FFFFFF)) { style = Paint.Style.STROKE; strokeWidth = dp(3f) })
            c.drawCircle(cx, cx + dp(1f), dp(11f), paint(0x44000000) { maskFilter = BlurMaskFilter(dp(3f), BlurMaskFilter.Blur.NORMAL) })
            c.drawCircle(cx, cx, dp(11f), paint(white))
            c.drawCircle(cx, cx, dp(9f), paint(red))
            c.drawCircle(cx, cx, dp(3f), paint(white))
            frames += BitmapDescriptorFactory.fromBitmap(bmp)
        }
        frames
    }
}

internal enum class WaypointKind { START, MID, END }
