package ch.musicino.app

import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Free play: any instrument, a picture that dances to the music, and a recorder. */
class PlayActivity : PianoScreen() {
    private lateinit var stage: StageView
    private lateinit var toast: TextView
    private lateinit var instrumentPill: LinearLayout
    private lateinit var visualPill: LinearLayout
    private lateinit var recordButton: IconButton
    private lateinit var playButton: IconButton

    private var tape: ArrayList<Tap>? = null
    private var tapeStart = 0L
    private var replay: List<Tap>? = null
    private var replayTime = 0.0
    private var replayNext = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getStringExtra(INSTRUMENT)?.let { instrument = Instruments.byKey(it).key }
        stage = StageView(this)
        middle.addView(stage, FrameLayout.LayoutParams(MATCH, MATCH))
        toast = text("", 16f, Look.BOLD, INK).apply {
            background = comic(0xFFFFFFFF.toInt(), 16f, 3f)
            setPadding(dp(16), dp(8), dp(19), dp(12))
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        middle.addView(toast, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { setMargins(dp(16), dp(12), dp(16), 0) })

        val gap = dp(8)
        bar.addView(backButton())
        instrumentPill = artPill({}, "") { instrumentBox(Instruments.ALL) { pick(it) } }
        visualPill = artPill({}, "") { visualBox() }
        recordButton = IconButton(this, tr("Aufnehmen", "Gravar"), Icons.record).apply { setOnClickListener { toggleRecord() } }
        playButton = IconButton(this, tr("Aufnahme abspielen", "Ouvir a gravação"), Icons.play).apply { setOnClickListener { toggleReplay() } }
        bar.addView(View(this), lp(0, 1, 1f))
        bar.addView(instrumentPill, lp(WRAP, WRAP).apply { leftMargin = gap })
        bar.addView(visualPill, lp(WRAP, WRAP).apply { leftMargin = gap })
        bar.addView(View(this), lp(0, 1, 1f))
        bar.addView(recordButton)
        bar.addView(playButton, lp(WRAP, WRAP).apply { leftMargin = gap })

        val age = Store.ageLevel
        useKeyboard(Keyboard(age.low, age.whites))
        stage.keyboard = piano.keyboard
        showInstrument()
        showVisual(Store.visual)
        markTape()
        piano.onPress = { m ->
            sound(m)
            stage.on(m)
            note(m, true)
        }
        piano.onRelease = { m ->
            silence(m)
            stage.off(m)
            note(m, false)
        }
        stage.onFrame = { dt -> replayTick(dt) }
        if (intent.hasExtra(INSTRUMENT) && savedInstanceState == null) main.postDelayed({ pick(Instruments.byKey(instrument)) }, 400)
    }

    override fun onResume() {
        super.onResume()
        stage.running = true
    }

    override fun onPause() {
        if (tape != null) toggleRecord()
        stopReplay()
        stage.running = false
        super.onPause()
    }

    private fun pick(i: Instrument) {
        instrument = i.key
        Store.instrument = i.key
        Store.save()
        Engine.prepare(i.key, piano.keyboard.all)
        showInstrument()
        Engine.sample(i.key)
        val lines = arrayListOf(Line("${i.article}. ${i.fact}"))
        var extra = ""
        when (Store.learn) {
            "fr" -> { extra = "\n${tr("Auf Französisch", "Em francês")}: ${i.fr}"; lines += Line(tr("Auf Französisch:", "Em francês:")); lines += Line(i.fr, "fr") }
            "en" -> { extra = "\n${tr("Auf Englisch", "Em inglês")}: ${i.en}"; lines += Line(tr("Auf Englisch:", "Em inglês:")); lines += Line(i.en, "en") }
        }
        say("${i.article}: ${i.fact}$extra")
        main.postDelayed({ Voice.speak(lines) }, 900)
    }

    private val hideToast = Runnable { toast.visibility = View.GONE }

    private fun say(value: String) {
        toast.text = value
        toast.visibility = View.VISIBLE
        main.removeCallbacks(hideToast)
        main.postDelayed(hideToast, 6500)
    }

    private fun showInstrument() {
        val i = Instruments.byKey(instrument)
        instrumentPill.setPill({ instrument(i.key) }, i.name)
        instrumentPill.contentDescription = tr("Instrument: ${i.name}", "Instrumento: ${i.name}")
        val names = piano.label
        // Drum keys make noises, not notes.
        if (i.key == "drums") piano.label = { null } else if (Store.names != "off") piano.label = { m -> if (isBlack(m)) null else NoteNames.of(m, Store.noteNames) } else piano.label = names
        piano.invalidate()
    }

    // ---------- Pictures ----------

    private fun showVisual(key: String) {
        val v = Visual.ALL.firstOrNull { it.first == key } ?: Visual.ALL[0]
        stage.visual = Visual.create(v.first)
        visualPill.setPill({ visualArt(v.first) }, v.second.toString())
        visualPill.contentDescription = tr("Bild: ${v.second}", "Imagem: ${v.second}")
    }

    private fun visualBox() = box {
        title(tr("Bild wählen", "Escolher a imagem"))
        val grid = Grid(context, 92, 3, dp(8)).apply { columnsFor = { 3 } }
        for ((key, name) in Visual.ALL) grid.addView(tile(ArtView(context, 0f, 0f, 100f, 100f) { visualArt(key) }, name.toString(), key == Store.visual) {
            closeBox()
            Store.visual = key
            Store.save()
            showVisual(key)
        })
        addView(grid, lp(MATCH, WRAP).apply { topMargin = dp(8) })
    }

    private fun Ink.visualArt(key: String) {
        width = 3f
        when (key) {
            "bubbles" -> {
                circle(36f, 60f, 26f, rgb("#27b7e8")); light("M20 52Q24 40 36 38Q28 46 26 56Z", 0.8f)
                circle(72f, 34f, 18f, rgb("#f062b4")); circle(78f, 76f, 12f, rgb("#ffd02e"))
            }
            "fireworks" -> {
                for (i in 0 until 10) moved(50f, 44f, i * 36f) {
                    segment(0f, -14f, 0f, -34f, INK, 8f)
                    segment(0f, -14f, 0f, -34f, rgb(if (i % 2 == 0) "#ff4b4b" else "#ffd02e"), 4.5f)
                }
                line("M50 60V96", INK, 4f)
            }
            "wave" -> {
                line("M6 50Q17 6 28 50T50 50T72 50T94 50", INK, 13f)
                line("M6 50Q17 6 28 50T50 50T72 50T94 50", rgb("#4fc75a"), 7f)
            }
            "flowers" -> {
                line("M50 48V96", INK, 8f); line("M50 48V96", rgb("#2f9e58"), 4f)
                for (i in 0 until 6) moved(50f, 38f, i * 60f) { circle(0f, -19f, 12f, rgb("#ff7fb0")) }
                circle(50f, 38f, 12f, rgb("#ffd02e"))
            }
            "dance" -> {
                canvas.save(); canvas.scale(0.8f, 0.8f); canvas.translate(2f, 2f); tasto(wings = 0.9f, baton = false); canvas.restore()
            }
            else -> quizArt("read")
        }
    }

    // ---------- Recorder ----------

    private fun note(midi: Int, down: Boolean) {
        val t = tape ?: return
        t.add(Tap(SystemClock.uptimeMillis() - tapeStart, midi, down))
        if (t.size >= 3000) toggleRecord()
    }

    private fun toggleRecord() {
        val t = tape
        if (t == null) {
            stopReplay()
            tape = ArrayList()
            tapeStart = SystemClock.uptimeMillis()
            say(tr("Aufnahme läuft. Spiel etwas!", "Gravando. Toque alguma coisa!"))
        } else {
            piano.letGo()
            tape = null
            if (t.isNotEmpty()) {
                // The recording begins with the first note.
                val first = t[0].at
                Store.recording = t.map { Tap(it.at - first, it.midi, it.down) }
                Store.recordedWith = instrument
                Store.save()
                say(tr("Aufgenommen! Tippe auf den Pfeil und hör dir zu.", "Gravado! Toque na seta para se ouvir."))
            }
        }
        markTape()
    }

    private fun toggleReplay() {
        if (replay != null) return stopReplay()
        if (tape != null) toggleRecord()
        if (Store.recording.isEmpty()) return say(tr("Drück zuerst auf den roten Punkt und spiel etwas.", "Primeiro aperte o ponto vermelho e toque alguma coisa."))
        Engine.prepare(Store.recordedWith, piano.keyboard.all)
        replay = Store.recording
        replayTime = -0.3
        replayNext = 0
        markTape()
    }

    private fun replayTick(dt: Double) {
        val r = replay ?: return
        replayTime += dt
        while (replayNext < r.size && r[replayNext].at <= replayTime * 1000) {
            val t = r[replayNext++]
            if (t.down) sound(t.midi, Store.recordedWith) else silence(t.midi)
            if (t.midi in piano.keyboard) {
                piano.light(t.midi, t.down)
                if (t.down) stage.on(t.midi) else stage.off(t.midi)
            }
        }
        if (replayNext >= r.size) stopReplay()
    }

    private fun stopReplay() {
        if (replay == null) return
        replay = null
        silenceAll()
        piano.dark()
        for (m in piano.keyboard.all) stage.off(m)
        markTape()
    }

    private fun markTape() {
        recordButton.icon = if (tape != null) Icons.stop else Icons.record
        recordButton.active = tape != null
        playButton.icon = if (replay != null) Icons.stop else Icons.play
        playButton.active = replay != null
        playButton.alpha = if (Store.recording.isEmpty()) 0.5f else 1f
    }

    companion object {
        const val INSTRUMENT = "instrument"
    }
}
