package com.clock.android

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Shows a sentence and an input. [onSolved] fires only when every word matches (capitalization and
 * punctuation are ignored). A wrong attempt highlights the wrong words; the alarm keeps ringing.
 */
class TextChallengeView(ctx: Context, private val sentence: String, private val onSolved: () -> Unit) : LinearLayout(ctx) {
    private val sentenceView = ctx.label(sentence, 22f).apply { gravity = Gravity.CENTER }
    private val problems = ctx.vbox()
    private val input = EditText(ctx).apply {
        hint = "Type the sentence here"
        setTextColor(ctx.cText)
        setHintTextColor(ctx.cSubtext)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions = EditorInfo.IME_ACTION_DONE
        setSingleLine()
    }

    init {
        orientation = VERTICAL
        addView(ctx.label("Type this sentence to stop the alarm", 14f, ctx.cSubtext, bold = true).apply { gravity = Gravity.CENTER }, lp())
        addView(ctx.label("Capital letters and punctuation do not matter", 12f, ctx.cSubtext).apply { gravity = Gravity.CENTER }, lp())
        addView(ctx.vbox(ctx.dp(16)) {
            background = ctx.rounded(ctx.cSurfaceHigh, 16)
            add(sentenceView)
        }, lp(MATCH, WRAP, 0f, 0, ctx.dp(12), 0, ctx.dp(8)))
        addView(input, lp())
        addView(problems, lp(MATCH, WRAP, 0f, 0, ctx.dp(8), 0, 0))
        addView(ctx.button("Check") { check() }, lp(MATCH, WRAP, 0f, 0, ctx.dp(12), 0, 0))
        input.setOnEditorActionListener { _, id, _ -> if (id == EditorInfo.IME_ACTION_DONE) { check(); true } else false }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { clearResult() }
        })
    }

    private fun clearResult() {
        sentenceView.text = sentence
        problems.removeAllViews()
    }

    private fun check() {
        val result = TextChallenge.check(sentence, input.text.toString())
        if (result.passed) { onSolved(); return }
        val sb = SpannableStringBuilder()
        for (w in result.words) {
            val start = sb.length
            sb.append(w.expected)
            val color = if (w.status == WordStatus.CORRECT) C_OK else C_ERROR
            sb.setSpan(ForegroundColorSpan(color), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (w.status != WordStatus.CORRECT) {
                sb.setSpan(UnderlineSpan(), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            sb.append(' ')
        }
        sentenceView.text = sb
        problems.removeAllViews()
        val n = result.problemCount
        problems.addView(context.label(if (n == 1) "1 word needs fixing:" else "$n words need fixing:", 14f, C_ERROR, bold = true).apply {
            contentDescription = text
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        })
        for (w in result.words) {
            when (w.status) {
                WordStatus.WRONG -> problems.addView(context.label("• You typed \"${w.typed}\" but the word is \"${TextChallenge.normalize(w.expected)}\"", 14f))
                WordStatus.MISSING -> problems.addView(context.label("• Missing word: \"${TextChallenge.normalize(w.expected)}\"", 14f))
                else -> {}
            }
        }
        for (e in result.extraWords) problems.addView(context.label("• Extra word: \"$e\"", 14f))
    }
}

/** Drag the knob across to dismiss (normal alarms only). */
class SwipeToDismissView(ctx: Context, private val onDismiss: () -> Unit) : FrameLayout(ctx) {
    private val knob = ctx.label("»", 24f, onColor(ctx.cAccent), bold = true).apply {
        gravity = Gravity.CENTER
        background = ctx.rounded(ctx.cAccent, 28)
    }
    private var startX = 0f

    init {
        background = ctx.rounded(ctx.cSurfaceHigh, 32)
        minimumHeight = ctx.dp(64)
        addView(ctx.label("Swipe to dismiss", 16f, ctx.cSubtext).apply { gravity = Gravity.CENTER }, LayoutParams(MATCH, MATCH))
        addView(knob, LayoutParams(ctx.dp(56), ctx.dp(56), Gravity.CENTER_VERTICAL).apply { marginStart = ctx.dp(4) })
        contentDescription = "Swipe to dismiss the alarm"
        setOnTouchListener { _, e ->
            val max = (width - knob.width - context.dp(8)).toFloat()
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startX = e.rawX; parent?.requestDisallowInterceptTouchEvent(true); true }
                MotionEvent.ACTION_MOVE -> { knob.translationX = (e.rawX - startX).coerceIn(0f, max); true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (knob.translationX > max * 0.8f) onDismiss() else knob.animate().translationX(0f).setDuration(150).start()
                    true
                }
                else -> false
            }
        }
    }
}

/** Must be pressed and held for [seconds] seconds (emergency stop for challenge alarms). */
class HoldButton(ctx: Context, private val seconds: Int, private val onDone: () -> Unit) : FrameLayout(ctx) {
    private val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000 }
    private var animator: ValueAnimator? = null

    init {
        minimumHeight = ctx.dp(52)
        addView(bar, LayoutParams(MATCH, ctx.dp(52)))
        addView(ctx.label("Hold $seconds s for emergency stop", 15f, bold = true).apply { gravity = Gravity.CENTER }, LayoutParams(MATCH, MATCH))
        contentDescription = "Emergency stop. Press and hold for $seconds seconds."
        setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    animator = ValueAnimator.ofInt(0, 1000).apply {
                        duration = seconds * 1000L
                        addUpdateListener { bar.progress = it.animatedValue as Int }
                        addListener(object : android.animation.AnimatorListenerAdapter() {
                            private var cancelled = false
                            override fun onAnimationCancel(a: android.animation.Animator) { cancelled = true }
                            override fun onAnimationEnd(a: android.animation.Animator) { if (!cancelled) onDone() }
                        })
                        start()
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { animator?.cancel(); bar.progress = 0; true }
                else -> false
            }
        }
    }
}
