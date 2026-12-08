package fulguris.browser

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.graphics.drawable.DrawableCompat
import fulguris.R

/** Familiar, fixed-position shortcuts; the existing page menu keeps advanced actions available. */
class ViaMenuPopupWindow(
    private val context: Context,
    private val onAction: (Int) -> Unit,
    private val onPageTools: () -> Unit,
    private val onFullscreen: () -> Unit
) : PopupWindow(context) {
    init {
        isFocusable = true
        isOutsideTouchable = true
        elevation = dp(12).toFloat()
        setBackgroundDrawable(ColorDrawable())
        inputMethodMode = INPUT_METHOD_NOT_NEEDED
    }

    fun show(anchor: View, fullscreen: Boolean, dark: Boolean, desktop: Boolean, incognito: Boolean) {
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundResource(R.drawable.popup_menu_background)
        }
        fun row() = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            panel.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        fun add(row: LinearLayout, label: Int, icon: Int, active: Boolean = false, action: () -> Unit) {
            val color = TypedValue().let {
                context.theme.resolveAttribute(if (active) R.attr.colorPrimary else R.attr.colorOnSurface, it, true)
                it.data
            }
            val item = AppCompatTextView(context).apply {
                text = context.getString(label)
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(color)
                isFocusable = true
                isClickable = true
                isSelected = active
                contentDescription = text
                val background = TypedValue()
                context.theme.resolveAttribute(android.R.attr.selectableItemBackground, background, true)
                setBackgroundResource(background.resourceId)
                compoundDrawablePadding = dp(8)
                AppCompatResources.getDrawable(context, icon)?.mutate()?.let { drawable ->
                    DrawableCompat.setTint(drawable, color)
                    drawable.setBounds(0, 0, dp(26), dp(26))
                    setCompoundDrawables(null, drawable, null, null)
                }
                setOnClickListener { dismiss(); action() }
            }
            row.addView(item, LinearLayout.LayoutParams(0, dp(84), 1f))
        }
        val first = row()
        add(first, R.string.personal_night_mode, R.drawable.ic_dark_mode, dark) { onAction(R.id.action_toggle_dark_mode) }
        add(first, R.string.action_bookmarks, R.drawable.ic_bookmark_border) { onAction(R.id.action_bookmarks) }
        add(first, R.string.action_history, R.drawable.ic_history) { onAction(R.id.action_history) }
        add(first, R.string.action_downloads, R.drawable.ic_download_outline) { onAction(R.id.action_downloads) }
        add(first, if (incognito) R.string.personal_exit_incognito else R.string.action_incognito,
            R.drawable.ic_incognito, incognito) { onAction(if (incognito) R.id.action_exit else R.id.action_incognito) }
        val second = row()
        add(second, R.string.action_share, R.drawable.ic_share) { onAction(R.id.action_share) }
        add(second, R.string.action_add_bookmark, R.drawable.ic_bookmark_add) { onAction(R.id.action_add_bookmark) }
        add(second, R.string.personal_desktop_mode, R.drawable.ic_desktop, desktop) { onAction(R.id.action_toggle_desktop_mode) }
        add(second, R.string.personal_page_tools, R.drawable.ic_page_tools) { onPageTools() }
        add(second, R.string.settings, R.drawable.ic_settings_outline) { onAction(R.id.action_settings) }
        val footer = row()
        add(footer, if (fullscreen) R.string.personal_exit_fullscreen else R.string.pref_title_hide_tool_bar,
            R.drawable.ic_fullscreen, fullscreen) { onFullscreen() }
        contentView = ScrollView(context).apply { addView(panel) }
        width = minOf(context.resources.displayMetrics.widthPixels - dp(16), dp(520))
        height = ViewGroup.LayoutParams.WRAP_CONTENT
        showAsDropDown(anchor, 0, dp(4), Gravity.END)
    }

    private fun dp(value: Int) = (value * context.resources.displayMetrics.density + 0.5f).toInt()
}
