package com.clock.android

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.graphics.ColorUtils

/** Tiny programmatic UI toolkit (no XML layouts, no UI library) to keep the APK small. */

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.attrColor(attr: Int): Int {
    val a = obtainStyledAttributes(intArrayOf(attr))
    val c = a.getColor(0, Color.GRAY)
    a.recycle()
    return c
}

val Context.cText: Int get() = attrColor(android.R.attr.textColorPrimary)
val Context.cSubtext: Int get() = attrColor(android.R.attr.textColorSecondary)
val Context.cAccent: Int get() = attrColor(android.R.attr.colorAccent)
val Context.cBg: Int get() = attrColor(android.R.attr.colorBackground)
val Context.cSurface: Int get() = ColorUtils.blendARGB(cBg, cText, 0.08f)
val Context.cSurfaceHigh: Int get() = ColorUtils.blendARGB(cBg, cText, 0.15f)
const val C_ERROR = 0xFFE5534B.toInt()
const val C_OK = 0xFF3FB950.toInt()

fun onColor(bg: Int): Int = if (ColorUtils.calculateLuminance(bg) > 0.5) Color.BLACK else Color.WHITE

fun Context.rounded(color: Int, radiusDp: Int): GradientDrawable =
    GradientDrawable().apply { setColor(color); cornerRadius = dp(radiusDp).toFloat() }

fun lp(w: Int = MATCH, h: Int = WRAP, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
    LinearLayout.LayoutParams(w, h, weight).apply { setMargins(l, t, r, b) }

fun Context.vbox(padding: Int = 0, init: LinearLayout.() -> Unit = {}): LinearLayout =
    LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(padding, padding, padding, padding); init() }

fun Context.hbox(padding: Int = 0, init: LinearLayout.() -> Unit = {}): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(padding, padding, padding, padding); init()
    }

fun LinearLayout.add(v: View, params: LinearLayout.LayoutParams = lp()): LinearLayout { addView(v, params); return this }

fun Context.label(
    text: CharSequence, sp: Float = 16f, color: Int = cText, bold: Boolean = false, light: Boolean = false,
): TextView = TextView(this).apply {
    this.text = text
    textSize = sp
    setTextColor(color)
    if (bold) typeface = Typeface.DEFAULT_BOLD
    if (light) typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
}

fun Context.space(h: Int): View = View(this).apply { layoutParams = lp(MATCH, dp(h)) }

fun Context.card(init: LinearLayout.() -> Unit): LinearLayout =
    vbox(dp(16)) { background = rounded(cSurface, 24); init() }

val cardParams: (Context) -> LinearLayout.LayoutParams = { c -> lp(MATCH, WRAP, 0f, c.dp(16), c.dp(6), c.dp(16), c.dp(6)) }

fun Context.button(text: String, filled: Boolean = true, onClick: () -> Unit): TextView {
    val bg = if (filled) cAccent else cSurfaceHigh
    val fg = if (filled) onColor(cAccent) else cText
    return TextView(this).apply {
        this.text = text
        setTextColor(fg)
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minHeight = dp(48)
        setPadding(dp(20), 0, dp(20), 0)
        background = RippleDrawable(ColorStateList.valueOf(0x33808080), rounded(bg, 24), null)
        isClickable = true
        setOnClickListener { onClick() }
    }
}

fun Context.iconButton(res: Int, description: String, tint: Int = cText, onClick: () -> Unit): ImageView =
    ImageView(this).apply {
        setImageResource(res)
        imageTintList = ColorStateList.valueOf(tint)
        contentDescription = description
        setPadding(dp(12), dp(12), dp(12), dp(12))
        background = RippleDrawable(ColorStateList.valueOf(0x33808080), null, rounded(Color.WHITE, 24))
        isClickable = true
        setOnClickListener { onClick() }
    }

/** Selectable pill (weekday chips, presets). */
fun Context.chip(text: String, selected: Boolean, onClick: () -> Unit): TextView = TextView(this).apply {
    this.text = text
    textSize = 14f
    gravity = Gravity.CENTER
    minHeight = dp(40)
    setPadding(dp(14), 0, dp(14), 0)
    setTextColor(if (selected) onColor(cAccent) else cText)
    background = RippleDrawable(ColorStateList.valueOf(0x33808080), rounded(if (selected) cAccent else cSurfaceHigh, 20), null)
    isClickable = true
    setOnClickListener { onClick() }
}

fun Context.scroll(content: View): ScrollView = ScrollView(this).apply {
    isFillViewport = true
    addView(content, ViewGroup.LayoutParams(MATCH, WRAP))
}

/** A settings-style row: title + optional subtitle on the left, [trailing] on the right. */
fun Context.row(title: String, subtitle: String? = null, trailing: View? = null, onClick: (() -> Unit)? = null): LinearLayout =
    hbox(dp(16)) {
        minimumHeight = dp(56)
        val texts = vbox { add(label(title, 16f)); if (subtitle != null) add(label(subtitle, 13f, cSubtext)) }
        add(texts, lp(0, WRAP, 1f))
        if (trailing != null) add(trailing, lp(WRAP, WRAP))
        if (onClick != null) {
            isClickable = true
            background = RippleDrawable(ColorStateList.valueOf(0x22808080), null, ColorDrawableMask())
            setOnClickListener { onClick() }
        }
    }

private fun ColorDrawableMask() = android.graphics.drawable.ColorDrawable(Color.WHITE)

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

fun Context.choose(title: String, items: List<String>, selected: Int, onPick: (Int) -> Unit) {
    AlertDialog.Builder(this).setTitle(title)
        .setSingleChoiceItems(items.toTypedArray(), selected) { d, which -> onPick(which); d.dismiss() }
        .setNegativeButton("Cancel", null).show()
}

fun Context.confirm(title: String, message: String, positive: String, onYes: () -> Unit) {
    AlertDialog.Builder(this).setTitle(title).setMessage(message)
        .setPositiveButton(positive) { _, _ -> onYes() }
        .setNegativeButton("Cancel", null).show()
}

fun Context.input(hint: String, text: String = ""): EditText = EditText(this).apply {
    this.hint = hint
    setText(text)
    setTextColor(cText)
    setHintTextColor(cSubtext)
}

fun fab(ctx: Context, text: String, onClick: () -> Unit): TextView = ctx.button(text, true, onClick).apply {
    elevation = ctx.dp(6).toFloat()
}

fun fabParams(ctx: Context) = FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END)
    .apply { setMargins(0, 0, ctx.dp(16), ctx.dp(16)) }
