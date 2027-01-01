package ch.musicino.app

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Learning a song: listen to it, play it with the song waiting for every note, or play it in time. */
class SongActivity : PianoScreen() {
    private lateinit var stage: StageView
    private lateinit var title: TextView
    private lateinit var speedPill: TextView
    private lateinit var instrumentButton: IconButton
    private val wayButtons = ArrayList<TextView>()
    private var song = Songs.list[0]
    private var way = Way.WAIT
    private lateinit var run: SongRun
    private var ended = false

    /** How long the song has been waiting for the current note, in seconds. */
    private var waited = 0.0
    private var slips = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        song = Songs.byKey(savedInstanceState?.getString(SONG) ?: intent.getStringExtra(SONG))
        way = Way.entries[savedInstanceState?.getInt(WAY) ?: intent.getIntExtra(WAY, Way.WAIT.ordinal)]
        if (instrument == "drums") instrument = "piano"
        stage = StageView(this)
        middle.addView(stage, FrameLayout.LayoutParams(MATCH, MATCH))

        val gap = dp(8)
        bar.addView(backButton())
        title = heading("", if (small) 19f else 24f).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        bar.addView(title, lp(0, WRAP, 1f).apply { leftMargin = dp(10) })
        val segment = LinearLayout(this).apply {
            background = comic(Look.card, 999f, 3f)
            setPadding(dp(5), dp(5), dp(8), dp(8))
        }
        for (w in Way.entries) {
            val b = text(w.label, 15f, Look.BOLD).apply {
                gravity = Gravity.CENTER
                minHeight = dp(34)
                setPadding(dp(13), dp(2), dp(13), dp(4))
                setOnClickListener {
                    way = w
                    begin()
                }
            }
            wayButtons.add(b)
            segment.addView(b)
        }
        bar.addView(segment, lp(WRAP, WRAP).apply { leftMargin = gap })
        speedPill = pill("", size = 15f) {
            val i = SPEEDS.indexOfFirst { it.first == Store.speed }
            Store.speed = SPEEDS[(i + 1) % SPEEDS.size].first
            Store.save()
            begin()
        }.apply { minHeight = dp(44); setPadding(dp(13), dp(4), dp(16), dp(7)) }
        bar.addView(speedPill, lp(WRAP, WRAP).apply { leftMargin = gap })
        instrumentButton = IconButton(this, tr("Instrument wählen", "Escolher o instrumento")) {
            canvas.save(); canvas.scale(0.3f, 0.3f); canvas.translate(-10f, -10f)
            instrument(this@SongActivity.instrument)
            canvas.restore()
        }.apply {
            setOnClickListener {
                stage.running = false
                instrumentBox(Instruments.TUNED) {
                    instrument = it.key
                    Store.instrument = it.key
                    Store.save()
                    Engine.prepare(it.key, piano.keyboard.all)
                    Engine.sample(it.key)
                    instrumentButton.invalidate()
                }
            }
        }
        bar.addView(instrumentButton, lp(WRAP, WRAP).apply { leftMargin = gap })

        piano.onPress = ::pressed
        piano.onRelease = { silence(it) }
        stage.onFrame = ::frame
        begin()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SONG, song.key)
        outState.putInt(WAY, way.ordinal)
    }

    override fun onResume() {
        super.onResume()
        stage.running = !boxOpen
    }

    override fun onPause() {
        stage.running = false
        silenceAll()
        piano.dark()
        super.onPause()
    }

    override fun onLimit() {
        stage.running = false
    }

    override fun onBoxClosed() {
        super.onBoxClosed()
        if (!awake || isFinishing) return
        // Closed by a tap beside the box: the song starts again.
        if (ended) begin() else stage.running = true
    }

    private fun begin() {
        silenceAll()
        piano.dark()
        piano.hint = null
        Voice.hush()
        ended = false
        waited = 0.0
        slips = 0
        title.text = song.title
        wayButtons.forEachIndexed { i, b ->
            val on = i == way.ordinal
            b.setTextColor(if (on) Look.bg else Look.ink)
            b.background = if (on) GradientDrawable().apply { setColor(Look.ink); cornerRadius = dpf(999f) } else null
        }
        speedPill.text = (SPEEDS.firstOrNull { it.first == Store.speed } ?: SPEEDS[1]).second.toString()
        val age = Store.ageLevel
        // The grown-ups' keyboard begins lower than any song: middle C is enough here.
        useKeyboard(Keyboard.covering(song.lowest, song.highest, minOf(age.whites, 15)))
        stage.keyboard = piano.keyboard
        run = SongRun(song, way, Store.speed)
        run.onKey = { n, down ->
            if (down) {
                sound(n.midi); stage.hit(n.midi)
            } else silence(n.midi)
            piano.light(n.midi, down)
        }
        run.onBeat = { b -> if (way == Way.BEAT && b + song.pickup < song.end) Engine.click(Math.floorMod(b, song.beats.toInt()) == 0) }
        piano.open = way != Way.LISTEN
        stage.run = run
        if (awake) stage.running = true
    }

    private fun pressed(midi: Int) {
        sound(midi)
        if (ended) return
        if (run.press(midi) != null) {
            stage.hit(midi)
            waited = 0.0
            slips = 0
            piano.hint = null
        } else slips++
    }

    private fun frame(dt: Double) {
        if (ended) return
        run.tick(dt)
        if (way == Way.WAIT) {
            if (run.waiting) waited += dt
            // The youngest see the next key at once; the others first get time to find it.
            val patience = when (Store.age) {
                "mini" -> 0.0
                "kids" -> 0.7
                else -> 3.0
            }
            piano.hint = if (run.waiting && (waited >= patience || slips >= 2)) run.current?.midi else null
        }
        if (run.finished) end()
    }

    private fun end() {
        ended = true
        piano.hint = null
        // Opening a box changes the layout, which must not happen while a frame is being drawn.
        main.post {
            stage.running = false
            silenceAll()
            piano.dark()
            if (way == Way.LISTEN) {
                way = Way.WAIT
                begin()
                Voice.speak(tr("Das war: ${song.title}. Jetzt bist du dran!", "Essa foi: ${song.title}. Agora é a sua vez!"))
                return@post
            }
            piano.letGo()
            val next = Songs.list.getOrNull(Songs.list.indexOf(song) + 1)
            val message = if (way == Way.BEAT) tr("${run.hits} von ${song.notes.size} Tönen im Takt getroffen.", "Você acertou ${run.hits} de ${song.notes.size} notas no ritmo.")
            else tr("Du hast «${song.title}» gespielt.", "Você tocou “${song.title}”.")
            winBox("song_${song.key}", run.stars, message, if (next == null) null else tr("Nächstes Lied", "Próxima música") to {
                song = next
                begin()
            }) { begin() }
        }
    }

    companion object {
        const val SONG = "song"
        const val WAY = "way"
        private val SPEEDS = listOf(0.7f to Text("Langsam", "Devagar"), 1f to Text("Normal", "Normal"), 1.3f to Text("Schnell", "Rápido"))
    }
}
