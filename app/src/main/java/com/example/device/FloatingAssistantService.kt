package com.example.device

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class FloatingAssistantState(
    val isRunning: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val statusMessage: String = "Floating assistant bubble is off."
)

class FloatingAssistantService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            _floatingState.value = FloatingAssistantState(
                isRunning = false,
                hasOverlayPermission = false,
                statusMessage = "Overlay permission (Display over other apps) is not granted. Using in-app quick trigger fallback."
            )
            stopSelf()
            return START_NOT_STICKY
        }

        if (overlayView == null) {
            attachBubble()
        }
        _floatingState.value = FloatingAssistantState(
            isRunning = overlayView != null,
            hasOverlayPermission = true,
            statusMessage = if (overlayView != null) {
                "Floating Touch AI bubble is active. Tap to open Touch AI or tap ✕ to dismiss."
            } else {
                "Overlay window could not be attached on this device."
            }
        )
        return START_NOT_STICKY
    }

    private fun attachBubble() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 32
            y = 260
        }

        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val padH = (12 * density).toInt()
            val padV = (8 * density).toInt()
            setPadding(padH, padV, padH, padV)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 28 * density
                setColor(Color.parseColor("#E6101B38"))
                setStroke((1.5f * density).toInt(), Color.parseColor("#38BDF8"))
            }
        }

        val launchLabel = TextView(this).apply {
            text = "Touch AI"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(0, 0, (10 * density).toInt(), 0)
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#F87171"))
            textSize = 14f
            setPadding((6 * density).toInt(), (2 * density).toInt(), (2 * density).toInt(), (2 * density).toInt())
            contentDescription = "Close floating assistant"
            setOnClickListener {
                stopSelf()
            }
        }

        var downX = 0f
        var downY = 0f
        var startParamX = 0
        var startParamY = 0
        var moved = false

        launchLabel.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startParamX = params.x
                    startParamY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = startParamX + dx
                    params.y = startParamY + dy
                    try {
                        wm.updateViewLayout(container, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        v.performClick()
                        val launch = Intent(this@FloatingAssistantService, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(launch)
                    }
                    true
                }
                else -> false
            }
        }

        container.addView(launchLabel)
        container.addView(closeBtn)

        try {
            wm.addView(container, params)
            overlayView = container
        } catch (_: Exception) {
            overlayView = null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let { view ->
            try {
                windowManager?.removeViewImmediate(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        _floatingState.value = _floatingState.value.copy(
            isRunning = false,
            hasOverlayPermission = try {
                Settings.canDrawOverlays(this)
            } catch (_: Exception) {
                false
            },
            statusMessage = "Floating assistant bubble stopped."
        )
    }

    companion object {
        private val _floatingState = MutableStateFlow(FloatingAssistantState())
        val floatingState: StateFlow<FloatingAssistantState> = _floatingState.asStateFlow()

        fun refreshPermissionState(context: Context) {
            val granted = try {
                Settings.canDrawOverlays(context)
            } catch (_: Exception) {
                false
            }
            val current = _floatingState.value
            _floatingState.value = current.copy(
                hasOverlayPermission = granted,
                isRunning = if (granted) current.isRunning else false,
                statusMessage = when {
                    !granted -> "Overlay permission not granted. Touch AI offers an in-app quick trigger fallback."
                    current.isRunning -> current.statusMessage
                    else -> "Overlay permission granted. Floating bubble is ready to start."
                }
            )
        }

        fun startService(context: Context): Boolean {
            val granted = try {
                Settings.canDrawOverlays(context)
            } catch (_: Exception) {
                false
            }
            if (!granted) {
                _floatingState.value = FloatingAssistantState(
                    isRunning = false,
                    hasOverlayPermission = false,
                    statusMessage = "Cannot show floating bubble without Android 'Display over other apps' permission. Use the in-app quick trigger fallback instead."
                )
                return false
            }
            val intent = Intent(context, FloatingAssistantService::class.java)
            context.startService(intent)
            _floatingState.value = FloatingAssistantState(
                isRunning = true,
                hasOverlayPermission = true,
                statusMessage = "Floating Touch AI bubble started."
            )
            return true
        }

        fun stopService(context: Context) {
            try {
                context.stopService(Intent(context, FloatingAssistantService::class.java))
            } catch (_: Exception) {
            }
            val granted = try {
                Settings.canDrawOverlays(context)
            } catch (_: Exception) {
                false
            }
            _floatingState.value = FloatingAssistantState(
                isRunning = false,
                hasOverlayPermission = granted,
                statusMessage = "Floating assistant bubble stopped."
            )
        }
    }
}
