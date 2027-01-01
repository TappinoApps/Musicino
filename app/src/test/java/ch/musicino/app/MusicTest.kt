package ch.musicino.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

class MusicTest {
    private val rate = 48000

    @Test
    fun barsAreFull() {
        for (s in Songs.ALL) {
            val bars = s.score.split("|").map { bar ->
                bar.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.sumOf { it.substringAfter(":", "1").toDouble() }
            }.filter { it > 0 }
            for (i in 1 until bars.size - 1) assertEquals("${s.key} bar $i of ${s.score}", s.beats, bars[i], 1e-9)
            assertTrue(s.key, bars.first() <= s.beats && bars.last() <= s.beats)
        }
    }

    @Test
    fun everyNoteHasItsSyllable() {
        for (s in Songs.ALL) if (s.lyrics.isNotEmpty())
            assertEquals(s.key, s.notes.size, s.lyrics.split(Regex("\\s+")).count { it != "/" })
    }

    @Test
    fun everyLanguageHasItsSongsAndNames() {
        try {
            for (pt in listOf(false, true)) {
                Lang.pt = pt
                assertEquals(Songs.list.size, Songs.list.map { it.key }.toSet().size)
                for (s in Songs.list) assertTrue(s.key, Songs.byKey(s.key) === s)
                assertTrue(Songs.list.zipWithNext().all { (a, b) -> a.level <= b.level })
            }
            assertEquals("Ré", NoteNames.of(62, "do"))
            assertEquals("Brilha, brilha, estrelinha", Songs.byKey("star").title)
            assertEquals("que o", Songs.byKey("tomcat").notes.first { ' ' in it.syllable }.syllable)
        } finally {
            Lang.pt = false
        }
        assertEquals("Re", NoteNames.of(62, "do"))
        assertEquals("Funkel, funkel, kleiner Stern", Songs.byKey("star").title)
    }

    @Test
    fun keyboardsCoverTheSongs() {
        for (s in Songs.ALL) for (whites in listOf(8, 10, 15)) {
            val k = Keyboard.covering(s.lowest, s.highest, whites)
            assertTrue(s.key, s.notes.all { it.midi in k })
            assertTrue("${s.key}: ${k.whites}", k.whites <= maxOf(whites, 12))
        }
        val k = Keyboard(60, 8)
        assertEquals(72, k.high)
        assertEquals(0.5f, k.center(60), 0f)
        assertEquals(7.5f, k.center(72), 0f)
        assertTrue(k.center(61) in 0.8f..1.1f)
    }

    /** The loudest pitch near [f], from the correlation with sine and cosine. */
    private fun pitch(d: FloatArray, from: Int, n: Int, f: Double): Double {
        var best = 0.0
        var at = 0.0
        for (cents in -60..60 step 2) {
            val hz = f * 2.0.pow(cents / 1200.0)
            var a = 0.0
            var b = 0.0
            for (i in 0 until n) {
                val w = 0.5 - 0.5 * cos(2 * PI * i / n)
                val p = 2 * PI * hz * i / rate
                a += d[from + i] * w * sin(p); b += d[from + i] * w * cos(p)
            }
            val e = a * a + b * b
            if (e > best) {
                best = e; at = cents.toDouble()
            }
        }
        return at
    }

    @Test
    fun instrumentsAreInTune() {
        for (key in Instruments.KEYS - "drums" - "cat") for (midi in listOf(55, 60, 69, 79)) {
            val s = Synth.render(key, midi, rate)
            val f = Synth.freq(if (key == "musicbox") midi + 12 else midi)
            val n = minOf(s.data.size - 2000, 30000)
            val c = pitch(s.data, 2000, n, f)
            assertTrue("$key $midi is off by $c cents", abs(c) <= 10)
        }
    }

    @Test
    fun soundsAreCleanAndLoopsHaveNoSeam() {
        for (key in Instruments.KEYS) for (midi in 55..84) {
            val s = Synth.render(key, midi, rate)
            assertTrue("$key $midi", s.data.all { it.isFinite() && abs(it) <= 1f })
            assertTrue("$key $midi is silent", s.data.maxOf { abs(it) } > 0.15f)
            if (s.loops) {
                val step = (s.loopStart until s.data.size - 1).maxOf { abs(s.data[it + 1] - s.data[it]) }
                val seam = abs(s.data[s.loopStart] - s.data.last())
                assertTrue("$key $midi: seam $seam, step $step", seam <= step * 1.3f)
            }
        }
    }

    @Test
    fun mixerPlaysAndFallsSilent() {
        val m = Mixer(rate)
        val organ = Synth.render("organ", 60, rate)
        val ids = List(12) { m.start(organ) }
        val buf = FloatArray(480)
        repeat(200) {
            m.render(buf, 480)
            assertTrue(buf.all { abs(it) < 1f })
        }
        assertTrue(buf.any { abs(it) > 0.1f })
        ids.forEach { m.release(it) }
        repeat(20) { m.render(buf, 480) }
        assertTrue(buf.all { it == 0f })
    }

    @Test
    fun waitingSongWaits() {
        val run = SongRun(Songs.byKey("duck"), Way.WAIT, 1f)
        repeat(600) { run.tick(0.016) }
        assertEquals(0.0, run.time, 0.0)
        assertTrue(run.waiting)
        assertNull(run.press(62))
        for (n in run.song.notes) assertNotNull(run.press(n.midi))
        repeat(400) { run.tick(0.016) }
        assertTrue(run.finished)
        assertEquals(1, run.wrong)
        assertEquals(3, run.stars)
    }

    @Test
    fun songInTimeCountsHitsAndMisses() {
        for (s in Songs.ALL) {
            val good = SongRun(s, Way.BEAT, 1f)
            var i = 0
            while (!good.finished) {
                good.tick(0.016)
                while (i < s.notes.size && good.time >= s.notes[i].start) assertNotNull("${s.key} $i", good.press(s.notes[i++].midi))
            }
            assertEquals(s.key, 3, good.stars)
            assertEquals(s.key, s.notes.size, good.hits)
        }
        val idle = SongRun(Songs.byKey("joy"), Way.BEAT, 1f)
        while (!idle.finished) idle.tick(0.016)
        assertEquals(0, idle.hits)
        assertEquals(1, idle.stars)
    }

    /** In a song with an upbeat the metronome follows the bars, not the first note. */
    @Test
    fun metronomeFollowsTheBars() {
        for (s in Songs.ALL) {
            val first = s.score.substringBefore("|").trim().split(Regex("\\s+")).sumOf { it.substringAfter(":", "1").toDouble() }
            val upbeat = if (first < s.beats) first else 0.0
            val run = SongRun(s, Way.BEAT, 1f)
            var strong = 0
            run.onBeat = { b ->
                if (b >= 0 && b % s.beats.toInt() == 0) {
                    assertEquals("${s.key}, bar ${strong + 1}", upbeat + strong * s.beats, run.time, 0.05)
                    strong++
                }
            }
            while (!run.finished) run.tick(0.016)
            assertTrue(s.key, strong > 3)
        }
    }

    @Test
    fun listeningPlaysEveryNoteAndLetsItGo() {
        val run = SongRun(Songs.byKey("rose"), Way.LISTEN, 1f)
        var on = 0
        var off = 0
        run.onKey = { _, down -> if (down) on++ else off++ }
        while (!run.finished) run.tick(0.016)
        assertEquals(run.song.notes.size, on)
        assertEquals(on, off)
    }

    /** `-Pwav=folder` writes a scale of every instrument, to listen to. */
    @Test
    fun writeWavs() {
        val dir = System.getProperty("musicino.wav").orEmpty().ifEmpty { return }
        for (key in Instruments.KEYS) {
            val m = Mixer(rate)
            val scale = listOf(60, 62, 64, 65, 67, 69, 71, 72)
            val out = ArrayList<Float>()
            val buf = FloatArray(rate / 100)
            for (midi in scale) {
                val id = m.start(Synth.render(key, midi, rate))
                repeat(40) { m.render(buf, buf.size); buf.forEach { out.add(it) } }
                m.release(id)
            }
            repeat(60) { m.render(buf, buf.size); buf.forEach { out.add(it) } }
            val b = ByteBuffer.allocate(44 + out.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            b.put("RIFF".toByteArray()).putInt(36 + out.size * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
                .putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(out.size * 2)
            out.forEach { b.putShort((it * 32000).toInt().toShort()) }
            File(dir, "$key.wav").writeBytes(b.array())
        }
    }
}
