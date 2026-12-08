package fulguris.view

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import fulguris.R
import kotlin.math.abs
import kotlin.math.roundToInt

/** Moves the existing controls out of the page's measuring layout while fullscreen is active. */
class FullscreenToolbarController(
    private val toolbar: View,
    private val host: FrameLayout,
    private val button: ImageButton,
    private val outside: View,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    private val inlineParent = toolbar.parent as ViewGroup
    private val inlineParams = toolbar.layoutParams
    private val homeParent = host.parent as ViewGroup
    private val homeParams = host.layoutParams
    private val homeIndex = homeParent.indexOfChild(host)
    private val edge = host.resources.getDimensionPixelSize(R.dimen.fullscreen_button_margin)
    private var safeLeft = 0
    private var safeTop = 0
    private var safeRight = 0
    private var safeBottom = 0
    private var dragged = false

    var isActive = false
        private set
    var isExpanded = false
        private set

    init {
        button.setOnClickListener { onToggle() }
        outside.setOnClickListener { onDismiss() }
        installDrag()
        host.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> placeButton() }
    }

    /** Called before configuration rearranges the original toolbar and its tablet tab strip. */
    fun restoreInline() {
        close()
        if (toolbar.parent != inlineParent) {
            (toolbar.parent as ViewGroup).removeView(toolbar)
            inlineParent.addView(toolbar, 0, inlineParams)
        }
        isActive = false
        host.isVisible = false
        toolbar.isVisible = true
    }

    fun activate() {
        if (isActive) return
        (toolbar.parent as ViewGroup).removeView(toolbar)
        // Index 0 is the outside-tap target; the button always stays above the controls.
        host.addView(toolbar, 1, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP
        ))
        isActive = true
        host.isVisible = true
        close()
        updateToolbarPosition()
        host.post { placeButton() }
    }

    fun open() {
        if (!isActive) return
        isExpanded = true
        toolbar.isVisible = true
        outside.isVisible = true
        button.isSelected = true
    }

    fun close(): Boolean {
        val wasExpanded = isExpanded
        isExpanded = false
        outside.isVisible = false
        button.isSelected = false
        if (isActive) toolbar.isVisible = false
        return wasExpanded
    }

    /** HTML fullscreen lives above the activity root; keep the same controls reachable there. */
    fun moveHostTo(parent: FrameLayout?) {
        val target = parent ?: homeParent
        if (host.parent == target) return
        (host.parent as ViewGroup).removeView(host)
        if (parent != null) {
            parent.addView(host, FrameLayout.LayoutParams(-1, -1))
        } else {
            target.addView(host, homeIndex, homeParams)
        }
    }

    fun setSuppressed(suppressed: Boolean) {
        host.isVisible = isActive && !suppressed
    }

    fun applyInsets(insets: WindowInsetsCompat) {
        // Reserve cutouts for controls, even when the page itself uses the cutout area.
        // Ignore transient system bars: an edge swipe must not resize the page or move the button.
        val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        safeLeft = cutout.left
        safeTop = cutout.top
        safeRight = cutout.right
        safeBottom = cutout.bottom
        updateToolbarPosition()
        if (host.isLaidOut) placeButton()
    }

    private fun updateToolbarPosition() {
        if (!isActive) return
        val params = toolbar.layoutParams as FrameLayout.LayoutParams
        params.leftMargin = safeLeft
        params.rightMargin = safeRight
        params.topMargin = safeTop + edge * 2 + button.layoutParams.height
        toolbar.layoutParams = params
    }

    private fun placeButton() {
        if (host.width <= 0 || button.width <= 0) return
        val maxX = (host.width - safeRight - edge - button.width).coerceAtLeast(safeLeft + edge)
        val maxY = (host.height - safeBottom - edge - button.height).coerceAtLeast(safeTop + edge)
        val params = button.layoutParams as FrameLayout.LayoutParams
        val x = if (dragged) params.leftMargin else maxX
        val y = if (dragged) params.topMargin else safeTop + edge
        val nextX = x.coerceIn(safeLeft + edge, maxX)
        val nextY = y.coerceIn(safeTop + edge, maxY)
        if (params.leftMargin != nextX || params.topMargin != nextY) {
            params.leftMargin = nextX
            params.topMargin = nextY
            button.layoutParams = params
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installDrag() {
        val slop = ViewConfiguration.get(host.context).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moving = false
        button.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = (button.layoutParams as FrameLayout.LayoutParams).leftMargin
                    startY = (button.layoutParams as FrameLayout.LayoutParams).topMargin
                    moving = false
                    button.isPressed = true
                    host.parent.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > slop || abs(dy) > slop) moving = true
                    if (moving) {
                        dragged = true
                        val params = button.layoutParams as FrameLayout.LayoutParams
                        params.leftMargin = startX + dx.roundToInt()
                        params.topMargin = startY + dy.roundToInt()
                        button.layoutParams = params
                        placeButton()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    button.isPressed = false
                    host.parent.requestDisallowInterceptTouchEvent(false)
                    if (event.actionMasked == MotionEvent.ACTION_UP && !moving) button.performClick()
                }
            }
            true
        }
    }
}
