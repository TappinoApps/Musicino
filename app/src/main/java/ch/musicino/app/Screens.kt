package ch.musicino.app

import android.animation.ObjectAnimator
import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import kotlin.math.ceil
import kotlin.math.max
import kotlin.random.Random

class MusicinoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.load(this)
        Voice.init(this)
        Engine.init(this)
    }
}

/** Lays out children in rows that wrap, centered (or left-aligned with [center] false). */
class Flow(context: Context, private val gap: Int = context.dp(10), private val center: Boolean = true) : ViewGroup(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val max = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) 0x3FFFFFFF else MeasureSpec.getSize(widthMeasureSpec)
        var x = 0
        var y = 0
        var rowH = 0
        var widest = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            c.measure(MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            if (x > 0 && x + c.measuredWidth > max) {
                y += rowH + gap; x = 0; rowH = 0
            }
            x += c.measuredWidth + gap
            widest = max(widest, x - gap)
            rowH = max(rowH, c.measuredHeight)
        }
        val w = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY) max else widest
        setMeasuredDimension(w, y + rowH)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val rows = ArrayList<MutableList<View>>()
        var x = 0
        var row = ArrayList<View>()
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            if (x > 0 && x + c.measuredWidth > w) {
                rows.add(row); row = ArrayList(); x = 0
            }
            row.add(c)
            x += c.measuredWidth + gap
        }
        if (row.isNotEmpty()) rows.add(row)
        var y = 0
        for (rw in rows) {
            val total = rw.sumOf { it.measuredWidth } + gap * (rw.size - 1)
            var cx = if (center) (w - total) / 2 else 0
            val rowH = rw.maxOf { it.measuredHeight }
            for (c in rw) {
                val cy = y + (rowH - c.measuredHeight) / 2
                c.layout(cx, cy, cx + c.measuredWidth, cy + c.measuredHeight)
                cx += c.measuredWidth + gap
            }
            y += rowH + gap
        }
    }
}

/** Set when the look or the language changes in the parents' area: the rebuilt screen opens the parents' area again. */
private var reopenParents = false

/** Every screen: the comic page as background, and the pop-up boxes the game shows over it. */
abstract class Screen : Activity() {
    private var dialog: Dialog? = null
    private var builtDark = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Look.update(this)
        builtDark = Look.dark
        updateLang()
        window.setBackgroundDrawable(Halftone(resources.displayMetrics.density))
        // Dark icons on the mint page, light ones on the night blue, whatever the phone's mode is.
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (Look.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }

    /** The parents' area can fix the language; otherwise it follows the phone. */
    private fun updateLang() {
        Lang.pt = Store.lang.ifEmpty { resources.configuration.locales[0].language } == "pt"
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (reopenParents) {
            reopenParents = false
            parentBox()
        }
    }

    override fun onResume() {
        super.onResume()
        // The look was changed in the parents' area while this screen was in the background.
        Look.update(this)
        if (Look.dark != builtDark) recreate()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        dialog = null
        super.onDestroy()
    }

    val boxOpen get() = dialog?.isShowing == true

    open fun onBoxClosed() {}

    /** Shows a box in the middle of the screen, replacing the one that is open. Tapping beside it closes it. */
    fun box(build: LinearLayout.() -> Unit) {
        dialog?.setOnDismissListener(null)
        dialog?.dismiss()
        val d = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = comic(Look.card, 26f, 8f)
            setPadding(dp(22), dp(20), dp(30), dp(30))
            isClickable = true
        }
        card.build()
        val column = MaxWidth(this, dp(480)).apply { addView(card) }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(FrameLayout(context).apply {
                setPadding(dp(16), dp(16), dp(16), dp(16))
                addView(column, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER))
                setOnClickListener { closeBox() }
            })
        }
        val root = FrameLayout(this).apply {
            setBackgroundColor(0x80190C00.toInt())
            fitsSystemWindows = true
            addView(scroll)
        }
        d.setContentView(root)
        d.setOnDismissListener {
            if (dialog === d) dialog = null
            onBoxClosed()
        }
        dialog = d
        // The box covers the whole screen and keeps the system bars as the screen below has them.
        d.window?.apply {
            setLayout(MATCH, MATCH)
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION")
            run {
                statusBarColor = Color.TRANSPARENT
                navigationBarColor = Color.TRANSPARENT
                decorView.systemUiVisibility = this@Screen.window.decorView.systemUiVisibility or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            }
        }
        d.show()
    }

    fun closeBox() {
        val d = dialog ?: return
        dialog = null
        d.dismiss()
    }

    // ---------- Building blocks of boxes ----------

    fun LinearLayout.title(value: String) {
        // As wide as the box: in a view of just the text's width, the last slanted letter would be cut off.
        addView(heading(value, 30f).apply { gravity = Gravity.CENTER }, lp(MATCH, WRAP).apply {
            topMargin = dp(4); bottomMargin = dp(8)
        })
    }

    fun LinearLayout.para(value: CharSequence, size: Float = 17f, bold: Boolean = false): TextView {
        val t = text(value, size, if (bold) Look.BOLD else Look.BODY).apply { gravity = Gravity.CENTER }
        addView(t, lp(MATCH, WRAP).apply { topMargin = dp(6); bottomMargin = dp(6) })
        return t
    }

    fun LinearLayout.buttons(vararg views: View) {
        val row = Flow(context)
        views.forEach { row.addView(it) }
        addView(row, lp(MATCH, WRAP).apply { topMargin = dp(16) })
    }

    fun LinearLayout.art(view: View, size: Int) {
        addView(view, lp(dp(size), dp(size)).apply { topMargin = dp(6); bottomMargin = dp(6) })
    }

    // ---------- Shared boxes ----------

    fun albumBox() {
        box {
            val n = Store.stickers.size
            title(tr("Sticker-Album", "Álbum de figurinhas"))
            para(if (n > 0) tr("Du hast $n Sticker gesammelt.", "Você já juntou $n ${if (n == 1) "figurinha" else "figurinhas"}.")
            else tr("Noch leer. Spiel ein Lied, dann klebt Tasto hier deinen ersten Sticker ein.", "Ainda vazio. Toque uma música e o Tasto cola aqui a sua primeira figurinha."))
            val slots = max(12, ceil((n + 1) / 12.0).toInt() * 12)
            val grid = Grid(context, 64, 0, dp(8)).apply { columnsFor = { w -> max(1, (w + dp(8)) / (dp(64) + dp(8))) } }
            for (i in 0 until slots) grid.addView(stickerView(Store.stickers.getOrNull(i)))
            addView(grid, lp(MATCH, WRAP).apply { topMargin = dp(12) })
            buttons(pill(tr("Schliessen", "Fechar"), go = true) { closeBox() })
        }
    }

    /** A small sum only grown-ups can solve, before the parents' area or unlocking more play. */
    fun gateBox(then: () -> Unit) {
        val a = 6 + Random.nextInt(4)
        val b = 5 + Random.nextInt(5)
        box {
            title(tr("Nur für Eltern", "Só para os pais"))
            para(tr("Bitte rechne: $a × $b", "Quanto é $a × $b?"))
            val input = EditText(context).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                textSize = 22f
                typeface = Look.BOLD
                setTextColor(Look.ink)
                gravity = Gravity.CENTER
                contentDescription = tr("Ergebnis", "Resultado")
                background = comic(Look.card, 12f, 0f)
                setPadding(dp(10), dp(6), dp(10), dp(6))
                // Sideways, the keyboard would fill the whole screen and hide the sum.
                imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
            }
            val wrap = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(input, lp(dp(130), WRAP))
            }
            addView(wrap, lp(MATCH, WRAP).apply { topMargin = dp(8) })
            val check = {
                if (input.text.toString().trim().toIntOrNull() == a * b) {
                    (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken, 0)
                    then()
                } else {
                    input.setText("")
                    ObjectAnimator.ofFloat(wrap, View.TRANSLATION_X, 0f, -dpf(8f), dpf(8f), -dpf(8f), dpf(8f), 0f).setDuration(350).start()
                }
            }
            input.setOnEditorActionListener { _, id, ev ->
                if (id == EditorInfo.IME_ACTION_DONE || ev?.keyCode == KeyEvent.KEYCODE_ENTER) {
                    check(); true
                } else false
            }
            buttons(pill(tr("Abbrechen", "Cancelar")) { closeBox() }, pill("OK", go = true) { check() })
            input.requestFocus()
            input.postDelayed({
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(input, 0)
            }, 200)
        }
    }

    private fun LinearLayout.setting(label: String, control: View) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(text(label, 17f, Look.BOLD), lp(0, WRAP, 1f))
            addView(control)
        }
        addView(row, lp(MATCH, WRAP).apply { topMargin = dp(8) })
    }

    private fun LinearLayout.switch(label: String, on: Boolean, changed: (Boolean) -> Unit) {
        @Suppress("UseSwitchCompatOrMaterialCode")
        val s = Switch(context).apply {
            isChecked = on
            contentDescription = label
            setOnCheckedChangeListener { _, v -> changed(v) }
        }
        setting(label, s)
    }

    /** A row of choices; the chosen one is filled. */
    private fun LinearLayout.choice(label: String, options: List<Pair<String, String>>, current: String, picked: (String) -> Unit) {
        addView(text(label, 17f, Look.BOLD), lp(MATCH, WRAP).apply { topMargin = dp(10) })
        val flow = Flow(context, dp(8), center = false)
        val views = ArrayList<TextView>()
        fun mark(v: String) = options.forEachIndexed { i, (value, _) ->
            val on = value == v
            views[i].setTextColor(if (on) Look.bg else Look.ink)
            (views[i].tag as ComicBox).fill = if (on) Look.ink else Look.card
            views[i].invalidate()
            views[i].background.invalidateSelf()
        }
        for ((value, text) in options) {
            val box = comic(Look.card, 999f, 3f)
            val t = text(text, 15f, Look.BOLD).apply {
                gravity = Gravity.CENTER
                minHeight = dp(42)
                setPadding(dp(14), dp(4), dp(17), dp(7))
                tag = box
                background = ripple(box, 999f)
                setOnClickListener {
                    picked(value)
                    mark(value)
                }
            }
            views.add(t)
            flow.addView(t)
        }
        mark(current)
        addView(flow, lp(MATCH, WRAP).apply { topMargin = dp(6) })
    }

    private fun LinearLayout.section(value: String) {
        addView(heading(value, 21f), lp(MATCH, WRAP).apply { topMargin = dp(16) })
    }

    private fun LinearLayout.note(value: String): TextView {
        val t = text(value, 15f).apply { alpha = 0.8f }
        addView(t, lp(MATCH, WRAP).apply { topMargin = dp(6) })
        return t
    }

    private fun confirmButton(label: String, action: () -> Unit): TextView {
        var sure = false
        lateinit var b: TextView
        b = pill(label) {
            if (sure) {
                action()
                Store.save()
                b.text = tr("Erledigt", "Pronto")
                b.enabledLook(false)
            } else {
                sure = true
                b.text = tr("Wirklich? Nochmals tippen", "Tem certeza? Toque de novo")
            }
        }
        return b
    }

    fun parentBox() {
        box {
            gravity = Gravity.START
            title(tr("Elternbereich", "Área dos pais"))
            section("Sprache · Idioma")
            choice(tr("Sprache der App", "Idioma do aplicativo"), listOf("" to tr("Wie das Handy", "Como o celular"), "de" to "Deutsch", "pt" to "Português"), Store.lang) {
                val before = Lang.pt
                Store.lang = it
                Store.save()
                updateLang()
                if (Lang.pt != before) {
                    reopenParents = true
                    recreate()
                }
            }

            section(tr("Stimme", "Voz"))
            switch(tr("Vorlesen", "Ler em voz alta"), Store.voice) { Store.voice = it; Store.save() }
            choice(tr("Sprechtempo", "Velocidade da fala"), listOf("0.85" to tr("Ruhig", "Calma"), "0.95" to "Normal", "1.05" to tr("Flott", "Rápida")),
                when {
                    Store.rate < 0.9f -> "0.85"
                    Store.rate < 1f -> "0.95"
                    else -> "1.05"
                }) { Store.rate = it.toFloat(); Store.save() }
            val status = note(tr("Sprachausgabe von Android: wird geprüft …", "Voz do Android: verificando…"))
            Voice.status { status.text = it }
            val testRow = Flow(context, dp(10), center = false)
            testRow.addView(pill(tr("Probe hören", "Ouvir um teste")) { Voice.speak(listOf(Line(HELLO)), force = true) })
            testRow.addView(pill(tr("Deutsche Stimme installieren", "Instalar a voz em português")) { Voice.installVoice(context) })
            addView(testRow, lp(MATCH, WRAP).apply { topMargin = dp(10) })

            section(tr("Klavier", "Piano"))
            val styles = if (Lang.pt) listOf("do" to "Dó Ré Mi", "en" to "C D E … B", "off" to "Nenhum")
            else listOf("de" to "C D E … H", "en" to "C D E … B", "do" to "Do Re Mi", "off" to "Keine")
            choice(tr("Namen der Töne", "Nomes das notas"), styles, Store.noteNames) { Store.names = it; Store.save() }
            switch(tr("Bunte Tasten", "Teclas coloridas"), Store.colors) { Store.colors = it; Store.save() }
            note(tr("Jeder Ton hat seine Farbe: C ist rot, D orange, E gelb. Die Farben helfen Kindern, die noch nicht lesen.", "Cada nota tem a sua cor: Dó é vermelho, Ré é laranja, Mi é amarelo. As cores ajudam as crianças que ainda não leem."))
            choice(tr("Instrumente in einer Fremdsprache", "Instrumentos em outra língua"), listOf("" to tr("Aus", "Não"), "fr" to tr("Französisch", "Francês"), "en" to tr("Englisch", "Inglês")), Store.learn) { Store.learn = it; Store.save() }
            note(tr("Tasto sagt beim Wählen auch, wie das Instrument auf Französisch oder Englisch heisst.", "Ao escolher um instrumento, o Tasto também diz o nome dele em francês ou inglês."))

            section(tr("Aussehen", "Aparência"))
            choice(tr("Farben", "Cores"), listOf("" to tr("Wie das Handy", "Como o celular"), "light" to tr("Hell", "Claras"), "dark" to tr("Dunkel", "Escuras")), Store.theme) {
                Store.theme = it
                Store.save()
                Look.update(context)
                if (Look.dark != builtDark) {
                    reopenParents = true
                    recreate()
                }
            }

            section(tr("Spielzeit", "Tempo de uso"))
            choice(tr("Minuten pro Tag", "Minutos por dia"), listOf("0" to tr("Unbegrenzt", "Sem limite"), "15" to "15", "30" to "30", "60" to "60"), Store.limit.toString()) { Store.limit = it.toInt(); Store.save() }
            val n = Store.minutesToday
            addView(text(tr("Heute gespielt: $n ${if (n == 1) "Minute" else "Minuten"}", "Tocado hoje: $n ${if (n == 1) "minuto" else "minutos"}"), 17f, Look.BOLD), lp(MATCH, WRAP).apply { topMargin = dp(10) })

            section(tr("Daten", "Dados"))
            val data = Flow(context, dp(10), center = false)
            data.addView(confirmButton(tr("Sticker-Album leeren", "Esvaziar o álbum")) { Store.stickers.clear() })
            data.addView(confirmButton(tr("Sterne löschen", "Apagar as estrelas")) { Store.stars.clear() })
            addView(data, lp(MATCH, WRAP).apply { topMargin = dp(10) })
            buttons(pill(tr("Fertig", "Pronto"), go = true) { closeBox() })
        }
    }

    /** The playing time is used up: Tasto sleeps. Parents can unlock more for today. */
    fun pauseBox(onMenu: () -> Unit) {
        box {
            art(tastoView(sleepy = true), 150)
            title(tr("Tasto macht Pause", "O Tasto faz uma pausa"))
            para(tr("Für heute ist genug Musik gespielt. Morgen geht es weiter!", "Por hoje já tocamos bastante. Amanhã tem mais!"))
            buttons(
                pill(tr("Eltern: freischalten", "Pais: liberar")) { gateBox { Store.unlockToday(); closeBox() } },
                pill(tr("Zum Menü", "Ir ao menu"), go = true) { closeBox(); onMenu() },
            )
        }
        Voice.speak(tr("Ich bin müde. Morgen spielen wir weiter!", "Estou com sono. Amanhã a gente toca mais!"))
    }

    /** Opens a playing screen, unless the playing time is used up. */
    fun play(intent: Intent) {
        if (Store.limitReached) {
            pauseBox {}
            return
        }
        startActivity(intent)
    }

    companion object {
        val HELLO get() = tr("Hallo, ich bin Tasto, der Pinguin am Klavier. Komm, wir machen Musik!", "Oi, eu sou o Tasto, o pinguim pianista. Vem, vamos fazer música!")
    }
}

/** A vertical column that never gets wider than [maxWidth], so tablets keep a compact layout. */
class MaxWidth(context: Context, private val maxWidth: Int) : LinearLayout(context) {
    init {
        orientation = VERTICAL
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val spec = if (width > maxWidth) MeasureSpec.makeMeasureSpec(maxWidth, MeasureSpec.EXACTLY) else widthMeasureSpec
        super.onMeasure(spec, heightMeasureSpec)
    }
}

/** A colored card of the menu with a title and an optional "Los!" badge. */
fun Context.card(content: View, label: String, badge: String?, onClick: () -> Unit): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = ripple(comic(Look.card, 22f, 4f), 22f)
        setPadding(dp(8), dp(8), dp(12), dp(14))
        addView(content, lp(MATCH, WRAP))
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(6), dp(2), 0)
            addView(heading(label, 20f), lp(0, WRAP, 1f))
            if (badge != null && resources.configuration.screenWidthDp >= 600) {
                addView(text(badge, 15f, Look.BOLD, Color.WHITE).apply {
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(Look.MARK); cornerRadius = dpf(999f)
                    }
                    setPadding(dp(12), dp(2), dp(12), dp(4))
                })
            }
        }
        addView(row, lp(MATCH, WRAP))
        setOnClickListener { onClick() }
    }
