package com.zeno.assistant.app

import android.app.Dialog
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.zeno.assistant.R

/** Plain, full-screen obsidian reply surface; no model or network is implied. */
object ReplySheet {
    fun show(context: Context, fonts: Fonts, reply: String) {
        val dialog = Dialog(context, android.R.style.Theme_Material_NoActionBar)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0E0F11.toInt())
            val padding = dp(context, 24)
            setPadding(padding, padding, padding, padding)
        }
        val close = Button(context).apply {
            text = context.getString(R.string.close_reply)
            contentDescription = context.getString(R.string.close_reply)
            typeface = fonts.label
            setTextColor(0xFFF1EEE6.toInt())
            setBackgroundColor(0xFF17191C.toInt())
            minHeight = dp(context, 48)
            setOnClickListener { dialog.dismiss() }
        }
        val scroll = ScrollView(context).apply { isFillViewport = true }
        val text = TextView(context).apply {
            this.text = reply
            typeface = fonts.word
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTextColor(0xFFF1EEE6.toInt())
            setPadding(0, dp(context, 18), 0, dp(context, 18))
            isFocusable = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            contentDescription = "${context.getString(R.string.full_reply)}. $reply"
        }
        scroll.addView(text, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(close, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, 48)))
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        dialog.setContentView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.window?.setBackgroundDrawable(ColorDrawable(0xFF0E0F11.toInt()))
        dialog.setTitle(R.string.full_reply)
        dialog.show()
        text.requestFocus(); text.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED)
    }

    private fun dp(context: Context, value: Int): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()
}
