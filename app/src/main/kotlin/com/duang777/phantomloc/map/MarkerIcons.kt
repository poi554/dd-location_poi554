package com.duang777.phantomloc.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory

/** 地图标记的位图。全部用 Canvas 现画，不依赖图片资源，深浅色都清晰。 */
internal class MarkerIcons(context: Context) {
    private val density = context.resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val brand = 0xFF5B5BF7.toInt()
    private val mint = 0xFF16C79A.toInt()

    /** 选中点的水滴形图钉，锚点在底部尖端。 */
    val pin: BitmapDescriptor by lazy {
        val w = dp(40f).toInt()
        val h = dp(54f).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = w / 2f
        val r = dp(14f)
        val cy = dp(19f)
        val body = Path().apply {
            addCircle(cx, cy, r, Path.Direction.CW)
            moveTo(cx - r * 0.82f, cy + r * 0.58f)
            quadTo(cx - r * 0.2f, cy + r * 1.3f, cx, h - dp(4f))
            quadTo(cx + r * 0.2f, cy + r * 1.3f, cx + r * 0.82f, cy + r * 0.58f)
            close()
        }
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x00000000
            setShadowLayer(dp(4f), 0f, dp(2f), 0x55000000)
        }
        c.drawPath(body, shadow)
        c.drawPath(body, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brand })
        c.drawCircle(cx, cy, r * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
        BitmapDescriptorFactory.fromBitmap(bmp)
    }

    private val waypointCache = HashMap<String, BitmapDescriptor>()

    /** 路线上的编号圆点。起点薄荷色，终点靛紫实心，中间白底靛紫描边。 */
    fun waypoint(number: Int, kind: WaypointKind): BitmapDescriptor = waypointCache.getOrPut("$kind-$number") {
        val size = dp(30f).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = size / 2f
        val r = dp(11f)
        val fill = when (kind) {
            WaypointKind.START -> mint
            WaypointKind.END -> brand
            WaypointKind.MID -> 0xFFFFFFFF.toInt()
        }
        val textColor = if (kind == WaypointKind.MID) brand else 0xFFFFFFFF.toInt()
        c.drawCircle(cx, cx + dp(1f), r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000; maskFilter = android.graphics.BlurMaskFilter(dp(2f), android.graphics.BlurMaskFilter.Blur.NORMAL) })
        c.drawCircle(cx, cx, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
        c.drawCircle(cx, cx, r - dp(1f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (kind == WaypointKind.MID) brand else 0xFFFFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = dp(2f)
        })
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = dp(if (number > 99) 8f else 11f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        c.drawText(number.toString(), cx, cx - (text.descent() + text.ascent()) / 2f, text)
        BitmapDescriptorFactory.fromBitmap(bmp)
    }

    /** 模拟位置：薄荷圆点 + 向外扩散的光环，逐帧播放。 */
    val pulseFrames: ArrayList<BitmapDescriptor> by lazy {
        val size = dp(96f).toInt()
        val frames = ArrayList<BitmapDescriptor>()
        val count = 18
        for (i in 0 until count) {
            val t = i / count.toFloat()
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val cx = size / 2f
            val ringR = dp(9f) + (dp(46f) - dp(9f)) * t
            val alpha = ((1f - t) * 110).toInt().coerceIn(0, 255)
            c.drawCircle(cx, cx, ringR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (alpha shl 24) or (mint and 0x00FFFFFF) })
            c.drawCircle(cx, cx, dp(15f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3316C79A })
            c.drawCircle(cx, cx, dp(9.5f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x00000000
                setShadowLayer(dp(3f), 0f, dp(1f), 0x55000000)
            })
            c.drawCircle(cx, cx, dp(9.5f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
            c.drawCircle(cx, cx, dp(6.5f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mint })
            frames += BitmapDescriptorFactory.fromBitmap(bmp)
        }
        frames
    }
}

internal enum class WaypointKind { START, MID, END }
