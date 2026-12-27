package ch.piantino.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/**
 * The stage above the keys: a [visual] that dances to the music, or, with a [run], the notes of a song
 * falling down onto their keys. It redraws for every frame while [running].
 */
class StageView(context: Context) : View(context) {
    var keyboard = Keyboard(60, 8)
        set(value) {
            field = value
            visual?.keyboard = value
        }
    var visual: Visual? = null
        set(value) {
            field = value
            value?.keyboard = keyboard
            invalidate()
        }
    var run: SongRun? = null
        set(value) {
            field = value
            shown = value?.time ?: 0.0
            invalidate()
        }

    /** Called before every frame with the seconds since the last one. */
    var onFrame: (Double) -> Unit = {}
    var running = false
        set(value) {
            field = value
            last = 0
            if (value) invalidate()
        }

    private var last = 0L
    private var shown = 0.0
    private var time = 0f
    private val d = resources.displayMetrics.density
    private val clip = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sparks = Sparks()
    private var sky: LinearGradient? = null
    private var cheer = 0f

    private val w get() = width / d
    private val h get() = height / d
    private fun x(midi: Int) = keyboard.center(midi) * w / keyboard.whites

    fun on(midi: Int) = visual?.on(midi, x(midi))
    fun off(midi: Int) = visual?.off(midi)

    /** The right key at the right time. */
    fun hit(midi: Int) {
        sparks.burst(x(midi), h - 10, noteColor(midi), 22, 190f, 3.4f)
        cheer = 1f
    }

    override fun onSizeChanged(nw: Int, nh: Int, ow: Int, oh: Int) {
        clip.reset()
        clip.addRoundRect(0f, 0f, nw.toFloat(), nh.toFloat(), 18 * d, 18 * d, Path.Direction.CW)
        sky = LinearGradient(0f, 0f, 0f, nh / d, rgb("#1a2150"), rgb("#36458f"), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0f else min(0.05f, (now - last) / 1000f)
        last = now
        if (running) onFrame(dt.toDouble())
        time += dt
        canvas.save()
        canvas.clipPath(clip)
        canvas.scale(d, d)
        val r = run
        if (r != null) song(canvas, r, dt) else visual?.let {
            it.w = w
            it.h = h
            it.draw(canvas, dt)
        }
        canvas.restore()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3 * d
        paint.color = Look.line
        val i = 1.5f * d
        canvas.drawRoundRect(i, i, width - i, height - i, 17 * d, 17 * d, paint)
        paint.style = Paint.Style.FILL
        if (running) postInvalidateOnAnimation()
    }

    private fun song(c: Canvas, r: SongRun, dt: Float) {
        // Playing ahead makes the song jump: the picture glides after it.
        shown = if (r.way == Way.WAIT && abs(r.time - shown) > 0.08) shown + (r.time - shown) * min(1f, dt * 12) else r.time
        paint.shader = sky
        paint.color = Color.WHITE
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        val unit = w / keyboard.whites
        val song = r.song
        val floor = h - 7
        // Room for about five beats, more on a high stage.
        val beat = (h / 4.6f).coerceIn(36f, 74f)
        for (i in 1 until keyboard.whites) {
            paint.color = withAlpha(Color.WHITE, 0.07f)
            c.drawRect(i * unit - 0.7f, 0f, i * unit + 0.7f, h, paint)
        }
        // Bar lines
        val pickup = song.score.substringBefore("|").trim().split(Regex("\\s+")).sumOf { it.substringAfter(":", "1").toDouble() }.let { if (it < song.beats) it else 0.0 }
        var bar = pickup + floor((shown - pickup) / song.beats) * song.beats
        while (true) {
            val y = floor - ((bar - shown) * beat).toFloat()
            if (y < 0) break
            if (bar >= 0 && y < floor) {
                paint.color = withAlpha(Color.WHITE, 0.2f)
                c.drawRect(0f, y - 0.8f, w, y + 0.8f, paint)
            }
            bar += song.beats
        }
        val current = r.currentIndex
        for (i in song.notes.indices.reversed()) {
            val n = song.notes[i]
            val low = floor - ((n.start - shown) * beat).toFloat()
            val high = min(low - (n.length * beat).toFloat() + 4, low - 12)
            if (low < -5 || high > h + 40) continue
            val fate = r.fate[i]
            // What was played sinks into the key; what was missed fades.
            if (fate == Fate.HIT && r.way != Way.LISTEN && low >= floor - 1 && high >= floor) continue
            val cx = x(n.midi)
            val half = min(unit * (if (isBlack(n.midi)) 0.3f else 0.42f), 34f)
            val alpha = when {
                fate == Fate.MISSED -> 0.25f
                fate == Fate.HIT -> 0.55f
                else -> 1f
            }
            val color = noteColor(n.midi)
            val next = i == current && r.way == Way.WAIT
            val bottom = min(low, floor)
            if (next) {
                paint.color = withAlpha(Color.WHITE, 0.35f + 0.3f * sin(time * 8))
                c.drawRoundRect(cx - half - 5, high - 5, cx + half + 5, bottom + 5, 13f, 13f, paint)
            }
            paint.color = withAlpha(INK, alpha)
            c.drawRoundRect(cx - half, high, cx + half, bottom, 10f, 10f, paint)
            paint.color = withAlpha(color, alpha)
            c.drawRoundRect(cx - half + 2.4f, high + 2.4f, cx + half - 2.4f, bottom - 2.4f, 8f, 8f, paint)
            if (Store.names != "off" && bottom - high > 13) {
                paint.color = withAlpha(INK, alpha)
                paint.typeface = Look.HEAVY
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = min(17f, min(half * 1.05f, (bottom - high) * 0.8f))
                c.drawText(NoteNames.of(n.midi, Store.names), cx, bottom - min(9f, (bottom - high) * 0.28f), paint)
            }
        }
        // The line where the notes meet their keys
        paint.color = Look.SUN
        c.drawRect(0f, floor, w, h, paint)
        sparks.draw(c, dt, 220f)
        cheer = maxOf(0f, cheer - dt * 2.5f)
        lyrics(c, r)
        if (r.way == Way.BEAT && shown < 0) countIn(c, r)
    }

    private fun countIn(c: Canvas, r: SongRun) {
        val n = kotlin.math.ceil(-shown).toInt()
        if (n < 1 || n > r.song.beats) return
        val k = (-shown - (n - 1)).toFloat()
        paint.typeface = Look.COMIC
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = min(h * 0.5f, 96f) * (0.8f + 0.3f * k)
        val y = h * 0.62f
        val text = (r.song.beats.toInt() - n + 1).toString()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 9f
        paint.color = INK
        c.drawText(text, w / 2, y, paint)
        paint.style = Paint.Style.FILL
        paint.color = Look.SUN
        c.drawText(text, w / 2, y, paint)
    }

    /** The line that is being sung, with the current syllable in color, beside a Tasto who sings along. */
    private fun lyrics(c: Canvas, r: SongRun) {
        val notes = r.song.notes
        val at = (if (r.way == Way.WAIT) r.currentIndex else notes.indexOfLast { it.start <= shown }.coerceAtLeast(0)).coerceIn(0, notes.size - 1)
        val size = (h * 0.28f).coerceIn(30f, 84f)
        c.save()
        c.translate(8f, 6f - cheer * 5)
        c.scale(size / 120, size / 120)
        c.rotate(sin(shown * PI2).toFloat() * 5, 60f, 110f)
        Ink(c).tasto(wings = cheer)
        c.restore()
        if (r.song.lyrics.isEmpty()) return
        // A syllable that is held over several notes belongs to the one before.
        var sung = at
        while (sung > 0 && notes[sung].syllable.isEmpty()) sung--
        val line = notes.indices.filter { notes[it].line == notes[at].line && notes[it].syllable.isNotEmpty() }
        paint.typeface = Look.BOLD
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = (h * 0.075f).coerceIn(19f, 28f)
        fun shownText(i: Int) = notes[i].syllable.let { if (it.endsWith("-")) it.dropLast(1) else "$it " }
        var total = line.sumOf { paint.measureText(shownText(it)).toDouble() }.toFloat()
        val room = w - 2 * (size + 26)
        if (total > room) {
            paint.textSize *= room / total
            total = room
        }
        var x = (w - total) / 2
        paint.color = withAlpha(0xFF0B1030.toInt(), 0.82f)
        val s = paint.textSize
        c.drawRoundRect(x - 15, 7f, x + total + 11, 7 + s * 1.58f, s * 0.79f, s * 0.79f, paint)
        for (i in line) {
            val t = shownText(i)
            paint.color = when {
                i == sung -> Look.SUN
                i < sung -> withAlpha(Color.WHITE, 0.55f)
                else -> Color.WHITE
            }
            c.drawText(t, x, 7 + s * 1.12f, paint)
            x += paint.measureText(t)
        }
    }

    private companion object {
        const val PI2 = Math.PI
    }
}
