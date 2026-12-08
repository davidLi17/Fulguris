package fulguris.view

import android.view.View
import android.view.ViewGroup

/** Reparent synchronously: disappearing animations otherwise retain View.parent after removeView. */
internal fun View.moveImmediatelyTo(target: ViewGroup, index: Int = -1, params: ViewGroup.LayoutParams = layoutParams) {
    val source = parent as? ViewGroup
    val desiredIndex = if (index < 0) target.childCount - if (source === target) 1 else 0 else index
    if (source === target && target.indexOfChild(this) == desiredIndex) {
        layoutParams = params
        return
    }
    val transition = source?.layoutTransition
    try {
        // Setting null cancels running LayoutTransition animators before the removal starts.
        source?.layoutTransition = null
        clearAnimation()
        source?.endViewTransition(this)
        source?.removeView(this)
        source?.endViewTransition(this)
        target.addView(this, desiredIndex.coerceIn(0, target.childCount), params)
    } finally {
        source?.layoutTransition = transition
    }
}

/** Same-parent rearrangement used by configuration refresh, avoiding needless remove/add calls. */
internal fun View.reorderImmediately(index: Int = -1) {
    (parent as? ViewGroup)?.let { moveImmediatelyTo(it, index) }
}
