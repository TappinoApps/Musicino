package ch.musicino.app

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * A picture that dances to the music. It is told about every key ([on], [off]) with the place of the key
 * across the picture, and drawn for every frame. Sizes are in dp: [w] × [h] is the whole picture.
 */
abstract class Visual {
    var w = 0f
    var h = 0f
    lateinit var keyboard: Keyboard
    protected val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var sky: LinearGradient? = null
    private var skyH = 0f

    open fun on(midi: Int, x: Float) {}
    open fun off(midi: Int) {}
    abstract fun draw(c: Canvas, dt: Float)

    /** Fills the picture with a gradient from [top] to [bottom]. */
    protected fun sky(c: Canvas, top: Int, bottom: Int) {
        if (sky == null || skyH != h) {
            sky = LinearGradient(0f, 0f, 0f, h, top, bottom, Shader.TileMode.CLAMP)
            skyH = h
        }
        paint.style = Paint.Style.FILL
        paint.shader = sky
        paint.alpha = 255
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    protected fun stars(c: Canvas, time: Float) {
        for (i in 0 until 40) {
            val x = (i * 97 % 101) / 101f * w
            val y = (i * 53 % 89) / 89f * h
            paint.color = withAlpha(Color.WHITE, 0.25f + 0.2f * sin(time * 1.5f + i))
            c.drawCircle(x, y, if (i % 5 == 0) 1.8f else 1.1f, paint)
        }
    }

    companion object {
        val ALL = listOf("bubbles" to Text("Blasen", "Bolhas"), "fireworks" to Text("Feuerwerk", "Fogos"), "wave" to Text("Klangwelle", "Onda sonora"), "flowers" to Text("Blumen", "Flores"), "dance" to Text("Pinguin-Tanz", "Dança do pinguim"), "notes" to Text("Notenblatt", "Partitura"))

        fun create(key: String): Visual = when (key) {
            "fireworks" -> Fireworks()
            "wave" -> Waves()
            "flowers" -> Flowers()
            "dance" -> Dance()
            "notes" -> Notes()
            else -> Bubbles()
        }
    }
}

/** Little colored sparks that fly apart, fall and fade. */
class Sparks {
    private class Spark(var x: Float, var y: Float, var vx: Float, var vy: Float, val color: Int, val size: Float, val life: Float) {
        var age = 0f
    }

    private val all = ArrayList<Spark>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun burst(x: Float, y: Float, color: Int, count: Int, speed: Float, size: Float = 3f, life: Float = 0.9f) {
        if (all.size > 700) return
        for (i in 0 until count) {
            val a = 2 * PI.toFloat() * (i + Random.nextFloat() * 0.6f) / count
            val v = speed * (0.55f + Random.nextFloat() * 0.45f)
            all.add(Spark(x, y, cos(a) * v, sin(a) * v, if (i % 4 == 0) mix(color, Color.WHITE, 0.6f) else color, size * (0.7f + Random.nextFloat() * 0.6f), life * (0.7f + Random.nextFloat() * 0.5f)))
        }
    }

    fun draw(c: Canvas, dt: Float, gravity: Float = 90f) {
        val it = all.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.age += dt
            if (s.age > s.life) {
                it.remove(); continue
            }
            s.vx *= 1 - 1.6f * dt
            s.vy = s.vy * (1 - 1.6f * dt) + gravity * dt
            s.x += s.vx * dt
            s.y += s.vy * dt
            val k = 1 - s.age / s.life
            paint.color = withAlpha(s.color, min(1f, k * 1.6f))
            c.drawCircle(s.x, s.y, s.size * (0.5f + 0.5f * k), paint)
        }
    }
}

/** Soap bubbles with faces: the longer a key is held, the bigger its bubble. */
private class Bubbles : Visual() {
    private class Bubble(val midi: Int, var x: Float, var y: Float, val color: Int, val seed: Float) {
        var r = 9f
        var held = true
        var age = 0f
    }

    private val all = ArrayList<Bubble>()
    private val sparks = Sparks()
    private var time = 0f

    override fun on(midi: Int, x: Float) {
        if (all.size > 60) all.removeAt(0)
        all.add(Bubble(midi, x, h - 8, noteColor(midi), Random.nextFloat() * 6))
    }

    override fun off(midi: Int) = all.forEach { if (it.midi == midi) it.held = false }

    override fun draw(c: Canvas, dt: Float) {
        time += dt
        sky(c, rgb("#2b3f9e"), rgb("#43b7d8"))
        val most = min(h * 0.2f, 38f)
        val it = all.iterator()
        while (it.hasNext()) {
            val b = it.next()
            b.age += dt
            if (b.held) b.r = min(most, b.r + dt * 26) else b.r = maxOf(b.r, min(most, 13f))
            b.y -= dt * (if (b.held) 26f else 62f + 20 * sin(b.seed))
            b.x += sin(time * 2 + b.seed) * dt * 16
            if (b.y < b.r + 4) {
                sparks.burst(b.x, b.y, b.color, 14, 110f)
                it.remove()
                continue
            }
            val r = b.r * (1 + 0.04f * sin(time * 7 + b.seed))
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(b.color, 0.78f)
            c.drawCircle(b.x, b.y, r, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = withAlpha(Color.WHITE, 0.85f)
            c.drawCircle(b.x, b.y, r, paint)
            c.drawArc(b.x - r * 0.72f, b.y - r * 0.72f, b.x + r * 0.72f, b.y + r * 0.72f, 190f, 55f, false, paint)
            // A little face: singing while the key is held, smiling afterwards.
            paint.color = INK
            paint.strokeCap = Paint.Cap.ROUND
            if (!b.held) c.drawArc(b.x - r * 0.3f, b.y - r * 0.1f, b.x + r * 0.3f, b.y + r * 0.42f, 20f, 140f, false, paint)
            paint.style = Paint.Style.FILL
            if (b.held) c.drawOval(b.x - r * 0.16f, b.y + r * 0.12f, b.x + r * 0.16f, b.y + r * 0.5f, paint)
            c.drawCircle(b.x - r * 0.3f, b.y - r * 0.1f, r * 0.1f, paint)
            c.drawCircle(b.x + r * 0.3f, b.y - r * 0.1f, r * 0.1f, paint)
        }
        sparks.draw(c, dt)
    }
}

/** Every key sends up a rocket; high notes burst higher. */
private class Fireworks : Visual() {
    private class Rocket(var x: Float, var y: Float, val top: Float, val color: Int)

    private val rockets = ArrayList<Rocket>()
    private val sparks = Sparks()
    private var time = 0f

    override fun on(midi: Int, x: Float) {
        val place = (midi - keyboard.low).toFloat() / (keyboard.high - keyboard.low)
        rockets.add(Rocket(x, h, h * (0.5f - 0.3f * place + (Random.nextFloat() - 0.5f) * 0.12f), noteColor(midi)))
    }

    override fun draw(c: Canvas, dt: Float) {
        time += dt
        sky(c, rgb("#0c1236"), rgb("#3a2a6b"))
        stars(c, time)
        val it = rockets.iterator()
        while (it.hasNext()) {
            val r = it.next()
            r.y -= dt * h * 2.6f
            paint.strokeWidth = 3.5f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(r.color, 0.5f)
            c.drawLine(r.x, r.y, r.x, r.y + 22, paint)
            paint.color = Color.WHITE
            c.drawCircle(r.x, r.y, 3.5f, paint)
            if (r.y <= r.top) {
                sparks.burst(r.x, r.y, r.color, 34, h * 0.95f, 3.4f, 1.3f)
                sparks.burst(r.x, r.y, mix(r.color, Color.WHITE, 0.5f), 14, h * 0.45f, 2.6f, 1.1f)
                it.remove()
            }
        }
        // The town that watches.
        paint.color = rgb("#0a0e28")
        for (i in 0..16) {
            val bw = w / 16f
            val bh = h * (0.07f + 0.09f * ((i * 7 % 5) / 4f))
            c.drawRect(i * bw - 2, h - bh, i * bw + bw * 0.86f, h, paint)
        }
        paint.color = rgb("#ffd76a")
        for (i in 0..16) c.drawRect(i * w / 16f + w / 60f, h - h * 0.05f, i * w / 16f + w / 60f + 3, h - h * 0.05f + 4, paint)
        sparks.draw(c, dt)
    }
}

/** The real sound wave, as on an oscilloscope, over a glowing bar for every key. */
private class Waves : Visual() {
    private val sound = FloatArray(2048)
    private val glow = HashMap<Int, Float>()
    private val held = HashSet<Int>()
    private val path = Path()
    private var tint = Look.SUN
    private var time = 0f

    override fun on(midi: Int, x: Float) {
        glow[midi] = 1f
        held.add(midi)
        tint = noteColor(midi)
    }

    override fun off(midi: Int) {
        held.remove(midi)
    }

    override fun draw(c: Canvas, dt: Float) {
        time += dt
        sky(c, rgb("#141a3c"), rgb("#1f3a5f"))
        val unit = w / keyboard.whites
        for ((m, v) in glow.toList()) {
            val now = v - dt * if (m in held) 0.35f else 1.3f
            if (now <= 0) {
                glow.remove(m); continue
            }
            glow[m] = now
            val x = keyboard.center(m) * unit
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(noteColor(m), 0.15f + 0.4f * now)
            c.drawRoundRect(x - unit * 0.36f, h - h * 0.9f * now, x + unit * 0.36f, h + 10, 9f, 9f, paint)
        }
        Engine.snapshot(sound)
        // Starting where the wave rises through zero keeps the picture calm.
        var from = 0
        for (i in 1 until 900) if (sound[i - 1] < 0 && sound[i] >= 0) {
            from = i; break
        }
        val n = 1100
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        for ((k, look) in listOf(11f to 0.25f, 4.5f to 1f).withIndex()) {
            path.reset()
            var i = 0
            while (i < n) {
                val v = sound[from + i]
                val x = i * w / (n - 5)
                val y = h / 2 - v * h * 0.85f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                i += 5
            }
            paint.strokeWidth = look.first
            paint.color = withAlpha(if (k == 0) tint else mix(tint, Color.WHITE, 0.35f), look.second)
            c.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
    }
}

/** A meadow: every key lets its flower grow. */
private class Flowers : Visual() {
    private class Flower(val x: Float, val color: Int, val seed: Int) {
        var size = 0f
        var goal = 0.35f
        var nod = 1f
    }

    private val all = java.util.TreeMap<Int, Flower>()
    private val sparks = Sparks()
    private val path = Path()
    private var time = 0f

    override fun on(midi: Int, x: Float) {
        val f = all.getOrPut(midi) { Flower(x, noteColor(midi), Random.nextInt(100)) }
        f.goal = min(1f, f.goal + 0.17f)
        f.nod = 1f
        if (f.goal >= 1f) sparks.burst(f.x, h * 0.86f - h * 0.6f * f.size, f.color, 8, 70f, 2.6f)
    }

    override fun draw(c: Canvas, dt: Float) {
        time += dt
        sky(c, rgb("#7fd0ff"), rgb("#e6f8ff"))
        // Sun, clouds and hills
        paint.color = rgb("#ffd23f")
        c.drawCircle(w - 46, 40f, 21f, paint)
        paint.color = withAlpha(Color.WHITE, 0.9f)
        for (i in 0..2) {
            val x = ((time * 7 + i * w * 0.42f) % (w + 120)) - 60
            val y = 26f + i * 17
            c.drawCircle(x, y, 12f, paint); c.drawCircle(x + 15, y - 5, 15f, paint); c.drawCircle(x + 31, y, 11f, paint)
        }
        paint.color = rgb("#9be07a")
        c.drawOval(-w * 0.2f, h * 0.7f, w * 0.65f, h * 1.5f, paint)
        paint.color = rgb("#6fcb58")
        c.drawOval(w * 0.3f, h * 0.76f, w * 1.3f, h * 1.6f, paint)
        c.drawRect(0f, h * 0.88f, w, h, paint)
        val room = w / keyboard.whites
        for (f in all.values) {
            f.size += (f.goal - f.size) * min(1f, dt * 5)
            f.nod *= 1 - min(1f, dt * 2.2f)
            val sway = sin(time * 1.6f + f.seed) * 3 + sin(time * 16) * 7 * f.nod
            val top = h * 0.9f - h * (0.42f + 0.16f * (f.seed % 10) / 10f) * f.size
            val hx = f.x + sway
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 4f
            paint.color = rgb("#2f8f46")
            path.reset()
            path.moveTo(f.x, h * 0.96f)
            path.quadTo(f.x, (h + top) / 2, hx, top)
            c.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            val leaf = 9f * f.size
            c.drawOval(f.x, h * 0.86f - leaf / 2, f.x + leaf * 2, h * 0.86f + leaf / 2, paint)
            val r = min(room * 0.24f, 15f) * (0.45f + 0.55f * f.size)
            val petals = 5 + f.seed % 3
            for (p in 0 until petals) {
                val a = 2 * PI.toFloat() * p / petals + f.seed + sway * 0.02f
                paint.color = INK
                c.drawCircle(hx + cos(a) * r, top + sin(a) * r, r * 0.66f + 1.6f, paint)
            }
            for (p in 0 until petals) {
                val a = 2 * PI.toFloat() * p / petals + f.seed + sway * 0.02f
                paint.color = f.color
                c.drawCircle(hx + cos(a) * r, top + sin(a) * r, r * 0.66f, paint)
            }
            paint.color = if (f.color == noteColor(64)) rgb("#ff9130") else rgb("#ffe27a")
            c.drawCircle(hx, top, r * 0.62f, paint)
            paint.color = INK
            c.drawCircle(hx - r * 0.2f, top - r * 0.06f, r * 0.09f, paint)
            c.drawCircle(hx + r * 0.2f, top - r * 0.06f, r * 0.09f, paint)
        }
        sparks.draw(c, dt)
    }
}

/** A penguin for every white key: it jumps when its key is played. */
private class Dance : Visual() {
    private class Dancer(val midi: Int) {
        var jump = 0f
        var speed = 0f
        var held = false
    }

    private var dancers = emptyList<Dancer>()
    private val sparks = Sparks()
    private var tint = rgb("#8a50d8")
    private var time = 0f

    private fun crew() {
        if (dancers.map { it.midi } != keyboard.white.toList()) dancers = keyboard.white.map { Dancer(it) }
    }

    override fun on(midi: Int, x: Float) {
        crew()
        tint = noteColor(midi)
        for (d in dancers) if (d.midi == midi || isBlack(midi) && abs(d.midi - midi) == 1) {
            d.speed = 3.6f
            d.held = true
        }
        sparks.burst(x, h * 0.35f, tint, 10, 90f)
    }

    override fun off(midi: Int) = dancers.forEach { if (abs(it.midi - midi) <= 1) it.held = false }

    override fun draw(c: Canvas, dt: Float) {
        crew()
        time += dt
        sky(c, rgb("#2a1650"), rgb("#6a2f8f"))
        // Two spotlights and the dance floor
        paint.color = withAlpha(tint, 0.3f)
        for (s in 0..1) {
            val x = w * (0.25f + 0.5f * s)
            val aim = x + sin(time * (0.9f + 0.3f * s) + s * 2) * w * 0.2f
            val p = Path()
            p.moveTo(x - 6, 0f); p.lineTo(x + 6, 0f); p.lineTo(aim + w * 0.11f, h); p.lineTo(aim - w * 0.11f, h); p.close()
            c.drawPath(p, paint)
        }
        val floor = h * 0.8f
        for (i in 0 until 24) {
            paint.color = withAlpha(noteColor(60 + WHITES[(i + (time * 2).toInt()) % 7]), if (i % 2 == 0) 0.55f else 0.35f)
            c.drawRect(i * w / 24, floor, (i + 1) * w / 24, h, paint)
        }
        val unit = w / keyboard.whites
        val size = min(unit * 1.05f, h * 0.56f)
        val ink = Ink(c)
        for ((i, d) in dancers.withIndex()) {
            d.speed -= dt * 11
            d.jump = maxOf(0f, d.jump + d.speed * dt * 1.4f)
            if (d.jump == 0f) d.speed = if (d.held) 2f else 0f
            val lift = min(1f, d.jump) * h * 0.34f
            c.save()
            c.translate((i + 0.5f) * unit, floor + size * 0.1f - lift)
            c.rotate(if (d.jump > 0) sin(time * 14 + i) * 9 else sin(time * 2.4f + i) * 2.5f)
            val k = size / 120f
            c.scale(k, k)
            c.translate(-60f, -114f)
            ink.tasto(wings = min(1f, d.jump * 2.4f), tie = noteColor(d.midi), baton = false)
            c.restore()
        }
        sparks.draw(c, dt)
    }
}

/** The notes that are played, written on a staff that moves along. */
private class Notes : Visual() {
    private class Written(val midi: Int, var x: Float)

    private val all = ArrayList<Written>()
    private val staff = Staff()
    private var quiet = 1f

    override fun on(midi: Int, x: Float) {
        val last = all.lastOrNull()
        // Notes played together stand above each other, quick ones line up behind the edge.
        val at = if (last == null) w - 50 else if (quiet < 0.06f) last.x else maxOf(w - 50, last.x + 36)
        if (all.none { it.midi == midi && it.x == at }) all.add(Written(midi, at))
        quiet = 0f
    }

    override fun draw(c: Canvas, dt: Float) {
        c.drawColor(rgb("#fffdf5"))
        staff.place(w, h, keyboard)
        staff.lines(c, 0f, w)
        quiet += dt
        // The faster the music, the faster the paper moves.
        val speed = 42 + maxOf(0f, (all.lastOrNull()?.x ?: 0f) - (w - 50)) * 5
        all.forEach { it.x -= dt * speed }
        all.removeAll { it.x < 74 }
        for (n in all) staff.note(c, n.midi, n.x, noteColor(n.midi), min(1f, (n.x - 74) / 30f), Store.names != "off")
        paint.color = rgb("#fffdf5")
        c.drawRect(0f, 0f, 14f, h, paint)
        staff.clef(c, 22f)
    }
}

/** Five lines with a treble clef. Notes below or above get lines of their own. */
class Staff {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gap = 14f
    private var bottom = 100f

    /** Makes the staff as large as it can be with room for all notes of the keyboard. */
    fun place(w: Float, h: Float, keyboard: Keyboard) {
        val low = min(step(keyboard.low), -2) - 4
        val high = maxOf(step(keyboard.high), 8) + 3
        gap = min(h / (high - low) * 2f, h / 7.5f)
        val used = (high - low) * gap / 2
        bottom = h - (h - used) / 2 + low * gap / 2
    }

    /** How many places a note stands above the lowest line (E). */
    private fun step(midi: Int): Int {
        // Black keys are written as sharps, except B flat.
        val m = if (!isBlack(midi)) midi else if (Math.floorMod(midi, 12) == 10) midi + 1 else midi - 1
        return Math.floorDiv(m, 12) * 7 + WHITES.indexOf(Math.floorMod(m, 12)) - (5 * 7 + 2)
    }

    private fun y(step: Int) = bottom - step * gap / 2

    fun lines(c: Canvas, from: Float, to: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = rgb("#4a4458")
        for (i in 0..4) c.drawLine(from, y(i * 2), to, y(i * 2), paint)
        paint.style = Paint.Style.FILL
    }

    /** The clef curls around the line of G. */
    fun clef(c: Canvas, x: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = INK
        c.save()
        c.translate(x + gap * 0.3f, y(2))
        val k = gap / 11.5f
        c.scale(k, k)
        paint.strokeWidth = 2.8f
        c.drawPath(Svg.path("M13 2C11 -3 4 -2 4.500 3C5 9 15 11 20 5C25 -2 20 -11 12 -11C2 -11 -4 -2 -1 7C3 17 20 17 25 7"), paint)
        c.drawPath(Svg.path("M-1 3C-3 -10 20 -20 20 -36C20 -44 15 -47 12 -41C8 -32 13 -12 16 10C18 22 12 27 7 24"), paint)
        paint.style = Paint.Style.FILL
        c.drawCircle(7.5f, 21.5f, 3.4f, paint)
        c.restore()
    }

    fun note(c: Canvas, midi: Int, x: Float, color: Int, alpha: Float, name: Boolean) {
        val s = step(midi)
        val cy = y(s)
        val r = gap * 0.62f
        paint.color = withAlpha(rgb("#4a4458"), alpha)
        paint.strokeWidth = 2f
        var l = -2
        while (l >= s) {
            c.drawLine(x - r * 1.7f, y(l), x + r * 1.7f, y(l), paint); l -= 2
        }
        l = 10
        while (l <= s) {
            c.drawLine(x - r * 1.7f, y(l), x + r * 1.7f, y(l), paint); l += 2
        }
        val ink = withAlpha(INK, alpha)
        paint.color = ink
        paint.strokeWidth = 3f
        val up = s < 4
        if (up) c.drawLine(x + r, cy, x + r, cy - gap * 3, paint) else c.drawLine(x - r, cy, x - r, cy + gap * 3, paint)
        c.save()
        c.rotate(-18f, x, cy)
        c.drawOval(x - r * 1.25f, cy - r * 0.95f, x + r * 1.25f, cy + r * 0.95f, paint)
        paint.color = withAlpha(color, alpha)
        c.drawOval(x - r * 1.25f + 2.4f, cy - r * 0.95f + 2.4f, x + r * 1.25f - 2.4f, cy + r * 0.95f - 2.4f, paint)
        c.restore()
        paint.typeface = Look.HEAVY
        paint.textAlign = Paint.Align.CENTER
        paint.color = ink
        if (isBlack(midi)) {
            paint.textSize = gap * 1.9f
            c.drawText(if (Math.floorMod(midi, 12) == 10) "♭" else "♯", x - r * 2.3f, cy + gap * 0.65f, paint)
        }
        if (name) {
            paint.textSize = 13f
            c.drawText(NoteNames.of(midi, Store.noteNames), x, if (up) cy + r + 15 else cy - r - 6, paint)
        }
    }
}
