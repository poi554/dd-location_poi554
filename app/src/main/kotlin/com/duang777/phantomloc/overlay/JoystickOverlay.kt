package com.duang777.phantomloc.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.duang777.phantomloc.ui.theme.PhantomTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * 悬浮摇杆。窗口由 WindowManager 直接添加，里面是一个 ComposeView；
 * 因为没有 Activity，生命周期、状态保存、ViewModelStore 三个 owner 都由 [OverlayOwner] 提供。
 * 所有窗口操作都切回主线程，服务的 tick 线程可以直接调用。
 */
object JoystickOverlay {
    private val main = Handler(Looper.getMainLooper())
    private var host: Host? = null

    private val _showing = MutableStateFlow(false)
    val showing: StateFlow<Boolean> = _showing.asStateFlow()

    /** 摇杆折叠成小气泡时为 false。每次显示都从收起的小球开始。 */
    internal var expanded by mutableStateOf(false)
        private set

    private var posX = -1
    private var posY = -1

    fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun show(context: Context) {
        val appContext = context.applicationContext
        main.post {
            if (host != null || !canShow(appContext)) return@post
            expanded = false
            host = Host(appContext).also {
                try {
                    it.attach()
                } catch (_: Exception) {
                    it.detach()
                    host = null
                }
            }
            _showing.value = host != null
        }
    }

    fun hide() {
        main.post {
            host?.detach()
            host = null
            _showing.value = false
        }
    }

    fun toggle(context: Context) {
        if (_showing.value) hide() else show(context)
    }

    /** 展开 / 收起。窗口尺寸变化后会按新尺寸挪回屏幕内，收起时贴到最近的一侧。 */
    internal fun setExpanded(value: Boolean) {
        expanded = value
        host?.settleAfterResize()
    }

    /** 小球松手后贴到最近的左右边缘。 */
    internal fun snapToEdge() {
        host?.settle(snap = true)
    }

    /** 拖动时由悬浮窗内部调用，dx/dy 为屏幕像素。 */
    internal fun moveBy(dx: Float, dy: Float) {
        host?.moveBy(dx, dy)
    }

    /**
     * 当前触点在屏幕上的位置。取自 MotionEvent.rawX/rawY，不依赖窗口位置，
     * 窗口在手指下面移动时也不会算错。
     */
    internal fun pointerOnScreen(): Offset = host?.view?.let { Offset(it.rawX, it.rawY) } ?: Offset.Zero

    /** 窗口根视图：在事件分发给 Compose 之前先记下屏幕坐标。 */
    private class RawTouchFrame(context: Context) : FrameLayout(context) {
        var rawX = 0f
        var rawY = 0f

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            rawX = ev.rawX
            rawY = ev.rawY
            return super.dispatchTouchEvent(ev)
        }
    }

    private class Host(private val context: Context) {
        private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        private val owner = OverlayOwner()
        private val compose = ComposeView(context)
        val view = RawTouchFrame(context).apply { addView(compose) }
        private val density = context.resources.displayMetrics.density
        private val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val metrics = context.resources.displayMetrics
            // 默认是屏幕右侧的收起小球（52dp，离边 6dp），高度取 30%，避开「回到位置」按钮和底部卡片。
            if (posX < 0) posX = metrics.widthPixels - (58 * density).toInt()
            if (posY < 0) posY = (metrics.heightPixels * 0.18f).toInt()
            x = posX
            y = posY
        }

        fun attach() {
            owner.create()
            view.setViewTreeLifecycleOwner(owner)
            view.setViewTreeSavedStateRegistryOwner(owner)
            view.setViewTreeViewModelStoreOwner(owner)
            compose.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            compose.setContent {
                PhantomTheme {
                    JoystickContent(onStop = { com.duang777.phantomloc.sim.SimController.stop() })
                }
            }
            wm.addView(view, params)
            owner.resume()
        }

        fun detach() {
            owner.destroy()
            if (view.isAttachedToWindow || view.parent != null) {
                try {
                    wm.removeView(view)
                } catch (_: IllegalArgumentException) {
                    // 已经被系统移除。
                }
            }
            compose.disposeComposition()
        }

        /** 窗口尺寸变了（展开 / 收起）：等布局完成再把它挪回屏幕内，并以变化前的中心判断该贴哪一侧。 */
        fun settleAfterResize() {
            val centerBefore = params.x + view.width / 2f
            val listener = object : android.view.View.OnLayoutChangeListener {
                override fun onLayoutChange(v: android.view.View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                    if (r - l == or - ol && b - t == ob - ot) return
                    v.removeOnLayoutChangeListener(this)
                    v.post { settle(snap = !expanded, referenceCenterX = centerBefore) }
                }
            }
            view.addOnLayoutChangeListener(listener)
        }

        fun settle(snap: Boolean, referenceCenterX: Float = params.x + view.width / 2f) {
            if (view.windowToken == null) return
            val metrics = context.resources.displayMetrics
            val maxX = (metrics.widthPixels - view.width).coerceAtLeast(0)
            val maxY = (metrics.heightPixels - view.height).coerceAtLeast(0)
            val low = (6 * density).toInt().coerceAtMost(maxX)
            val high = (maxX - low).coerceAtLeast(low)
            params.x = when {
                snap -> if (referenceCenterX < metrics.widthPixels / 2f) low else high
                else -> params.x.coerceIn(low, high)
            }
            params.y = params.y.coerceIn(0, maxY)
            posX = params.x
            posY = params.y
            wm.updateViewLayout(view, params)
        }

        fun moveBy(dx: Float, dy: Float) {
            val metrics = context.resources.displayMetrics
            val maxX = (metrics.widthPixels - view.width).coerceAtLeast(0)
            val maxY = (metrics.heightPixels - view.height).coerceAtLeast(0)
            params.x = (params.x + dx.roundToInt()).coerceIn(0, maxX)
            params.y = (params.y + dy.roundToInt()).coerceIn(0, maxY)
            posX = params.x
            posY = params.y
            if (view.windowToken != null) wm.updateViewLayout(view, params)
        }
    }

    /** 没有 Activity 时给 ComposeView 提供它需要的三个 owner。 */
    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)
        override val viewModelStore = ViewModelStore()
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

        fun create() {
            savedState.performAttach()
            savedState.performRestore(null)
            registry.currentState = Lifecycle.State.CREATED
        }

        fun resume() {
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
            viewModelStore.clear()
        }
    }
}
