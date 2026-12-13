package com.clock.android

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback

/** A screen shown inside [MainActivity]: either one of the three tabs or a pushed page. */
abstract class Screen(val activity: MainActivity) {
    val ctx: MainActivity get() = activity
    abstract val title: String
    val view: View by lazy { build() }
    protected abstract fun build(): View
    open fun onShow() {}
    open fun onHide() {}

    private var ticking = false

    /** Runs [block] every [ms] milliseconds while the screen is visible. */
    protected fun startTicker(ms: Long, block: () -> Unit) {
        stopTicker()
        ticking = true
        val r = object : Runnable {
            override fun run() {
                if (!ticking) return
                block()
                view.postDelayed(this, ms)
            }
        }
        view.post(r)
    }

    protected fun stopTicker() { ticking = false }
}

/** Single-activity UI: top bar, content, bottom navigation (Alarm / Timer / Stopwatch). */
class MainActivity : BaseActivity() {
    private lateinit var titleView: TextView
    private lateinit var backButton: ImageView
    private lateinit var topActions: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var tabs: List<Screen>
    private val tabButtons = ArrayList<LinearLayout>()
    private val stack = ArrayList<Screen>()
    private var tab = 0
    private var shown: Screen? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tabs = listOf(AlarmsScreen(this), TimerScreen(this), StopwatchScreen(this))
        tab = intent.getIntExtra("tab", 0).coerceIn(0, 2)

        val root = vbox {
            fitsSystemWindows = true // content stays clear of the status / navigation bars
            setBackgroundColor(cBg)
        }
        // top bar
        backButton = iconButton(R.drawable.ic_back, "Back") { pop() }
        titleView = label("", 22f, bold = true)
        topActions = hbox {
            add(iconButton(R.drawable.ic_bedtime, "Bedtime") { push(BedtimeScreen(this@MainActivity)) }, lp(WRAP, WRAP))
            add(iconButton(R.drawable.ic_settings, "Settings") { push(SettingsScreen(this@MainActivity)) }, lp(WRAP, WRAP))
        }
        root.add(hbox(dp(8)) {
            add(backButton, lp(WRAP, WRAP))
            add(titleView, lp(0, WRAP, 1f, dp(8)))
            add(topActions, lp(WRAP, WRAP))
        })
        content = FrameLayout(this)
        root.add(content, lp(MATCH, 0, 1f))
        // bottom navigation
        bottomBar = hbox {
            setBackgroundColor(cSurface)
            val items = listOf(
                Triple("Alarm", R.drawable.ic_widget_alarm, 0),
                Triple("Timer", R.drawable.ic_widget_timer, 1),
                Triple("Stopwatch", R.drawable.ic_stopwatch, 2),
            )
            for ((name, icon, index) in items) {
                val item = vbox(dp(8)) {
                    gravity = Gravity.CENTER
                    isClickable = true
                    contentDescription = name
                    add(ImageView(this@MainActivity).apply { setImageResource(icon) }, lp(dp(28), dp(28)))
                    add(label(name, 12f).apply { gravity = Gravity.CENTER }, lp(WRAP, WRAP))
                    setOnClickListener { selectTab(index) }
                }
                tabButtons.add(item)
                add(item, lp(0, WRAP, 1f))
            }
        }
        root.add(bottomBar)
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (stack.isNotEmpty()) pop() else finish()
            }
        })
        refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        tab = intent.getIntExtra("tab", tab).coerceIn(0, 2)
        stack.clear()
        refresh()
    }

    override fun onResume() { super.onResume(); shown?.onShow() }
    override fun onPause() { shown?.onHide(); super.onPause() }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (Prefs.theme(this) == "system") recreate() // follow the system dark / light switch
    }

    fun push(screen: Screen) { stack.add(screen); refresh() }

    fun pop() { if (stack.isNotEmpty()) { stack.removeAt(stack.size - 1); refresh() } }

    private fun selectTab(i: Int) { if (stack.isEmpty() && i != tab || stack.isNotEmpty()) { stack.clear(); tab = i; refresh() } }

    private fun refresh() {
        shown?.onHide()
        val screen = stack.lastOrNull() ?: tabs[tab]
        val atRoot = stack.isEmpty()
        titleView.text = screen.title
        backButton.visibility = if (atRoot) View.GONE else View.VISIBLE
        topActions.visibility = if (atRoot) View.VISIBLE else View.GONE
        bottomBar.visibility = if (atRoot) View.VISIBLE else View.GONE
        tabButtons.forEachIndexed { i, b ->
            val selected = i == tab
            (b.getChildAt(0) as ImageView).imageTintList = android.content.res.ColorStateList.valueOf(if (selected) cAccent else cSubtext)
            (b.getChildAt(1) as TextView).setTextColor(if (selected) cAccent else cSubtext)
        }
        content.removeAllViews()
        content.addView(screen.view, FrameLayout.LayoutParams(MATCH, MATCH))
        shown = screen
        screen.onShow()
    }
}
