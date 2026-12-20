package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.util.AppCopy
import com.example.util.GifEffect
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SmartSelectAction {
    EDIT,
    PIN,
    COPY,
    SHARE,
    SAVE,
    WALLPAPER_HOME,
    WALLPAPER_LOCK,
    WALLPAPER_BOTH,
    GIF_ZOOM,
    GIF_PULSE,
    GIF_SHIMMER,
    GIF_SLIDE,
}

/**
 * Pure native View overlay that renders the glowing rounded Smart Select frame,
 * top "Set as wallpaper" & "Create GIF" pills, and bottom 5-action frosted toolbar
 * directly on top of the mobile screen without ever opening MainActivity.
 */
@SuppressLint("ViewConstructor")
class FloatingSmartSelectView(
    context: Context,
    private val copy: AppCopy,
    private val frozenBitmap: Bitmap? = null,
    private val onAction: (action: SmartSelectAction, cropRect: RectF) -> Unit,
    private val onDismiss: () -> Unit,
) : FrameLayout(context) {

    // Normalized crop coordinates (0..1)
    private var leftN = 0.10f
    private var topN = 0.22f
    private var rightN = 0.90f
    private var bottomN = 0.72f

    private var activeSubPopup: View? = null

    private val sizeBadge: TextView
    private val selectionCanvas: SelectionFrameCanvas

    private fun dp(v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    private fun dpInt(v: Float): Int = dp(v).roundToInt()

    init {
        isClickable = true
        isFocusable = true
        setBackgroundColor(Color.TRANSPARENT)

        // When EdgeScreenshotAccessibilityService captures a crisp frozen still frame,
        // display it directly underneath so Copy/Save crop instantaneously with zero popup.
        if (frozenBitmap != null) {
            addView(
                ImageView(context).apply {
                    setImageBitmap(frozenBitmap)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                },
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
            )
        }

        selectionCanvas = SelectionFrameCanvas(context)
        addView(selectionCanvas, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // Top controls stack (Close + size badge + "Set as wallpaper" / "Create GIF" pills)
        val topColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dpInt(14f), dpInt(44f), dpInt(14f), 0)
        }

        val headerRow = FrameLayout(context)
        val closeBtn = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(230, 234, 243, 255))
                setStroke(dpInt(1f).coerceAtLeast(1), Color.argb(220, 255, 255, 255))
            }
            elevation = dp(6f)
            setOnClickListener { onDismiss() }
        }
        closeBtn.addView(
            ImageView(context).apply { setImageDrawable(ToolbarIconDrawable(IconKind.CLOSE, Color.rgb(18, 35, 58))) },
            LayoutParams(dpInt(20f), dpInt(20f), Gravity.CENTER),
        )
        headerRow.addView(closeBtn, LayoutParams(dpInt(46f), dpInt(46f), Gravity.START or Gravity.CENTER_VERTICAL))

        sizeBadge = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            setPadding(dpInt(12f), dpInt(5f), dpInt(12f), dpInt(5f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99f)
                setColor(Color.argb(180, 14, 29, 51))
            }
        }
        headerRow.addView(sizeBadge, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        topColumn.addView(headerRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Top floating pills ("Set as wallpaper" + "Create GIF") matching Screenshot #4
        val topPillsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dpInt(12f), 0, 0)
        }
        topPillsRow.addView(
            buildTopPill(IconKind.WALLPAPER, copy.setAsWallpaper) { showWallpaperPopup() },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = dpInt(8f)
            },
        )
        topPillsRow.addView(
            buildTopPill(IconKind.GIF, copy.createGif) { showGifPopup() },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        topColumn.addView(topPillsRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        addView(topColumn, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP))

        // Helper hint above bottom toolbar
        val hintText = TextView(context).apply {
            text = copy.dragToSelect
            setTextColor(Color.argb(235, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(dpInt(14f), dpInt(5f), dpInt(14f), dpInt(5f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99f)
                setColor(Color.argb(120, 0, 0, 0))
            }
        }
        addView(
            hintText,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = dpInt(98f)
            },
        )

        // Bottom Frosted 5-Action Pill Toolbar (matching Screenshots #2 & #4)
        val toolbar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dpInt(10f), dpInt(8f), dpInt(10f), dpInt(8f))
            elevation = dp(12f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99f)
                setColor(Color.argb(222, 230, 238, 247))
                setStroke(dpInt(1.2f).coerceAtLeast(1), Color.argb(225, 255, 255, 255))
            }
        }

        val actions = listOf(
            IconKind.EDIT to SmartSelectAction.EDIT,
            IconKind.PIN to SmartSelectAction.PIN,
            IconKind.COPY to SmartSelectAction.COPY,
            IconKind.SHARE to SmartSelectAction.SHARE,
            IconKind.SAVE to SmartSelectAction.SAVE,
        )
        actions.forEachIndexed { idx, (kind, action) ->
            val circle = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(242, 255, 255, 255))
                }
                setOnClickListener {
                    dismissSubPopup()
                    onAction(action, currentCropRect())
                }
            }
            circle.addView(
                ImageView(context).apply { setImageDrawable(ToolbarIconDrawable(kind, Color.rgb(20, 36, 59))) },
                LayoutParams(dpInt(21f), dpInt(21f), Gravity.CENTER),
            )
            val lp = LinearLayout.LayoutParams(dpInt(48f), dpInt(48f)).apply {
                if (idx < actions.lastIndex) rightMargin = dpInt(8f)
            }
            toolbar.addView(circle, lp)
        }

        addView(
            toolbar,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = dpInt(28f)
            },
        )

        post { updateSizeBadge() }
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
            if (activeSubPopup != null) {
                dismissSubPopup()
            } else {
                onDismiss()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    fun currentCropRect(): RectF = RectF(leftN, topN, rightN, bottomN)

    fun setCropRect(rect: RectF) {
        leftN = rect.left.coerceIn(0.03f, 0.80f)
        topN = rect.top.coerceIn(0.08f, 0.78f)
        rightN = rect.right.coerceIn(leftN + 0.16f, 0.97f)
        bottomN = rect.bottom.coerceIn(topN + 0.16f, 0.88f)
        selectionCanvas.invalidate()
        updateSizeBadge()
    }

    /**
     * Converts the selection frame coordinates into exact normalized coordinates relative
     * to the physical screen dimensions so cropped pixels match the real text and colors
     * inside the glowing frame even on devices with status bars or display cutouts.
     */
    fun getScreenCropRect(screenWidth: Int, screenHeight: Int): RectF {
        val sw = screenWidth.toFloat().coerceAtLeast(1f)
        val sh = screenHeight.toFloat().coerceAtLeast(1f)
        val vw = selectionCanvas.width.toFloat().takeIf { it > 1f } ?: sw
        val vh = selectionCanvas.height.toFloat().takeIf { it > 1f } ?: sh
        val loc = IntArray(2)
        selectionCanvas.getLocationOnScreen(loc)
        val lPx = loc[0] + leftN * vw
        val tPx = loc[1] + topN * vh
        val rPx = loc[0] + rightN * vw
        val bPx = loc[1] + bottomN * vh
        return RectF(
            (lPx / sw).coerceIn(0f, 0.94f),
            (tPx / sh).coerceIn(0f, 0.94f),
            (rPx / sw).coerceIn(0.06f, 1f),
            (bPx / sh).coerceIn(0.06f, 1f),
        )
    }

    private fun updateSizeBadge() {
        val vw = selectionCanvas.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val vh = selectionCanvas.height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val w = ((rightN - leftN) * vw).roundToInt().coerceAtLeast(1)
        val h = ((bottomN - topN) * vh).roundToInt().coerceAtLeast(1)
        sizeBadge.text = "$w × $h"
    }

    private fun buildTopPill(icon: IconKind, label: String, onClick: () -> Unit): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpInt(14f), dpInt(10f), dpInt(16f), dpInt(10f))
            elevation = dp(8f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99f)
                setColor(Color.argb(232, 234, 243, 255))
                setStroke(dpInt(1f).coerceAtLeast(1), Color.argb(225, 255, 255, 255))
            }
            setOnClickListener { onClick() }
            addView(
                ImageView(context).apply { setImageDrawable(ToolbarIconDrawable(icon, Color.rgb(20, 36, 59))) },
                LinearLayout.LayoutParams(dpInt(18f), dpInt(18f)).apply { rightMargin = dpInt(7f) },
            )
            addView(TextView(context).apply {
                text = label
                setTextColor(Color.rgb(20, 36, 59))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            })
        }
    }

    private fun dismissSubPopup() {
        activeSubPopup?.let { removeView(it) }
        activeSubPopup = null
    }

    private fun showWallpaperPopup() {
        dismissSubPopup()
        val card = buildFloatingOptionCard(
            title = copy.setAsWallpaper,
            options = listOf(
                copy.wallpaperHome to SmartSelectAction.WALLPAPER_HOME,
                copy.wallpaperLock to SmartSelectAction.WALLPAPER_LOCK,
                copy.wallpaperBoth to SmartSelectAction.WALLPAPER_BOTH,
            ),
        )
        activeSubPopup = card
        addView(card, LayoutParams(dpInt(240f), LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun showGifPopup() {
        dismissSubPopup()
        val card = buildFloatingOptionCard(
            title = copy.gifStudioTitle,
            options = listOf(
                copy.gifEffectZoom to SmartSelectAction.GIF_ZOOM,
                copy.gifEffectPulse to SmartSelectAction.GIF_PULSE,
                copy.gifEffectShimmer to SmartSelectAction.GIF_SHIMMER,
                copy.gifEffectSlide to SmartSelectAction.GIF_SLIDE,
            ),
        )
        activeSubPopup = card
        addView(card, LayoutParams(dpInt(240f), LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    fun showInstantCaptureSetupCard(
        onOpenSettings: () -> Unit,
        onCaptureOnce: () -> Unit,
    ) {
        dismissSubPopup()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpInt(18f), dpInt(16f), dpInt(18f), dpInt(14f))
            elevation = dp(18f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(26f)
                setColor(Color.argb(248, 245, 249, 255))
                setStroke(dpInt(1.2f).coerceAtLeast(1), Color.WHITE)
            }
        }
        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dpInt(6f))
        }
        titleRow.addView(
            TextView(context).apply {
                text = copy.instantCaptureTitle
                setTextColor(Color.rgb(16, 30, 50))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        titleRow.addView(
            ImageView(context).apply {
                setImageDrawable(ToolbarIconDrawable(IconKind.CLOSE, Color.rgb(60, 80, 108)))
                setPadding(dpInt(6f), dpInt(6f), dpInt(6f), dpInt(6f))
                setOnClickListener { dismissSubPopup() }
            },
            LinearLayout.LayoutParams(dpInt(36f), dpInt(36f)),
        )
        box.addView(titleRow)

        box.addView(
            TextView(context).apply {
                text = copy.instantCaptureSetupHint
                setTextColor(Color.rgb(62, 82, 109))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setLineSpacing(dp(2f), 1f)
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dpInt(12f)
            },
        )

        val primaryBtn = TextView(context).apply {
            text = copy.openSettingsBtn
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dpInt(14f), dpInt(12f), dpInt(14f), dpInt(12f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14f)
                setColor(Color.rgb(10, 132, 255))
            }
            setOnClickListener {
                dismissSubPopup()
                onOpenSettings()
            }
        }
        box.addView(primaryBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val secondaryBtn = TextView(context).apply {
            text = copy.captureOnceBtn
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(16, 62, 118))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dpInt(12f), dpInt(11f), dpInt(12f), dpInt(11f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14f)
                setColor(Color.argb(28, 10, 132, 255))
            }
            setOnClickListener {
                dismissSubPopup()
                onCaptureOnce()
            }
        }
        box.addView(
            secondaryBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpInt(8f)
            },
        )

        activeSubPopup = box
        addView(box, LayoutParams(dpInt(290f), LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun buildFloatingOptionCard(
        title: String,
        options: List<Pair<String, SmartSelectAction>>,
    ): View {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpInt(16f), dpInt(14f), dpInt(16f), dpInt(12f))
            elevation = dp(16f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24f)
                setColor(Color.argb(245, 245, 249, 255))
                setStroke(dpInt(1.2f).coerceAtLeast(1), Color.WHITE)
            }
        }
        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dpInt(8f))
        }
        titleRow.addView(
            TextView(context).apply {
                text = title
                setTextColor(Color.rgb(16, 30, 50))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        titleRow.addView(
            ImageView(context).apply {
                setImageDrawable(ToolbarIconDrawable(IconKind.CLOSE, Color.rgb(60, 80, 108)))
                setPadding(dpInt(6f), dpInt(6f), dpInt(6f), dpInt(6f))
                setOnClickListener { dismissSubPopup() }
            },
            LinearLayout.LayoutParams(dpInt(32f), dpInt(32f)),
        )
        box.addView(titleRow)

        options.forEach { (label, act) ->
            val btn = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(dpInt(12f), dpInt(11f), dpInt(12f), dpInt(11f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14f)
                    setColor(Color.rgb(13, 128, 242))
                }
                setOnClickListener {
                    dismissSubPopup()
                    onAction(act, currentCropRect())
                }
            }
            box.addView(
                btn,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dpInt(7f)
                },
            )
        }
        return box
    }

    private enum class DragMode { NONE, MOVE, TL, TR, BL, BR }

    private inner class SelectionFrameCanvas(context: Context) : View(context) {
        private val veilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(92, 0, 0, 0)
            style = Paint.Style.FILL
        }
        private val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(235, 255, 255, 255)
        }
        private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val rect = RectF()
        private val bracketPath = Path()

        private var dragMode = DragMode.NONE
        private var lastX = 0f
        private var lastY = 0f

        init {
            setBackgroundColor(Color.TRANSPARENT)
            // Software layer + DST_OUT cutout eliminates the HWUI EVEN_ODD black-box glitch
            // on translucent TYPE_APPLICATION_OVERLAY windows across all GPUs/Android versions.
            setLayerType(LAYER_TYPE_SOFTWARE, null)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat().coerceAtLeast(1f)
            val h = height.toFloat().coerceAtLeast(1f)
            val l = leftN * w
            val t = topN * h
            val r = rightN * w
            val b = bottomN * h
            val cr = dp(26f)
            rect.set(l, t, r, b)

            // Dim ONLY outside the selection frame; interior stays 100% transparent so the
            // real mobile screen text, icons, and colors show cleanly underneath.
            val layer = canvas.saveLayer(0f, 0f, w, h, null)
            canvas.drawRect(0f, 0f, w, h, veilPaint)
            canvas.drawRoundRect(rect, cr, cr, cutoutPaint)
            canvas.restoreToCount(layer)

            // Outer glowing blue -> cyan -> emerald halo
            glowPaint.strokeWidth = dp(7f)
            glowPaint.shader = LinearGradient(
                l, t, r, b,
                intArrayOf(
                    Color.argb(175, 13, 142, 255),
                    Color.argb(175, 0, 198, 224),
                    Color.argb(175, 16, 216, 166),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(rect, cr, cr, glowPaint)

            // Crisp white hairline
            borderPaint.strokeWidth = dp(1.5f)
            canvas.drawRoundRect(rect, cr, cr, borderPaint)

            // Curved glowing corner brackets
            val arm = dp(32f)
            bracketPaint.strokeWidth = dp(6f)
            drawBracket(canvas, l, t, 1f, 1f, arm, cr, Color.rgb(10, 149, 255))
            drawBracket(canvas, r, t, -1f, 1f, arm, cr, Color.rgb(0, 184, 184))
            drawBracket(canvas, l, b, 1f, -1f, arm, cr, Color.rgb(0, 153, 245))
            drawBracket(canvas, r, b, -1f, -1f, arm, cr, Color.rgb(16, 216, 155))
        }

        private fun drawBracket(canvas: Canvas, x: Float, y: Float, dx: Float, dy: Float, arm: Float, cr: Float, color: Int) {
            bracketPaint.color = color
            bracketPath.reset()
            bracketPath.moveTo(x, y + dy * arm)
            bracketPath.lineTo(x, y + dy * cr)
            bracketPath.quadTo(x, y, x + dx * cr, y)
            bracketPath.lineTo(x + dx * arm, y)
            canvas.drawPath(bracketPath, bracketPaint)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val w = width.toFloat().coerceAtLeast(1f)
            val h = height.toFloat().coerceAtLeast(1f)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dismissSubPopup()
                    val nx = event.x / w
                    val ny = event.y / h
                    val tol = 0.085f
                    dragMode = when {
                        abs(nx - leftN) < tol && abs(ny - topN) < tol -> DragMode.TL
                        abs(nx - rightN) < tol && abs(ny - topN) < tol -> DragMode.TR
                        abs(nx - leftN) < tol && abs(ny - bottomN) < tol -> DragMode.BL
                        abs(nx - rightN) < tol && abs(ny - bottomN) < tol -> DragMode.BR
                        nx in leftN..rightN && ny in topN..bottomN -> DragMode.MOVE
                        else -> DragMode.NONE
                    }
                    lastX = event.x
                    lastY = event.y
                    return dragMode != DragMode.NONE
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.x - lastX) / w
                    val dy = (event.y - lastY) / h
                    lastX = event.x
                    lastY = event.y
                    val minSize = 0.16f
                    when (dragMode) {
                        DragMode.TL -> {
                            leftN = (leftN + dx).coerceIn(0.03f, rightN - minSize)
                            topN = (topN + dy).coerceIn(0.11f, bottomN - minSize)
                        }
                        DragMode.TR -> {
                            rightN = (rightN + dx).coerceIn(leftN + minSize, 0.97f)
                            topN = (topN + dy).coerceIn(0.11f, bottomN - minSize)
                        }
                        DragMode.BL -> {
                            leftN = (leftN + dx).coerceIn(0.03f, rightN - minSize)
                            bottomN = (bottomN + dy).coerceIn(topN + minSize, 0.87f)
                        }
                        DragMode.BR -> {
                            rightN = (rightN + dx).coerceIn(leftN + minSize, 0.97f)
                            bottomN = (bottomN + dy).coerceIn(topN + minSize, 0.87f)
                        }
                        DragMode.MOVE -> {
                            val rw = rightN - leftN
                            val rh = bottomN - topN
                            val nl = (leftN + dx).coerceIn(0.03f, 0.97f - rw)
                            val nt = (topN + dy).coerceIn(0.11f, 0.87f - rh)
                            leftN = nl
                            topN = nt
                            rightN = nl + rw
                            bottomN = nt + rh
                        }
                        DragMode.NONE -> return false
                    }
                    invalidate()
                    updateSizeBadge()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragMode = DragMode.NONE
                    return true
                }
                else -> return false
            }
        }
    }

    private enum class IconKind { CLOSE, WALLPAPER, GIF, EDIT, PIN, COPY, SHARE, SAVE }

    private class ToolbarIconDrawable(
        private val kind: IconKind,
        color: Int,
    ) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            paint.strokeWidth = (w * 0.10f).coerceAtLeast(2.2f)
            when (kind) {
                IconKind.CLOSE -> {
                    canvas.drawLine(w * 0.22f, h * 0.22f, w * 0.78f, h * 0.78f, paint)
                    canvas.drawLine(w * 0.78f, h * 0.22f, w * 0.22f, h * 0.78f, paint)
                }
                IconKind.WALLPAPER -> {
                    canvas.drawRoundRect(w * 0.14f, h * 0.18f, w * 0.86f, h * 0.82f, w * 0.12f, w * 0.12f, paint)
                    val p = Path().apply {
                        moveTo(w * 0.22f, h * 0.70f)
                        lineTo(w * 0.44f, h * 0.48f)
                        lineTo(w * 0.60f, h * 0.62f)
                        lineTo(w * 0.74f, h * 0.44f)
                        lineTo(w * 0.82f, h * 0.70f)
                    }
                    canvas.drawPath(p, paint)
                }
                IconKind.GIF -> {
                    canvas.drawRoundRect(w * 0.12f, h * 0.22f, w * 0.88f, h * 0.78f, w * 0.12f, w * 0.12f, paint)
                    paint.style = Paint.Style.FILL
                    paint.textAlign = Paint.Align.CENTER
                    paint.textSize = w * 0.34f
                    paint.typeface = Typeface.DEFAULT_BOLD
                    canvas.drawText("GIF", w * 0.5f, h * 0.62f, paint)
                    paint.style = Paint.Style.STROKE
                }
                IconKind.EDIT -> {
                    val p = Path().apply {
                        moveTo(w * 0.20f, h * 0.80f)
                        lineTo(w * 0.28f, h * 0.56f)
                        lineTo(w * 0.68f, h * 0.16f)
                        lineTo(w * 0.84f, h * 0.32f)
                        lineTo(w * 0.44f, h * 0.72f)
                        close()
                    }
                    canvas.drawPath(p, paint)
                }
                IconKind.PIN -> {
                    val p = Path().apply {
                        moveTo(w * 0.34f, h * 0.22f)
                        lineTo(w * 0.66f, h * 0.22f)
                        lineTo(w * 0.60f, h * 0.48f)
                        lineTo(w * 0.76f, h * 0.58f)
                        lineTo(w * 0.24f, h * 0.58f)
                        lineTo(w * 0.40f, h * 0.48f)
                        close()
                    }
                    canvas.drawPath(p, paint)
                    canvas.drawLine(w * 0.50f, h * 0.58f, w * 0.50f, h * 0.86f, paint)
                }
                IconKind.COPY -> {
                    canvas.drawRoundRect(w * 0.32f, h * 0.16f, w * 0.82f, h * 0.70f, w * 0.10f, w * 0.10f, paint)
                    canvas.drawRoundRect(w * 0.18f, h * 0.30f, w * 0.68f, h * 0.84f, w * 0.10f, w * 0.10f, paint)
                }
                IconKind.SHARE -> {
                    canvas.drawLine(w * 0.68f, h * 0.26f, w * 0.30f, h * 0.50f, paint)
                    canvas.drawLine(w * 0.30f, h * 0.50f, w * 0.68f, h * 0.74f, paint)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(w * 0.70f, h * 0.24f, w * 0.11f, paint)
                    canvas.drawCircle(w * 0.28f, h * 0.50f, w * 0.11f, paint)
                    canvas.drawCircle(w * 0.70f, h * 0.76f, w * 0.11f, paint)
                    paint.style = Paint.Style.STROKE
                }
                IconKind.SAVE -> {
                    canvas.drawLine(w * 0.50f, h * 0.18f, w * 0.50f, h * 0.66f, paint)
                    val arrow = Path().apply {
                        moveTo(w * 0.32f, h * 0.48f)
                        lineTo(w * 0.50f, h * 0.66f)
                        lineTo(w * 0.68f, h * 0.48f)
                    }
                    canvas.drawPath(arrow, paint)
                    val tray = Path().apply {
                        moveTo(w * 0.20f, h * 0.68f)
                        lineTo(w * 0.20f, h * 0.82f)
                        lineTo(w * 0.80f, h * 0.82f)
                        lineTo(w * 0.80f, h * 0.68f)
                    }
                    canvas.drawPath(tray, paint)
                }
            }
        }

        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}

fun SmartSelectAction.toGifEffectOrNull(): GifEffect? = when (this) {
    SmartSelectAction.GIF_ZOOM -> GifEffect.ZOOM
    SmartSelectAction.GIF_PULSE -> GifEffect.PULSE
    SmartSelectAction.GIF_SHIMMER -> GifEffect.SHIMMER
    SmartSelectAction.GIF_SLIDE -> GifEffect.SLIDE
    else -> null
}
