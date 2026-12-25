package com.itachi.agent.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

class ItachiAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: ItachiAccessibilityService? = null
            private set

        fun isRunning(): Boolean = instance != null
    }

    private var windowManager: WindowManager? = null
    private var cursorView: FloatingCursorView? = null
    private var cursorParams: WindowManager.LayoutParams? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        setupCursorOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Events are observed on-demand via rootInActiveWindow
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        super.onDestroy()
        cursorView?.let { windowManager?.removeView(it) }
        cursorView = null
        instance = null
    }

    private fun setupCursorOverlay() {
        mainHandler.post {
            if (cursorView != null) return@post
            val view = FloatingCursorView(this)
            val params = WindowManager.LayoutParams(
                96,
                96,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 400
                y = 600
            }
            cursorParams = params
            cursorView = view
            try {
                windowManager?.addView(view, params)
                view.visibility = View.GONE
            } catch (_: Exception) {
            }
        }
    }

    fun showCursorAt(x: Int, y: Int, pulse: Boolean = false) {
        mainHandler.post {
            val view = cursorView ?: return@post
            val params = cursorParams ?: return@post
            view.visibility = View.VISIBLE
            params.x = (x - 48).coerceAtLeast(0)
            params.y = (y - 48).coerceAtLeast(0)
            try {
                windowManager?.updateViewLayout(view, params)
                if (pulse) view.triggerPulse()
            } catch (_: Exception) {
            }
        }
    }

    fun hideCursor() {
        mainHandler.post {
            cursorView?.visibility = View.GONE
        }
    }

    suspend fun captureScreenBase64(): String? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    try {
                        val hwBuffer = screenshot.hardwareBuffer
                        val bitmap = Bitmap.wrapHardwareBuffer(hwBuffer, screenshot.colorSpace)
                        hwBuffer.close()
                        if (bitmap == null) {
                            cont.resume(null)
                            return
                        }
                        val swBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                        bitmap.recycle()
                        val scaled = Bitmap.createScaledBitmap(
                            swBitmap,
                            (swBitmap.width * 0.5f).toInt().coerceAtLeast(360),
                            (swBitmap.height * 0.5f).toInt().coerceAtLeast(640),
                            true
                        )
                        swBitmap.recycle()
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                        scaled.recycle()
                        cont.resume(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP))
                    } catch (_: Exception) {
                        cont.resume(null)
                    }
                }

                override fun onFailure(errorCode: Int) {
                    cont.resume(null)
                }
            }
        )
    }

    fun dumpUiTree(): String {
        val root = rootInActiveWindow ?: return "No active window."
        val sb = StringBuilder()
        var count = 0
        fun traverse(node: AccessibilityNodeInfo?) {
            if (node == null || count > 80) return
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val clickable = node.isClickable
            val editable = node.isEditable
            val scrollable = node.isScrollable
            if (text.isNotEmpty() || desc.isNotEmpty() || clickable || editable) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val cx = rect.centerX()
                val cy = rect.centerY()
                sb.append("[$count] ")
                if (text.isNotEmpty()) sb.append("\"$text\" ")
                if (desc.isNotEmpty()) sb.append("($desc) ")
                sb.append("at ($cx,$cy)")
                if (clickable) sb.append(" [click]")
                if (editable) sb.append(" [edit]")
                if (scrollable) sb.append(" [scroll]")
                sb.append("\n")
                count++
            }
            for (i in 0 until node.childCount) {
                traverse(node.getChild(i))
            }
        }
        traverse(root)
        return sb.toString().ifEmpty { "Empty UI tree." }
    }

    fun performTap(x: Float, y: Float): Boolean {
        showCursorAt(x.toInt(), y.toInt(), pulse = true)
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun performLongPress(x: Float, y: Float): Boolean {
        showCursorAt(x.toInt(), y.toInt(), pulse = true)
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 650))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun performSwipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long = 350): Boolean {
        showCursorAt(x1.toInt(), y1.toInt(), pulse = false)
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()
        mainHandler.postDelayed({ showCursorAt(x2.toInt(), y2.toInt(), pulse = true) }, durationMs / 2)
        return dispatchGesture(gesture, null, null)
    }

    fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun pressBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun pressHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
}

class FloatingCursorView(context: Context) : View(context) {
    private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF3B30") // Itachi crimson
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#78FFE2") // Roamies cyan accent
        style = Paint.Style.FILL
    }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(110, 255, 59, 48)
        style = Paint.Style.FILL
    }
    private var pulseRadius = 0f

    fun triggerPulse() {
        pulseRadius = 42f
        invalidate()
        postDelayed({
            pulseRadius = 0f
            invalidate()
        }, 220)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        if (pulseRadius > 0f) {
            canvas.drawCircle(cx, cy, pulseRadius, ripplePaint)
        }
        canvas.drawCircle(cx, cy, 20f, outerPaint)
        canvas.drawCircle(cx, cy, 7f, innerPaint)
    }
}
