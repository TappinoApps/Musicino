package ch.piantino.app

import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * One note of an instrument, ready to play. With a loop the note sounds as long as the key is held;
 * without one it dies away by itself. [release] is how long it takes to fall silent once the key is let go, in seconds.
 */
class Sample(val data: FloatArray, val loopStart: Int, val release: Float) {
    val loops get() = loopStart >= 0
}

/** Computes the sound of every instrument, so the app needs no recordings. No Android in here: the tests run on the JVM. */
object Synth {
    /** What the drum keys play, by pitch class (C, C sharp, D ...). */
    val DRUMS = listOf("Pauke", "Klatschen", "Trommel", "Holzblock", "Tiefe Trommel", "Hohe Trommel", "Tamburin", "Hi-Hat", "Triangel", "Becken", "Rassel", "Kuhglocke")

    fun freq(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    fun render(key: String, midi: Int, rate: Int): Sample {
        val f = freq(midi)
        return when (key) {
            "musicbox" -> bars(freq(midi + 12), rate, 2.4, doubleArrayOf(1.0, 2.76, 5.4, 8.9), doubleArrayOf(1.0, 0.35, 0.18, 0.06), 0.9)
            "xylophone" -> bars(f, rate, 0.9, doubleArrayOf(1.0, 3.0, 6.1, 10.2), doubleArrayOf(1.0, 0.4, 0.15, 0.06), 0.22, knock = 0.25)
            "guitar" -> guitar(f, rate, midi)
            "violin" -> held(f, rate, attack = 0.09, vibrato = 0.004, release = 0.12f) { h, hz -> formant(hz, 500.0, 300.0) * 0.9 / h + 0.45 / h + formant(hz, 2800.0, 900.0) * 0.35 / sqrt(h.toDouble()) }
            "flute" -> held(f, rate, attack = 0.06, vibrato = 0.003, breath = 0.05, release = 0.1f) { h, _ -> doubleArrayOf(1.0, 0.32, 0.12, 0.04, 0.02).getOrElse(h - 1) { 0.0 } }
            "trumpet" -> held(f, rate, attack = 0.03, vibrato = 0.0015, bright = 0.012, release = 0.08f) { h, hz -> (0.35 + formant(hz, 1300.0, 900.0)) / h.toDouble().pow(0.55) * exp(-hz / 5200) }
            "organ" -> held(f, rate, attack = 0.012, vibrato = 0.0, release = 0.09f) { h, _ -> mapOf(1 to 1.0, 2 to 0.8, 3 to 0.4, 4 to 0.5, 6 to 0.2, 8 to 0.25)[h] ?: 0.0 }
            "accordion" -> held(f, rate, attack = 0.05, vibrato = 0.0, beat = 5, release = 0.09f) { h, hz -> 1.0 / h.toDouble().pow(0.85) * exp(-hz / 4200) }
            "space" -> held(f, rate, attack = 0.12, vibrato = 0.006, beat = 2, sweep = true, release = 0.45f) { h, _ -> 1.0 / h }
            "cat" -> cat(f, rate)
            "drums" -> drum(midi, rate)
            else -> piano(f, rate, midi)
        }
    }

    // ---------- Building blocks ----------

    /** Adds one sine that dies away; [tau] is the time it takes to fall to about a third. Computed by rotation, which is much faster than sin(). */
    private fun ring(out: FloatArray, hz: Double, amp: Double, tau: Double, rate: Int, phase: Double = 0.0) {
        if (hz > rate * 0.45) return
        val w = 2 * PI * hz / rate
        val k = exp(-1.0 / (tau * rate))
        val c = kotlin.math.cos(w) * k
        val s = sin(w) * k
        var x = kotlin.math.cos(phase) * amp
        var y = sin(phase) * amp
        for (i in out.indices) {
            out[i] += y.toFloat()
            val nx = x * c - y * s
            y = x * s + y * c
            x = nx
        }
    }

    private fun noise(out: FloatArray, amp: Double, tau: Double, rate: Int, smooth: Double = 0.0, seed: Int = 1, from: Int = 0) {
        val r = Random(seed)
        var low = 0.0
        for (i in from until out.size) {
            low += (r.nextDouble() * 2 - 1 - low) * (1 - smooth)
            out[i] += (low * amp * exp(-(i - from).toDouble() / (tau * rate))).toFloat()
        }
    }

    private fun formant(hz: Double, center: Double, width: Double): Double {
        val d = (hz - center) / width
        return exp(-d * d)
    }

    /** Brings every note to about the same loudness, takes the click off its start and lets a dying note end in silence. */
    private fun finish(d: FloatArray, rate: Int, loopStart: Int, release: Float): Sample {
        val n = min(d.size, (rate * 0.35).toInt())
        // Of a looped note the loudness of the loop counts, not the slow start.
        val from = if (loopStart >= 0) loopStart else 0
        var sum = 0.0
        for (i in from until min(d.size, from + n)) sum += d[i] * d[i]
        val peak = d.maxOf { abs(it) }.toDouble()
        val gain = min(0.2 / max(1e-6, sqrt(sum / n)), 0.95 / max(1e-6, peak)).toFloat()
        for (i in d.indices) d[i] *= gain
        val fadeIn = (rate * 0.0015).toInt()
        for (i in 0 until min(fadeIn, d.size)) d[i] *= i.toFloat() / fadeIn
        if (loopStart < 0) {
            val fadeOut = min(d.size, (rate * 0.08).toInt())
            for (i in 0 until fadeOut) d[d.size - 1 - i] *= i.toFloat() / fadeOut
        }
        return Sample(d, loopStart, release)
    }

    // ---------- Notes that die away ----------

    private fun piano(f: Double, rate: Int, midi: Int): Sample {
        val out = FloatArray((rate * 3.2).toInt())
        val stiff = 0.0003 * 2.0.pow((midi - 60) / 14.0)
        val long = 1.9 * 2.0.pow((60 - midi) / 18.0)
        for (h in 1..18) {
            val hz = f * h * sqrt(1 + stiff * h * h)
            // The hammer strikes at an eighth of the string, which weakens every eighth partial.
            val amp = (0.12 + abs(sin(PI * h / 8.2))) / h.toDouble().pow(1.25) * exp(-hz / 5500)
            val tau = long / (1 + 0.28 * (h - 1))
            ring(out, hz, amp * 0.6, tau * 0.35, rate)
            ring(out, hz * 1.0004, amp * 0.4, tau * 1.3, rate, 0.3)
        }
        noise(out, 0.12, 0.012, rate, 0.85)
        return finish(out, rate, -1, 0.14f)
    }

    private fun bars(f: Double, rate: Int, seconds: Double, ratios: DoubleArray, amps: DoubleArray, tau: Double, knock: Double = 0.03): Sample {
        val out = FloatArray((rate * seconds).toInt())
        for (i in ratios.indices) ring(out, f * ratios[i], amps[i], tau / (1 + i * 1.6), rate)
        noise(out, knock, 0.006, rate, 0.6)
        return finish(out, rate, -1, 0.5f)
    }

    /** A plucked string (Karplus-Strong): a burst of noise runs around a loop and gets softer each time. */
    private fun guitar(f: Double, rate: Int, midi: Int): Sample {
        val out = FloatArray((rate * 2.6).toInt())
        val period = rate / f - 0.5
        val n = period.toInt()
        // What is missing to a whole number of samples, made up by an allpass filter: keeps the string in tune.
        val frac = period - n
        val c = (1 - frac) / (1 + frac)
        val line = DoubleArray(n)
        val r = Random(midi)
        var soft = 0.0
        for (i in 0 until n) {
            soft += (r.nextDouble() * 2 - 1 - soft) * 0.5
            line[i] = soft
        }
        // The string is plucked at a fifth of its length.
        val pick = max(1, n / 5)
        val plucked = DoubleArray(n) { line[it] - line[(it + pick) % n] * 0.8 }
        val mean = plucked.average()
        for (i in 0 until n) line[i] = plucked[i] - mean
        val loss = 0.001.pow(1 / (f * (2.8 * 2.0.pow((60 - midi) / 24.0))))
        var last = 0.0
        var apIn = 0.0
        var apOut = 0.0
        var p = 0
        for (i in out.indices) {
            val v = line[p]
            out[i] = v.toFloat()
            val avg = (v + last) * 0.5 * loss
            last = v
            val y = c * avg + apIn - c * apOut
            apIn = avg
            apOut = y
            line[p] = y
            p = if (p + 1 == n) 0 else p + 1
        }
        return finish(out, rate, -1, 0.2f)
    }

    /** "Miau": a voice whose mouth opens and closes again. */
    private fun cat(f: Double, rate: Int): Sample {
        val seconds = 0.85
        val out = FloatArray((rate * seconds).toInt())
        val count = min(28, (rate * 0.4 / f).toInt())
        val amps = DoubleArray(count + 1)
        val next = DoubleArray(count + 1)
        fun mix(a: Double, b: Double, t: Double) = a + (b - a) * t.coerceIn(0.0, 1.0)
        fun mouth(t: Double, into: DoubleArray) {
            val f1 = if (t < 0.4) mix(380.0, 1000.0, (t - 0.12) / 0.28) else mix(1000.0, 430.0, (t - 0.45) / 0.4)
            val f2 = if (t < 0.4) mix(2500.0, 1700.0, (t - 0.12) / 0.28) else mix(1700.0, 850.0, (t - 0.45) / 0.4)
            for (h in 1..count) {
                val hz = f * h
                into[h] = (0.06 + formant(hz, f1, 260.0) + 0.7 * formant(hz, f2, 330.0) + 0.15 * formant(hz, 3500.0, 500.0)) / h.toDouble().pow(0.4)
            }
        }
        val block = 128
        var phase = 0.0
        mouth(0.0, next)
        for (i in out.indices) {
            val t = i.toDouble() / out.size
            if (i % block == 0) {
                next.copyInto(amps)
                mouth((i + block).toDouble() / out.size, next)
            }
            val k = (i % block).toDouble() / block
            val bend = 1 - 0.09 * exp(-t / 0.05) - 0.05 * max(0.0, (t - 0.75) / 0.25) + 0.004 * sin(2 * PI * 6 * t * seconds)
            phase += f * bend / rate
            phase -= phase.toInt()
            var v = 0.0
            for (h in 1..count) v += (amps[h] + (next[h] - amps[h]) * k) * wave(phase * h)
            out[i] = (v * min(1.0, t / 0.08) * min(1.0, (1 - t) / 0.3)).toFloat()
        }
        return finish(out, rate, -1, 0.25f)
    }

    private fun drum(midi: Int, rate: Int): Sample {
        fun buf(s: Double) = FloatArray((rate * s).toInt())

        /** A drum skin: its pitch falls quickly after the hit. */
        fun skin(out: FloatArray, hz: Double, drop: Double, tau: Double, amp: Double = 1.0) {
            var ph = 0.0
            for (i in out.indices) {
                val t = i.toDouble() / rate
                ph += hz * (1 + drop * exp(-t / 0.03)) / rate
                out[i] += (sin(2 * PI * ph) * amp * exp(-t / tau)).toFloat()
            }
        }

        /** Removes the low part, for cymbals and shakers. */
        fun hiss(out: FloatArray, times: Int = 2) = repeat(times) {
            var last = 0f
            for (i in out.indices) {
                val v = out[i]; out[i] = v - last; last = v
            }
        }

        val out: FloatArray
        when (Math.floorMod(midi, 12)) {
            0 -> { out = buf(0.6); skin(out, 58.0, 2.2, 0.16); noise(out, 0.25, 0.004, rate, 0.5) }
            1 -> { out = buf(0.35); for (k in 0..2) noise(out, 0.7, 0.006, rate, 0.45, k + 5, (rate * 0.011 * k).toInt()); noise(out, 0.8, 0.05, rate, 0.45, 9, (rate * 0.033).toInt()) }
            2 -> { out = buf(0.4); skin(out, 185.0, 0.6, 0.07, 0.7); noise(out, 0.7, 0.075, rate, 0.15) }
            3 -> { out = buf(0.2); ring(out, 1150.0, 1.0, 0.018, rate); ring(out, 1720.0, 0.5, 0.012, rate) }
            4 -> { out = buf(0.7); skin(out, 105.0, 0.7, 0.18); noise(out, 0.15, 0.01, rate, 0.6) }
            5 -> { out = buf(0.6); skin(out, 185.0, 0.6, 0.14); noise(out, 0.15, 0.01, rate, 0.6) }
            6 -> { out = buf(0.4); noise(out, 0.5, 0.07, rate); hiss(out); for (z in listOf(5200.0, 6900.0, 8300.0)) ring(out, z, 0.4, 0.09, rate) }
            7 -> { out = buf(0.15); noise(out, 0.5, 0.028, rate); hiss(out, 3) }
            8 -> { out = buf(2.0); for ((z, a) in listOf(2950.0 to 1.0, 5130.0 to 0.6, 7420.0 to 0.4)) ring(out, z, a, 0.5, rate) }
            9 -> { out = buf(1.8); noise(out, 0.6, 0.42, rate); hiss(out); for (z in listOf(3170.0, 4390.0, 5570.0, 7210.0)) ring(out, z, 0.12, 0.35, rate) }
            10 -> { out = buf(0.22); noise(out, 0.6, 0.045, rate); hiss(out, 2) }
            else -> { out = buf(0.5); for (h in listOf(1, 3, 5)) { ring(out, 562.0 * h, 0.7 / h, 0.09, rate); ring(out, 845.0 * h, 0.7 / h, 0.09, rate) } }
        }
        return finish(out, rate, -1, 1.5f)
    }

    // ---------- Notes that sound as long as the key is held ----------

    private const val TABLE = 8192
    private val SINE = FloatArray(TABLE + 1) { sin(2 * PI * it / TABLE).toFloat() }

    /** The sine of [turns] full turns. */
    private fun wave(turns: Double): Double {
        val x = (turns - kotlin.math.floor(turns)) * TABLE
        val i = x.toInt()
        val a = SINE[i]
        return a + (SINE[min(i + 1, TABLE)] - a) * (x - i)
    }

    /**
     * An attack, then a loop of about a second. Every part of the sound makes a whole number of turns in the loop
     * (the partials, the vibrato, the beating of [beat] second reeds and the breath noise), so the loop has no seam.
     */
    private fun held(
        f: Double, rate: Int, attack: Double, vibrato: Double, breath: Double = 0.0, beat: Int = 0,
        bright: Double = 0.0, sweep: Boolean = false, release: Float, amp: (Int, Double) -> Double,
    ): Sample {
        val turns = f.roundToInt()
        val loop = (turns * rate / f).roundToInt()
        val start = (rate * 0.4).toInt()
        val out = FloatArray(start + loop)
        val vib = 5
        val depth = vibrato * f / (2 * PI * vib)
        val phases = DoubleArray(out.size) {
            val t = it.toDouble() / loop
            val on = min(1.0, it.toDouble() / start)
            turns * t + depth * on * wave(vib * t)
        }
        for (h in 1..24) {
            val hz = f * h
            if (hz > rate * 0.42) break
            val a = amp(h, hz)
            if (a < 0.002) continue
            for (i in out.indices) {
                val p = phases[i] * h
                var v = wave(p + h * 0.17)
                if (beat > 0) v = (v + wave(p + beat * min(h, 3) * i.toDouble() / loop)) * 0.6
                if (sweep && h > 1) v *= 0.55 + 0.45 * wave(i.toDouble() / loop - h * 0.06)
                val rise = if (bright > 0) 1 - exp(-i / (rate * (0.008 + bright * h))) else 1.0
                out[i] += (v * a * rise).toFloat()
            }
        }
        if (breath > 0) {
            val r = Random(turns)
            val raw = FloatArray(loop) { (r.nextDouble() * 2 - 1).toFloat() }
            var low = 0.0
            // Twice around, so that the filter has settled and the end fits the beginning.
            for (round in 0..1) for (i in 0 until loop) {
                low += (raw[i] - low) * 0.25
                if (round == 1) raw[i] = low.toFloat()
            }
            for (i in out.indices) {
                val puff = 1 + 3 * exp(-i / (rate * 0.03))
                out[i] += (raw[Math.floorMod(i - start, loop)] * breath * puff).toFloat()
            }
        }
        val a = (attack * rate).toInt()
        for (i in 0 until a) {
            val t = i.toFloat() / a
            out[i] *= t * t * (3 - 2 * t)
        }
        return finish(out, rate, start, release)
    }
}

/** Mixes the notes that are sounding. Keys are pressed on one thread and [render] runs on another. */
class Mixer(private val rate: Int) {
    private class Ringing(val id: Int, val sample: Sample, val gain: Float) {
        var pos = 0
        var off = false
        var level = 1f
    }

    private class Command(val id: Int, val sample: Sample?, val gain: Float)

    private val queue = ConcurrentLinkedQueue<Command>()
    private val notes = ArrayList<Ringing>()
    private var nextId = 1

    /** Starts a note; the result is what [release] needs. */
    fun start(sample: Sample, gain: Float = 1f): Int {
        val id = nextId++
        queue.add(Command(id, sample, gain))
        return id
    }

    fun release(id: Int) {
        queue.add(Command(id, null, 0f))
    }

    /** Lets every note go. */
    fun releaseAll() {
        queue.add(Command(-1, null, 0f))
    }

    fun render(out: FloatArray, n: Int) {
        while (true) {
            val c = queue.poll() ?: break
            if (c.sample != null) {
                notes.add(Ringing(c.id, c.sample, c.gain))
                // More than any two hands can play: the oldest notes make room.
                if (notes.size > MAX) notes.firstOrNull { !it.off }?.off = true
            } else notes.forEach { if (c.id == -1 || it.id == c.id) it.off = true }
        }
        java.util.Arrays.fill(out, 0, n, 0f)
        val it = notes.iterator()
        while (it.hasNext()) {
            val v = it.next()
            val d = v.sample.data
            val fall = 1f / (v.sample.release * rate)
            var done = false
            for (i in 0 until n) {
                if (v.pos >= d.size) {
                    if (v.sample.loops) v.pos = v.sample.loopStart else {
                        done = true; break
                    }
                }
                if (v.off) {
                    v.level -= fall
                    if (v.level <= 0f) {
                        done = true; break
                    }
                }
                out[i] += d[v.pos++] * v.gain * v.level * v.level
            }
            if (done) it.remove()
        }
        for (i in 0 until n) out[i] = soft(out[i] * 0.62f)
    }

    /** Full chords are pressed together gently instead of being cut off. */
    private fun soft(x: Float): Float {
        val a = abs(x)
        if (a <= 0.6f) return x
        val y = 0.6f + 0.38f * (1f - exp(-(a - 0.6f) / 0.38f))
        return if (x < 0) -y else y
    }

    companion object {
        private const val MAX = 24
    }
}
