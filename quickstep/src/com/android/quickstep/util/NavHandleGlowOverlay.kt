package com.android.quickstep.util

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import kotlin.math.max
import kotlin.math.min

/**
 * Modern Material You / Gemini-inspired bottom-edge luminous aura rendered while
 * long-pressing the navigation handle to invoke Assistant / Circle to Search.
 */
object NavHandleGlowOverlay {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var glowView: GlowView? = null
    private var isAttached = false

    @JvmStatic
    fun showPress(context: Context, durationMs: Long) {
        val appContext = context.applicationContext
        mainHandler.post {
            ensureAttached(appContext)
            glowView?.startPress(durationMs.coerceIn(180L, 900L))
        }
    }

    @JvmStatic
    fun triggerBurst(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post {
            ensureAttached(appContext)
            glowView?.startBurst { detachLocked() }
        }
    }

    @JvmStatic
    fun dismiss() {
        mainHandler.post {
            val view = glowView ?: return@post
            view.startDismiss { detachLocked() }
        }
    }

    private fun ensureAttached(context: Context) {
        if (isAttached && glowView != null) return
        val wm = context.getSystemService(WindowManager::class.java) ?: return
        val density = context.resources.displayMetrics.density
        val overlayHeight = (156f * density).toInt()
        val view = GlowView(context)
        val params = createWindowParams(overlayHeight, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        try {
            wm.addView(view, params)
            windowManager = wm
            glowView = view
            isAttached = true
            return
        } catch (_: Throwable) {
        }
        try {
            val fallbackParams = createWindowParams(overlayHeight, 2024 /* TYPE_NAVIGATION_BAR_PANEL */)
            wm.addView(view, fallbackParams)
            windowManager = wm
            glowView = view
            isAttached = true
        } catch (_: Throwable) {
            windowManager = null
            glowView = null
            isAttached = false
        }
    }

    private fun createWindowParams(heightPx: Int, windowType: Int): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            heightPx,
            windowType,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            title = "NavHandleGlowOverlay"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun detachLocked() {
        val view = glowView
        val wm = windowManager
        glowView = null
        windowManager = null
        isAttached = false
        if (view != null) {
            view.cancelAnimations()
            if (wm != null) {
                try {
                    wm.removeViewImmediate(view)
                } catch (_: Throwable) {
                    try {
                        wm.removeView(view)
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private class GlowView(context: Context) : View(context) {
        private val density = context.resources.displayMetrics.density
        private val palette = resolvePalette(context)
        private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val shimmerMatrix = Matrix()
        private val pillRect = RectF()
        private val ribbonRect = RectF()

        private var progress = 0f
        private var burstProgress = 0f
        private var overlayAlpha = 0f
        private var shimmerPhase = 0f

        private var pressAnimator: ValueAnimator? = null
        private var burstAnimator: ValueAnimator? = null
        private var dismissAnimator: ValueAnimator? = null
        private var shimmerAnimator: ValueAnimator? = null

        private val easeOutEmphasized = PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f)

        init {
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }

        private fun resolvePalette(context: Context): IntArray {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    val c1 = context.getColor(android.R.color.system_accent1_400)
                    val c2 = context.getColor(android.R.color.system_accent3_300)
                    val c3 = context.getColor(android.R.color.system_accent2_300)
                    val c4 = context.getColor(android.R.color.system_accent1_200)
                    return intArrayOf(c1, c2, c3, c4, c1)
                } catch (_: Throwable) {
                }
            }
            return intArrayOf(
                Color.parseColor("#FF4285F4"),
                Color.parseColor("#FF8E6BFF"),
                Color.parseColor("#FF00D4FF"),
                Color.parseColor("#FF68A8FF"),
                Color.parseColor("#FF4285F4"),
            )
        }

        fun startPress(durationMs: Long) {
            cancelAnimations()
            burstProgress = 0f
            shimmerAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 950L
                repeatCount = ValueAnimator.INFINITE
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener {
                    shimmerPhase = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
            pressAnimator = ValueAnimator.ofFloat(progress, 1f).apply {
                duration = durationMs
                interpolator = easeOutEmphasized
                addUpdateListener {
                    progress = it.animatedValue as Float
                    overlayAlpha = min(1f, progress * 1.45f)
                    invalidate()
                }
                start()
            }
        }

        fun startBurst(onFinished: () -> Unit) {
            pressAnimator?.cancel()
            dismissAnimator?.cancel()
            burstAnimator?.cancel()
            progress = max(progress, 0.85f)
            overlayAlpha = 1f
            burstAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 320L
                interpolator = DecelerateInterpolator(1.7f)
                addUpdateListener {
                    burstProgress = it.animatedValue as Float
                    overlayAlpha = 1f - burstProgress * burstProgress
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        onFinished()
                    }
                })
                start()
            }
        }

        fun startDismiss(onFinished: () -> Unit) {
            if (burstAnimator?.isRunning == true) return
            pressAnimator?.cancel()
            dismissAnimator?.cancel()
            val startAlpha = overlayAlpha
            val startProgress = progress
            dismissAnimator = ValueAnimator.ofFloat(1f, 0f).apply {
                duration = 170L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    val t = it.animatedValue as Float
                    overlayAlpha = startAlpha * t
                    progress = startProgress * t
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        onFinished()
                    }
                })
                start()
            }
        }

        fun cancelAnimations() {
            pressAnimator?.cancel()
            burstAnimator?.cancel()
            dismissAnimator?.cancel()
            shimmerAnimator?.cancel()
            pressAnimator = null
            burstAnimator = null
            dismissAnimator = null
            shimmerAnimator = null
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f || overlayAlpha <= 0.005f) return

            val cx = w * 0.5f
            val baseY = h - 4f * density
            val expand = progress + burstProgress * 0.65f

            // 1. Wide luminous atmospheric aura rising from bottom edge
            val auraRadius = max(w * (0.28f + 0.34f * expand), 48f * density)
            val auraCenterY = h + 14f * density - (18f * density * expand)
            auraPaint.shader = RadialGradient(
                cx,
                auraCenterY,
                auraRadius,
                intArrayOf(
                    withAlpha(palette[1], (150 * overlayAlpha).toInt()),
                    withAlpha(palette[0], (95 * overlayAlpha).toInt()),
                    withAlpha(palette[2], (35 * overlayAlpha).toInt()),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.35f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.save()
            canvas.scale(1.25f, 0.52f, cx, auraCenterY)
            canvas.drawCircle(cx, auraCenterY, auraRadius, auraPaint)
            canvas.restore()

            // 2. Iridescent shimmering horizon ribbon along the bottom
            val ribbonHalfW = w * (0.16f + 0.32f * expand)
            val ribbonHeight = (5f + 5f * progress + 6f * burstProgress) * density
            val ribbonTop = baseY - ribbonHeight - 4f * density
            ribbonRect.set(cx - ribbonHalfW, ribbonTop, cx + ribbonHalfW, baseY - 2f * density)
            val shimmerShift = (shimmerPhase - 0.5f) * w * 0.85f
            val ribbonShader = LinearGradient(
                ribbonRect.left,
                0f,
                ribbonRect.right,
                0f,
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(palette[0], (215 * overlayAlpha).toInt()),
                    withAlpha(palette[2], (245 * overlayAlpha).toInt()),
                    withAlpha(palette[1], (235 * overlayAlpha).toInt()),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.24f, 0.5f, 0.76f, 1f),
                Shader.TileMode.CLAMP,
            )
            shimmerMatrix.setTranslate(shimmerShift * 0.35f, 0f)
            ribbonShader.setLocalMatrix(shimmerMatrix)
            ribbonPaint.shader = ribbonShader
            val ribbonCorner = ribbonRect.height() * 0.5f
            canvas.drawRoundRect(ribbonRect, ribbonCorner, ribbonCorner, ribbonPaint)

            // 3. Soft inner white-tinted bloom around the gesture handle
            val bloomRadius = (32f + 46f * expand) * density
            bloomPaint.shader = RadialGradient(
                cx,
                baseY - 6f * density,
                bloomRadius,
                intArrayOf(
                    withAlpha(Color.WHITE, (175 * overlayAlpha).toInt()),
                    withAlpha(palette[3], (110 * overlayAlpha).toInt()),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.save()
            canvas.scale(1.85f, 0.48f, cx, baseY - 6f * density)
            canvas.drawCircle(cx, baseY - 6f * density, bloomRadius, bloomPaint)
            canvas.restore()

            // 4. Crisp expanding luminous pill core over the navigation handle
            val pillHalfW = (52f + 44f * progress + 36f * burstProgress) * density
            val pillH = (4.2f + 1.4f * progress) * density
            val pillCy = h - 10f * density
            pillRect.set(cx - pillHalfW, pillCy - pillH * 0.5f, cx + pillHalfW, pillCy + pillH * 0.5f)
            pillPaint.shader = LinearGradient(
                pillRect.left,
                0f,
                pillRect.right,
                0f,
                intArrayOf(
                    withAlpha(palette[0], (220 * overlayAlpha).toInt()),
                    withAlpha(Color.WHITE, (250 * overlayAlpha).toInt()),
                    withAlpha(palette[2], (220 * overlayAlpha).toInt()),
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(pillRect, pillH * 0.5f, pillH * 0.5f, pillPaint)
        }

        private fun withAlpha(color: Int, alpha: Int): Int {
            return Color.argb(
                alpha.coerceIn(0, 255),
                Color.red(color),
                Color.green(color),
                Color.blue(color),
            )
        }
    }
}
