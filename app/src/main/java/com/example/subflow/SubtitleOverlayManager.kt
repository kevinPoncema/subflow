package com.example.subflow

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.example.subflow.config.PipelineConfig
import kotlin.math.roundToInt

class SubtitleOverlayManager(context: Context) {

    private val appContext: Context = context.applicationContext
    private val windowManager: WindowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var overlayView: View? = null
    private var translatedTextView: TextView? = null
    private var originalTextView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isAttached = false

    fun show(initialText: String = appContext.getString(R.string.subtitle_listening)) {
        runOnMainThread {
            if (!Settings.canDrawOverlays(appContext)) {
                Log.w(TAG, "Permiso SYSTEM_ALERT_WINDOW no concedido; no se mostrará el overlay.")
                return@runOnMainThread
            }
            if (!isAttached) {
                attachOverlayView(initialText)
            } else {
                overlayView?.visibility = View.VISIBLE
            }
        }
    }

    fun updateSubtitle(translatedText: String, originalText: String? = null) {
        runOnMainThread {
            if (!isAttached) {
                if (!Settings.canDrawOverlays(appContext)) return@runOnMainThread
                attachOverlayView(translatedText)
            }
            translatedTextView?.text = translatedText
            val originalView = originalTextView ?: return@runOnMainThread
            if (!originalText.isNullOrBlank()) {
                originalView.text = originalText
                originalView.visibility = View.VISIBLE
            } else {
                originalView.visibility = View.GONE
            }
        }
    }

    fun hide() {
        runOnMainThread {
            detachOverlayView()
        }
    }

    fun release() {
        runOnMainThread {
            detachOverlayView()
        }
    }

    @SuppressLint("InflateParams", "ClickableViewAccessibility")
    private fun attachOverlayView(initialText: String) {
        val inflater = LayoutInflater.from(appContext)
        val rootView = inflater.inflate(R.layout.view_subtitle_overlay, null)
        val tvTranslated = rootView.findViewById<TextView>(R.id.tvTranslatedSubtitle)
        val tvOriginal = rootView.findViewById<TextView>(R.id.tvOriginalSubtitle)
        tvTranslated.text = initialText

        val density = appContext.resources.displayMetrics.density
        val initialBottomOffset =
            (PipelineConfig.OVERLAY_INITIAL_BOTTOM_OFFSET_DP * density).roundToInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = initialBottomOffset
        }

        val container = rootView.findViewById<View>(R.id.subtitleContainer)
        container.setOnTouchListener(createVerticalDragListener(rootView, params, density))

        try {
            windowManager.addView(rootView, params)
            overlayView = rootView
            translatedTextView = tvTranslated
            originalTextView = tvOriginal
            layoutParams = params
            isAttached = true
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo adjuntar la ventana flotante al WindowManager", e)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createVerticalDragListener(
        rootView: View,
        params: WindowManager.LayoutParams,
        density: Float
    ): View.OnTouchListener {
        var initialY = 0
        var initialTouchY = 0f

        return View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val deltaY = (event.rawY - initialTouchY).roundToInt()
                    val minMargin = (PipelineConfig.OVERLAY_EDGE_MARGIN_DP * density).roundToInt()
                    val screenHeight = getScreenHeightPx()
                    val viewHeight = rootView.height.coerceAtLeast(
                        (PipelineConfig.OVERLAY_MIN_HEIGHT_DP * density).roundToInt()
                    )
                    val maxOffset = (screenHeight - viewHeight - minMargin).coerceAtLeast(minMargin)

                    // Con Gravity.BOTTOM, arrastrar hacia arriba (deltaY < 0) aumenta params.y.
                    params.y = (initialY - deltaY).coerceIn(minMargin, maxOffset)
                    if (isAttached) {
                        try {
                            windowManager.updateViewLayout(rootView, params)
                        } catch (e: IllegalArgumentException) {
                            Log.w(TAG, "Vista flotante ya no adjunta al actualizar posición", e)
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
    }

    private fun getScreenHeightPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.height()
        } else {
            appContext.resources.displayMetrics.heightPixels
        }
    }

    private fun detachOverlayView() {
        val view = overlayView ?: return
        if (isAttached) {
            try {
                windowManager.removeViewImmediate(view)
            } catch (e: Exception) {
                Log.w(TAG, "Error al remover la vista flotante del WindowManager", e)
            }
        }
        isAttached = false
        overlayView = null
        translatedTextView = null
        originalTextView = null
        layoutParams = null
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        private const val TAG = "SubtitleOverlayManager"
    }
}
