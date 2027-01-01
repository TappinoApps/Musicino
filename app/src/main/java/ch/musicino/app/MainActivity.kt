package ch.musicino.app

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** The menu: who plays, free play, songs to learn, music games and the instruments. */
class MainActivity : Screen() {
    private lateinit var column: LinearLayout
    private lateinit var albumButton: TextView
    private lateinit var ages: LinearLayout
    private val ageCards = ArrayList<Pair<Age, ComicBox>>()
    private val starRows = ArrayList<StarRow>()

    private val narrow get() = resources.configuration.screenWidthDp < 600

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        column = MaxWidth(this, dp(1120)).apply {
            setPadding(dp(if (narrow) 12 else 24), dp(12), dp(if (narrow) 12 else 24), dp(32))
            clipChildren = false
        }
        buildTop()
        buildHero()
        column.addView(h2(tr("Wer spielt?", "Quem vai tocar?")))
        buildAges()
        buildFree()
        column.addView(h2(tr("Lieder lernen", "Aprender músicas")))
        buildSongs()
        column.addView(h2(tr("Musik-Spiele", "Jogos musicais")))
        buildQuizzes()
        column.addView(h2(tr("Instrumente kennenlernen", "Conhecer os instrumentos")))
        buildInstruments()
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            isFillViewport = true
            addView(FrameLayout(context).apply {
                addView(column, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_HORIZONTAL))
            })
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onBoxClosed() = refresh()

    override fun onPause() {
        super.onPause()
        Voice.hush()
    }

    private fun refresh() {
        albumButton.text = tr("Sticker-Album (${Store.stickers.size})", "Álbum de figurinhas (${Store.stickers.size})")
        markAges()
        starRows.forEach { it.invalidate() }
    }

    private fun h2(value: String) = heading(value, if (narrow) 21f else 24f).apply {
        layoutParams = lp(MATCH, WRAP).apply { topMargin = dp(if (narrow) 18 else 26); bottomMargin = dp(if (narrow) 8 else 10) }
    }

    private fun buildTop() {
        val top = Flow(this, dp(10), center = false)
        albumButton = pill(tr("Sticker-Album", "Álbum de figurinhas"), size = if (narrow) 14f else 17f) { albumBox() }
        top.addView(albumButton)
        top.addView(pill(tr("Elternbereich", "Área dos pais"), size = if (narrow) 14f else 17f) { gateBox { parentBox() } })
        column.addView(LinearLayout(this).apply {
            gravity = Gravity.END
            addView(top)
        }, lp(MATCH, WRAP))
    }

    private fun buildHero() {
        val hero = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val size = dp(if (narrow) 84 else 170)
        hero.addView(tastoView().apply {
            contentDescription = "Tasto"
            setOnClickListener { Voice.speak(HELLO) }
        }, lp(size, size).apply { rightMargin = dp(if (narrow) 10 else 24) })
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        right.addView(ComicTitle(this, "Musicino", if (narrow) 46f else 68f))
        if (!narrow) right.addView(Bubble(this).apply {
            text = HELLO
            typeface = Look.BODY
        }, lp(dp(540), WRAP).apply { topMargin = dp(10) })
        hero.addView(right, lp(0, WRAP, 1f))
        column.addView(hero, lp(MATCH, WRAP).apply { topMargin = dp(6); bottomMargin = dp(4) })
    }

    // ---------- Age levels ----------

    private fun buildAges() {
        ages = LinearLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            setPadding(dp(4), dp(8), 0, 0)
        }
        AGES.forEachIndexed { i, a ->
            val box = comic(Look.card, if (narrow) 16f else 22f, 4f)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ripple(box, 22f)
                setPadding(0, 0, dp(4), dp(if (narrow) 10 else 16))
                contentDescription = "${a.name}, ${a.sub}"
                setOnClickListener {
                    Store.age = a.key
                    Store.save()
                    markAges()
                }
            }
            val side = dp(if (narrow) 8 else 14)
            card.addView(AgeBand(this, a), lp(MATCH, dp(if (narrow) 30 else 54)))
            card.addView(heading(a.name, if (narrow) 19f else 24f).apply { setPadding(side, dp(6), dp(4), 0) })
            card.addView(text(a.sub, if (narrow) 12f else 15f).apply { alpha = 0.8f; setPadding(side, dp(2), dp(4), 0) })
            if (!narrow) card.addView(text(tr("${a.whites} weisse Tasten", "${a.whites} teclas brancas"), 15f).apply { alpha = 0.8f; setPadding(side, dp(2), dp(4), 0) })
            ageCards.add(a to box)
            ages.addView(card, lp(0, MATCH, 1f).apply { if (i > 0) leftMargin = dp(if (narrow) 7 else 14) })
        }
        column.addView(ages, lp(MATCH, WRAP))
    }

    private fun markAges() {
        for (i in 0 until ages.childCount) {
            val (a, box) = ageCards[i]
            val on = a.key == Store.age
            box.outlineColor = if (on) Look.MARK else null
            val v = ages.getChildAt(i)
            v.translationY = if (on) -dpf(4f) else 0f
            v.background.invalidateSelf()
            v.invalidate()
        }
    }

    /** The colored band of an age card, with a little piano that has as many keys as the real one. */
    private class AgeBand(context: Context, private val age: Age) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            val d = resources.displayMetrics.density
            val inset = 3 * d
            val r = 16 * d
            paint.color = age.color
            canvas.save()
            canvas.clipRect(inset, inset, width.toFloat(), height.toFloat())
            canvas.drawRoundRect(inset, inset, width - d * 3, height + r, r, r, paint)
            canvas.restore()
            val left = width * 0.1f
            val u = minOf(width * 0.8f / age.whites, 16 * d)
            val top = height * 0.28f
            val bottom = height * 0.82f
            val line = minOf(1.2f * d, u * 0.14f)
            paint.color = Look.line
            canvas.drawRect(left - line, top - line, left + u * age.whites + line, bottom + line, paint)
            paint.color = Color.WHITE
            for (i in 0 until age.whites) canvas.drawRect(left + i * u + line / 2, top, left + (i + 1) * u - line / 2, bottom, paint)
            paint.color = Look.line
            val k = Keyboard(age.low, age.whites)
            for (m in k.all) if (isBlack(m)) {
                val x = left + k.center(m) * u
                canvas.drawRect(x - u * 0.3f, top, x + u * 0.3f, top + (bottom - top) * 0.58f, paint)
            }
        }
    }

    // ---------- Free play ----------

    private fun buildFree() {
        val button = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = ripple(comic(rgb("#5a55e0"), 26f, 5f), 26f)
            setPadding(dp(if (narrow) 14 else 24), dp(if (narrow) 12 else 16), dp(if (narrow) 18 else 28), dp(if (narrow) 16 else 20))
            setOnClickListener { play(Intent(this@MainActivity, PlayActivity::class.java)) }
        }
        val s = dp(if (narrow) 66 else 104)
        button.addView(instrumentView("piano"), lp(s, s))
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(if (narrow) 12 else 20), 0, 0, 0) }
        right.addView(heading(tr("Freies Spiel", "Tocar livremente"), if (narrow) 26f else 36f).apply { setTextColor(Color.WHITE) })
        right.addView(text(tr("${Instruments.ALL.size} Instrumente, Feuerwerk, tanzende Pinguine und mehr. Du kannst dich auch aufnehmen!", "${Instruments.ALL.size} instrumentos, fogos de artifício, pinguins dançarinos e muito mais. Você também pode se gravar!"), if (narrow) 14f else 17f, Look.BODY, Color.WHITE), lp(MATCH, WRAP).apply { topMargin = dp(4) })
        button.addView(right, lp(0, WRAP, 1f))
        if (!narrow) button.addView(pill(tr("Los!", "Vamos!"), go = true, size = 20f) { button.performClick() })
        column.addView(button, lp(MATCH, WRAP).apply { topMargin = dp(20) })
    }

    // ---------- Songs, games, instruments ----------

    private fun panel(hue: Double, height: Int, art: Ink.() -> Unit): View {
        val v = ArtView(this, 0f, 0f, 100f, 100f, art)
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(if (Look.dark) hsl(hue, 45.0, 42.0) else hsl(hue, 90.0, 86.0))
                cornerRadius = dpf(15f)
            }
            addView(v, FrameLayout.LayoutParams(MATCH, dp(height)).apply { setMargins(dp(6), dp(9), dp(6), dp(9)) })
        }
    }

    private fun LinearLayout.sub(value: String) = addView(text(value, if (narrow) 13f else 14f, Look.BOLD).apply {
        alpha = 0.7f
        setPadding(dp(4), dp(2), 0, 0)
    })

    private fun LinearLayout.stars(key: String) {
        val row = StarRow(context, key)
        starRows.add(row)
        addView(row, lp(dp(72), dp(24)).apply { topMargin = dp(4); leftMargin = dp(2) })
    }

    private fun buildSongs() {
        val grid = Grid(this, 200, 2, dp(if (narrow) 9 else 14))
        for (s in Songs.list) {
            val c = card(panel(s.hue, if (narrow) 74 else 96) { songArt(s.key) }, s.title, null) {
                play(Intent(this, SongActivity::class.java).putExtra(SongActivity.SONG, s.key))
            }
            c.sub(listOf(tr("Leicht", "Fácil"), tr("Mittel", "Médio"), tr("Schwierig", "Difícil"))[s.level - 1])
            c.stars("song_${s.key}")
            grid.addView(c)
        }
        column.addView(grid, lp(MATCH, WRAP))
    }

    private fun buildQuizzes() {
        val grid = Grid(this, 200, 2, dp(if (narrow) 9 else 14))
        QUIZZES.forEachIndexed { i, q ->
            val c = card(panel(listOf(45.0, 330.0, 200.0, 270.0)[i], if (narrow) 74 else 96) { quizArt(q.key) }, q.name, null) {
                play(Intent(this, QuizActivity::class.java).putExtra(QuizActivity.QUIZ, q.key))
            }
            c.sub(q.sub)
            c.stars("quiz_${q.key}")
            grid.addView(c)
        }
        column.addView(grid, lp(MATCH, WRAP))
    }

    private fun buildInstruments() {
        val grid = Grid(this, 150, 3, dp(if (narrow) 8 else 14))
        for (i in Instruments.ALL) grid.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ripple(comic(Look.card, 22f, 4f), 22f)
            setPadding(dp(8), dp(8), dp(12), dp(12))
            addView(panel(i.hue, if (narrow) 62 else 84) { instrument(i.key) }, lp(MATCH, WRAP))
            addView(heading(i.name, if (narrow) 16f else 19f).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(MATCH, WRAP).apply { topMargin = dp(6) })
            contentDescription = i.name
            setOnClickListener { play(Intent(context, PlayActivity::class.java).putExtra(PlayActivity.INSTRUMENT, i.key)) }
        })
        column.addView(grid, lp(MATCH, WRAP))
    }
}

/** The best stars of a song or game. */
private class StarRow(context: Context, private val key: String) : View(context) {
    override fun onDraw(canvas: Canvas) {
        val won = Store.stars[key] ?: 0
        val k = height / 40f
        for (i in 0 until 3) {
            canvas.save()
            canvas.translate((i + 0.5f) * width / 3f, height / 2f)
            canvas.scale(k, k)
            Ink(canvas).winStar(i < won)
            canvas.restore()
        }
        contentDescription = tr("$won von 3 Sternen", "$won de 3 estrelas")
    }
}
