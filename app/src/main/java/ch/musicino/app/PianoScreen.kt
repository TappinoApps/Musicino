package ch.musicino.app

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** A screen with a piano: full screen, a bar at the top, a stage in the middle and the keys at the bottom. */
abstract class PianoScreen : Screen() {
    protected lateinit var root: LinearLayout
    protected lateinit var bar: LinearLayout
    protected lateinit var middle: FrameLayout
    protected lateinit var piano: PianoView
    protected var instrument = "piano"

    /** The sounding notes of the keys. */
    private val sounding = HashMap<Int, Int>()
    protected val main = Handler(Looper.getMainLooper())
    protected var awake = false
        private set
    protected val small get() = resources.configuration.screenHeightDp < 480 || resources.configuration.screenWidthDp < 700
    private val second = object : Runnable {
        override fun run() {
            if (!boxOpen) Store.countSeconds(10)
            checkLimit()
            main.postDelayed(this, 10_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        instrument = Store.instrument
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        piano = PianoView(this)
        piano.colors = Store.colors
        piano.label = { m -> if (Store.names == "off" || isBlack(m)) null else NoteNames.of(m, Store.noteNames) }
        bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        middle = FrameLayout(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bar, lp(MATCH, WRAP).apply { bottomMargin = dp(6) })
            addView(middle, lp(MATCH, 0, 1f))
            addView(piano, lp(MATCH, 0, if (small) 1.15f else 0.95f).apply { topMargin = dp(5) })
            setOnApplyWindowInsetsListener { v, insets ->
                val cut = insets.displayCutout
                val p = dp(8)
                v.setPadding(maxOf(p, cut?.safeInsetLeft ?: 0), maxOf(p, cut?.safeInsetTop ?: 0), maxOf(p, cut?.safeInsetRight ?: 0), p)
                insets
            }
        }
        setContentView(root)
    }

    private fun fullScreen() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) fullScreen() else piano.letGo()
    }

    override fun onResume() {
        super.onResume()
        awake = true
        fullScreen()
        Engine.start()
        main.postDelayed(second, 10_000)
        // Android can bring this screen back without the menu, which would have checked.
        checkLimit()
    }

    override fun onPause() {
        awake = false
        piano.letGo()
        main.removeCallbacksAndMessages(null)
        Voice.hush()
        Engine.stop()
        sounding.clear()
        super.onPause()
    }

    private fun checkLimit() {
        if (!Store.limitReached || boxOpen) return
        onLimit()
        pauseBox { finish() }
    }

    /** The playing time is used up in the middle of something. */
    protected open fun onLimit() {}

    /** However the pause box or the sum behind it is closed: without more time there is only the menu. */
    override fun onBoxClosed() {
        if (awake && Store.limitReached) finish()
    }

    protected fun useKeyboard(k: Keyboard) {
        piano.keyboard = k
        Engine.prepare(instrument, k.all)
    }

    protected fun sound(midi: Int, with: String = instrument) {
        sounding.remove(midi)?.let { Engine.off(it) }
        sounding[midi] = Engine.on(with, midi)
    }

    protected fun silence(midi: Int) {
        sounding.remove(midi)?.let { Engine.off(it) }
    }

    protected fun silenceAll() {
        sounding.values.forEach { Engine.off(it) }
        sounding.clear()
    }

    /** Lets the choice of instruments pop up; [picked] gets the new one. */
    protected fun instrumentBox(choices: List<Instrument>, picked: (Instrument) -> Unit) {
        box {
            title(tr("Instrument wählen", "Escolher o instrumento"))
            val grid = Grid(context, 92, 3, dp(8)).apply { columnsFor = { w -> (w / dp(100)).coerceAtLeast(3) } }
            for (i in choices) grid.addView(tile(instrumentView(i.key), i.name, i.key == instrument) {
                closeBox()
                picked(i)
            })
            addView(grid, lp(MATCH, WRAP).apply { topMargin = dp(8) })
        }
    }

    /** A small card with a picture, for choosing. */
    protected fun tile(art: View, name: String, on: Boolean, onClick: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background = ripple(comic(if (on) Look.SUN else Look.card, 16f, 3f), 16f)
        setPadding(dp(4), dp(8), dp(7), dp(10))
        addView(art, lp(dp(54), dp(54)))
        addView(text(name, 13f, Look.BOLD, if (on) INK else Look.ink).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(MATCH, WRAP).apply { topMargin = dp(4) })
        contentDescription = name
        setOnClickListener { onClick() }
    }

    protected fun backButton() = IconButton.back(this) { finish() }

    /** A pill with a small picture before its label. */
    protected fun artPill(art: Ink.() -> Unit, label: String, onClick: () -> Unit): LinearLayout = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = ripple(comic(Look.card), 999f)
        setPadding(dp(12), dp(3), dp(16), dp(6))
        minimumHeight = dp(44)
        addView(ArtView(context, 0f, 0f, 100f, 100f, art), lp(dp(32), dp(32)))
        addView(text(label, 15f, Look.BOLD).apply { maxLines = 1 }, lp(WRAP, WRAP).apply { leftMargin = dp(7) })
        setOnClickListener { onClick() }
    }

    protected fun LinearLayout.setPill(art: Ink.() -> Unit, label: String) {
        (getChildAt(0) as ArtView).let { it.art = art; it.invalidate() }
        (getChildAt(1) as TextView).text = label
    }

    /** Stars, a sticker and what to do next. */
    protected fun winBox(key: String, won: Int, message: String, next: Pair<String, () -> Unit>?, again: () -> Unit) {
        val sticker = Store.reward(key, won)
        Engine.win()
        val praise = when (won) {
            3 -> tr("Fantastisch!", "Fantástico!")
            2 -> tr("Super gespielt!", "Você tocou super bem!")
            else -> tr("Gut gemacht!", "Muito bem!")
        }
        box {
            title(praise)
            val row = LinearLayout(context).apply { gravity = Gravity.CENTER }
            for (i in 0 until 3) {
                val star = starView(i < won)
                row.addView(star, lp(dp(62), dp(62)))
                star.scaleX = 0f; star.scaleY = 0f
                star.animate().scaleX(1f).scaleY(1f).rotationBy(360f).setStartDelay(200L + 260 * i).setDuration(420).start()
            }
            addView(row, lp(MATCH, WRAP))
            para(message)
            val prize = LinearLayout(context).apply { gravity = Gravity.CENTER }
            prize.addView(stickerView(sticker), lp(dp(66), dp(66)))
            prize.addView(text(tr("Neuer Sticker: ${Instruments.byKey(sticker.key).name}", "Nova figurinha: ${Instruments.byKey(sticker.key).name}"), 16f, Look.BOLD), lp(WRAP, WRAP).apply { leftMargin = dp(10) })
            addView(prize, lp(MATCH, WRAP).apply { topMargin = dp(4) })
            val list = arrayListOf<View>(pill(tr("Zum Menü", "Ir ao menu")) { finish() }, pill(tr("Nochmal", "De novo"), go = next == null) { closeBox(); again() })
            if (next != null) list.add(pill(next.first, go = true) { closeBox(); next.second() })
            buttons(*list.toTypedArray())
        }
        Voice.speak("$praise $message")
    }
}
