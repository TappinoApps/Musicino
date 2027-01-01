package ch.musicino.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

/** A music game for learning: its key, name and what it is about. */
class Quiz(val key: String, private val names: Text, private val subs: Text, private val intros: Text) {
    val name get() = names.toString()
    val sub get() = subs.toString()
    val intro get() = intros.toString()
}

val QUIZZES = listOf(
    Quiz("find", Text("Finde die Taste", "Ache a tecla"), Text("Töne kennenlernen", "Conhecer as notas"),
        Text("Ich sage einen Ton, du suchst die Taste.", "Eu digo uma nota e você procura a tecla.")),
    Quiz("echo", Text("Echo-Spiel", "Jogo do eco"), Text("Melodien merken", "Lembrar melodias"),
        Text("Hör gut zu und spiel mir nach!", "Escute bem e toque igual a mim!")),
    Quiz("high", Text("Hoch oder tief?", "Agudo ou grave?"), Text("Gut hinhören", "Escutar com atenção"),
        Text("Geht der zweite Ton hinauf oder hinunter?", "A segunda nota sobe ou desce?")),
    Quiz("read", Text("Noten lesen", "Ler notas"), Text("Vom Blatt spielen", "Tocar com a partitura"),
        Text("Welche Taste gehört zu dieser Note?", "Qual tecla é desta nota?")),
)

/** The four music games. Each has a few rounds; mistakes only cost stars. */
class QuizActivity : PianoScreen() {
    private lateinit var quiz: Quiz
    private lateinit var dots: Dots
    private lateinit var bubble: Bubble
    private lateinit var tasto: View
    private lateinit var content: FrameLayout
    private val card by lazy { NoteCard(this) }

    private var round = 0
    private var rounds = 8
    private var mistakes = 0
    private var slips = 0
    private var target = 60
    private var melody = ArrayList<Int>()
    private var step = 0
    private var second = 60
    private var busy = true
    private var begun = false

    /** The screen came back with a box over it: the round goes on when the box closes. */
    private var stalled = false
    private val mini get() = Store.age == "mini"
    private val expert get() = Store.age == "pro" || Store.age == "adult"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quiz = QUIZZES.firstOrNull { it.key == intent.getStringExtra(QUIZ) } ?: QUIZZES[0]
        if (instrument == "drums" || instrument == "cat") instrument = "piano"
        val age = Store.ageLevel
        useKeyboard(Keyboard(60, minOf(age.whites, 15)))
        rounds = if (quiz.key == "echo") (if (mini) 4 else if (expert) 8 else 6) else 8

        val names = piano.label
        // The older ones find the keys by themselves: only every C has its name.
        if (!mini && quiz.key != "echo") {
            piano.colors = false
            piano.label = { m -> if (Math.floorMod(m, 12) == 0) names(m) else null }
        }

        bar.addView(backButton())
        bar.addView(heading(quiz.name, if (small) 21f else 26f), lp(0, WRAP, 1f).apply { leftMargin = dp(12) })
        dots = Dots(this, rounds)
        bar.addView(dots, lp(dp(rounds * 22), dp(24)))
        bar.addView(IconButton(this, tr("Nochmals hören", "Ouvir de novo"), Icons.again).apply { setOnClickListener { if (!busy) ask() } }, lp(WRAP, WRAP).apply { leftMargin = dp(14) })

        tasto = tastoView()
        bubble = Bubble(this).apply { textSize = if (small) 18f else 23f }
        content = FrameLayout(this)
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(tasto, lp(dp(if (small) 110 else 190), dp(if (small) 110 else 190)))
            addView(bubble, lp(0, WRAP, 1f).apply { leftMargin = dp(8); rightMargin = dp(16) })
            if (quiz.key != "echo") addView(content, lp(0, MATCH, if (quiz.key == "read") 1.5f else 1.1f).apply { topMargin = dp(4); bottomMargin = dp(8) })
        }
        middle.addView(row, FrameLayout.LayoutParams(MATCH, MATCH))
        when (quiz.key) {
            "find", "read" -> content.addView(card, FrameLayout.LayoutParams(MATCH, MATCH))
            "high" -> {
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
                for (up in listOf(true, false)) col.addView(pill(if (up) tr("▲  Hinauf", "▲  Subiu") else tr("▼  Hinunter", "▼  Desceu"), go = up, size = if (small) 20f else 26f) { answer(up) },
                    lp(MATCH, 0, 1f).apply { topMargin = dp(4); bottomMargin = dp(4) })
                content.addView(col, FrameLayout.LayoutParams(MATCH, MATCH))
            }
        }
        piano.onPress = ::pressed
        piano.onRelease = { silence(it) }
        piano.open = quiz.key != "high"
    }

    override fun onResume() {
        super.onResume()
        if (boxOpen) stalled = true else go()
    }

    private fun go() {
        stalled = false
        if (!begun) {
            begun = true
            say(quiz.intro)
            busy = true
            main.postDelayed({ next() }, 3200)
        } else {
            // Coming back: whatever was planned is gone, so the round starts again.
            piano.dark()
            say(quiz.intro, aloud = false)
            main.postDelayed({ if (round > 0) ask() else next() }, 600)
        }
    }

    override fun onBoxClosed() {
        super.onBoxClosed()
        if (!awake || isFinishing) return
        if (round >= rounds && !busy) finish() else if (stalled) go()
    }

    private fun say(value: String, aloud: Boolean = true) {
        bubble.text = value
        if (aloud) Voice.speak(value.replace("♯", tr(" Kreuz", " sustenido")).replace("♭", tr(" B", " bemol")))
    }

    private fun name(midi: Int) = NoteNames.of(midi, if (Store.names == "off") tr("de", "do") else Store.noteNames)

    private fun hop() = tasto.animate().translationY(-dpf(22f)).setDuration(140).withEndAction { tasto.animate().translationY(0f).setDuration(200).start() }.start()

    private fun next() {
        stalled = false
        round++
        slips = 0
        piano.hint = null
        val white = piano.keyboard.white
        when (quiz.key) {
            "find" -> target = pick(if (expert) piano.keyboard.all.toList() else white.toList(), target)
            "read" -> target = pick(if (mini) white.take(5) else white.toList(), target)
            "echo" -> {
                // Five notes that sound good in any order.
                val nice = (if (mini) listOf(60, 62, 64, 67) else listOf(60, 62, 64, 67, 69, 72)).filter { it in piano.keyboard }
                if (round == 1) melody.clear()
                while (melody.size < round + if (mini) 0 else 1) melody.add(pick(nice, melody.lastOrNull() ?: 0))
            }
            "high" -> {
                val apart = if (mini) 5..12 else if (expert) 1..5 else 3..8
                do {
                    target = piano.keyboard.all.random()
                    second = target + apart.random() * if (Math.random() < 0.5) 1 else -1
                } while (second !in piano.keyboard)
            }
        }
        ask()
    }

    private fun pick(from: List<Int>, not: Int) = from.filter { it != not }.random()

    private fun ask() {
        step = 0
        main.removeCallbacksAndMessages(QUESTION)
        when (quiz.key) {
            "find" -> {
                busy = false
                card.show(target, name(target), false)
                say(tr("Wo ist das ${name(target)}?", "Onde está o ${name(target)}?"))
            }
            "read" -> {
                busy = false
                card.show(target, null, mini)
                say(tr("Welche Note ist das? Spiel sie!", "Que nota é esta? Toque!"), aloud = round == 1)
            }
            "echo" -> {
                say(tr("Hör zu …", "Escute…"), aloud = false)
                perform(melody) { say(tr("Jetzt du!", "Agora você!")) }
            }
            "high" -> {
                say(tr("Hör zu …", "Escute…"), aloud = false)
                perform(listOf(target, second), show = false) { say(tr("Ging es hinauf oder hinunter?", "Subiu ou desceu?"), aloud = round <= 2) }
            }
        }
    }

    /** Tasto plays [notes]; [show] lights up their keys. */
    private fun perform(notes: List<Int>, show: Boolean = true, then: () -> Unit) {
        busy = true
        if (quiz.key != "high") piano.open = false
        val each = if (mini) 650L else 520L
        notes.forEachIndexed { i, m ->
            later(300 + i * each) {
                sound(m)
                if (show) piano.light(m, true)
                hop()
            }
            later(300 + i * each + each * 3 / 4) {
                silence(m)
                if (show) piano.light(m, false)
            }
        }
        later(300 + notes.size * each) {
            busy = false
            if (quiz.key != "high") piano.open = true
            then()
        }
    }

    private fun later(delay: Long, what: () -> Unit) {
        main.postAtTime(what, QUESTION, android.os.SystemClock.uptimeMillis() + delay)
    }

    private fun pressed(midi: Int) {
        sound(midi)
        if (busy) return
        when (quiz.key) {
            "find", "read" -> {
                // Any key with the right name counts when looking for a note; reading asks for the very one.
                val right = if (quiz.key == "find") Math.floorMod(midi - target, 12) == 0 else midi == target
                if (right) {
                    card.show(if (quiz.key == "find") midi else target, name(target), true)
                    solved(tr("Richtig! Das ist ein ${name(midi)}.", "Certo! Este é o ${name(midi)}."))
                } else slip(tr("Das war ein ${name(midi)}. Versuch es nochmals!", "Esse foi o ${name(midi)}. Tente de novo!"), target)
            }
            "echo" -> if (midi == melody[step]) {
                step++
                if (step == melody.size) solved(listOf(tr("Genau!", "Isso mesmo!"), tr("Super Ohren!", "Que ouvido bom!"), tr("Perfekt!", "Perfeito!")).random())
            } else {
                slip(tr("Fast! Hör nochmals zu.", "Quase! Escute de novo."), null)
                busy = true
                later(1500) { ask() }
            }
        }
    }

    private fun answer(up: Boolean) {
        if (busy) return
        if ((second > target) == up) {
            // Now the keys show what was heard.
            piano.light(target, true)
            piano.light(second, true)
            solved(if (up) tr("Ja, es ging hinauf!", "Isso, ela subiu!") else tr("Ja, es ging hinunter!", "Isso, ela desceu!"))
        } else {
            slip(tr("Hör nochmals genau hin!", "Escute de novo com atenção!"), null)
            busy = true
            later(1300) { ask() }
        }
    }

    private fun solved(praise: String) {
        busy = true
        piano.hint = null
        hop()
        Engine.good()
        dots.done = round
        say(praise)
        main.postDelayed({
            piano.dark()
            if (round < rounds) next() else finishGame()
        }, 1900)
    }

    private fun slip(message: String, help: Int?) {
        mistakes++
        slips++
        Engine.oops()
        say(message)
        if (slips >= 2 && help != null) piano.hint = help
    }

    private fun finishGame() {
        piano.letGo()
        val won = if (mistakes <= 1) 3 else if (mistakes <= 5) 2 else 1
        winBox("quiz_${quiz.key}", won, when (mistakes) {
            0 -> tr("Alles richtig, ganz ohne Fehler!", "Tudo certo, sem nenhum erro!")
            1 -> tr("Nur ein einziger Fehler.", "Só um errinho.")
            else -> tr("Alle $rounds Runden geschafft.", "Você completou as $rounds rodadas.")
        }, null) {
            round = 0
            mistakes = 0
            dots.done = 0
            next()
        }
        busy = false
    }

    companion object {
        const val QUIZ = "quiz"
        private val QUESTION = Any()
    }
}

/** How many rounds are done. */
private class Dots(context: Context, private val count: Int) : View(context) {
    var done = 0
        set(value) {
            field = value
            invalidate()
        }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val u = width / count.toFloat()
        val r = u * 0.36f
        for (i in 0 until count) {
            paint.style = Paint.Style.FILL
            paint.color = if (i < done) Look.MARK else withAlpha(Look.card, 0.6f)
            canvas.drawCircle((i + 0.5f) * u, height / 2f, r, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = context.dpf(2f)
            paint.color = Look.line
            canvas.drawCircle((i + 0.5f) * u, height / 2f, r, paint)
        }
    }
}

/** A card with a note: on the staff, and its name when it may be seen. */
private class NoteCard(context: Context) : View(context) {
    private val box = context.comic(0xFFFFFDF5.toInt(), 18f, 4f)
    private val staff = Staff()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var midi = 60
    private var name: String? = null
    private var colored = false
    private var empty = true

    fun show(midi: Int, name: String?, colored: Boolean) {
        this.midi = midi
        this.name = name
        this.colored = colored
        empty = false
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        box.setBounds(0, 0, width, height)
        box.draw(canvas)
        val d = resources.displayMetrics.density
        canvas.save()
        canvas.scale(d, d)
        val w = width / d - 4
        val h = height / d - 4
        val label = name
        val split = if (label == null) w else w * 0.62f
        staff.place(split, h, Keyboard(60, if (Store.ageLevel.whites > 10) 15 else 10))
        staff.lines(canvas, 14f, split - 12)
        staff.clef(canvas, 22f)
        if (!empty) staff.note(canvas, midi, split * 0.66f, if (colored || Store.age == "mini") noteColor(midi) else INK, 1f, false)
        if (label != null && !empty) {
            val r = minOf((w - split) * 0.42f, h * 0.34f)
            val x = split + (w - split) / 2 - 5
            paint.color = INK
            canvas.drawCircle(x, h / 2, r + 2.5f, paint)
            paint.color = if (colored || Store.age == "mini") noteColor(midi) else 0xFFFFFFFF.toInt()
            canvas.drawCircle(x, h / 2, r, paint)
            paint.color = INK
            paint.typeface = Look.HEAVY
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = r * if (label.length > 2) 0.8f else 1.25f
            canvas.drawText(label, x, h / 2 + paint.textSize * 0.34f, paint)
        }
        canvas.restore()
    }
}
