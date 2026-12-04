package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Choreographer
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

class FloatingFpsOverlayService : Service() {

  companion object {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start(context: Context) {
      if (!Settings.canDrawOverlays(context)) return
      context.startService(Intent(context, FloatingFpsOverlayService::class.java))
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, FloatingFpsOverlayService::class.java))
    }
  }

  private var windowManager: WindowManager? = null
  private var overlayRoot: View? = null
  private var fpsTextView: TextView? = null
  private var metaTextView: TextView? = null

  private val handler = Handler(Looper.getMainLooper())
  private var lastFrameNanos = 0L
  private var frameCounter = 0
  private var lastUpdateMs = 0L
  private var active = false

  private val choreographerCallback =
    object : Choreographer.FrameCallback {
      override fun doFrame(frameTimeNanos: Long) {
        if (!active) return
        frameCounter++
        val nowMs = System.currentTimeMillis()
        if (lastUpdateMs == 0L) lastUpdateMs = nowMs
        if (nowMs - lastUpdateMs >= 500L) {
          val elapsed = (nowMs - lastUpdateMs).coerceAtLeast(1L)
          val cadenceFps = ((frameCounter * 1000f) / elapsed).roundToInt()
          frameCounter = 0
          lastUpdateMs = nowMs
          updatePillText(cadenceFps)
        }
        lastFrameNanos = frameTimeNanos
        Choreographer.getInstance().postFrameCallback(this)
      }
    }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    if (!Settings.canDrawOverlays(this)) {
      stopSelf()
      return
    }
    windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    createOverlayView()
    active = true
    _isRunning.value = true
    Choreographer.getInstance().postFrameCallback(choreographerCallback)
  }

  private fun createOverlayView() {
    val density = resources.displayMetrics.density
    fun dp(v: Int): Int = (v * density).roundToInt()

    val container =
      LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(8), dp(10), dp(8))
        background =
          GradientDrawable().apply {
            setColor(Color.parseColor("#E6121214"))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.parseColor("#4D3F3F46"))
          }
      }

    val textCol =
      LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
      }

    val fpsView =
      TextView(this).apply {
        setTextColor(Color.parseColor("#22C55E"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        paint.isFakeBoldText = true
        text = "-- FPS"
      }
    fpsTextView = fpsView

    val metaView =
      TextView(this).apply {
        setTextColor(Color.parseColor("#94A3B8"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        text = "60Hz • --°C"
      }
    metaTextView = metaView

    textCol.addView(fpsView)
    textCol.addView(metaView)

    val closeBtn =
      TextView(this).apply {
        setTextColor(Color.parseColor("#CBD5E1"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setPadding(dp(10), dp(2), dp(4), dp(2))
        text = "✕"
        contentDescription = "Close FPS overlay"
        setOnClickListener { stopSelf() }
      }

    container.addView(textCol)
    container.addView(closeBtn)

    val type =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        type,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = dp(16)
        y = dp(96)
      }

    var initialX = 0
    var initialY = 0
    var initialTouchX = 0f
    var initialTouchY = 0f

    container.setOnTouchListener { _, event ->
      when (event.action) {
        MotionEvent.ACTION_DOWN -> {
          initialX = params.x
          initialY = params.y
          initialTouchX = event.rawX
          initialTouchY = event.rawY
          true
        }
        MotionEvent.ACTION_MOVE -> {
          params.x = initialX + (event.rawX - initialTouchX).toInt()
          params.y = initialY + (event.rawY - initialTouchY).toInt()
          runCatching { windowManager?.updateViewLayout(container, params) }
          true
        }
        else -> false
      }
    }

    overlayRoot = container
    runCatching { windowManager?.addView(container, params) }.onFailure { stopSelf() }
  }

  private fun updatePillText(cadenceFps: Int) {
    val dm = getSystemService(DISPLAY_SERVICE) as DisplayManager
    val hz = dm.getDisplay(Display.DEFAULT_DISPLAY)?.mode?.refreshRate?.roundToInt() ?: 60
    val battIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val tempC = (battIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f

    fpsTextView?.text = "$cadenceFps FPS (Overlay)"
    metaTextView?.text = "${hz}Hz • ${String.format("%.1f", tempC)}°C"
  }

  override fun onDestroy() {
    active = false
    _isRunning.value = false
    handler.post { Choreographer.getInstance().removeFrameCallback(choreographerCallback) }
    overlayRoot?.let { runCatching { windowManager?.removeView(it) } }
    overlayRoot = null
    super.onDestroy()
  }
}
