package ch.musicino.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.Process
import java.util.concurrent.Executors

/** Plays the notes: a thread of its own mixes them in small pieces, so a key sounds as soon as it is touched. */
object Engine {
    private var rate = 48000
    private var burst = 192
    private var mixer = Mixer(rate)

    @Volatile
    private var thread: Playing? = null

    /** The last moments of sound, for the wave picture. */
    val wave = FloatArray(2048)

    @Volatile
    private var wavePos = 0

    // The computed notes; only the instruments used last are kept.
    private val samples = LinkedHashMap<String, Array<Sample?>>(8, 0.75f, true)
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun init(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        rate = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()?.takeIf { it in 22050..96000 } ?: 48000
        burst = am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()?.coerceIn(64, 1024) ?: 192
        mixer = Mixer(rate)
    }

    fun start() {
        if (thread != null) return
        // A new mixer: what was still ringing on the last screen stays there.
        mixer = Mixer(rate)
        thread = Playing(mixer).also { it.start() }
    }

    fun stop() {
        main.removeCallbacksAndMessages(null)
        mixer.releaseAll()
        thread?.running = false
        thread = null
    }

    private class Playing(private val mixer: Mixer) : Thread("musicino-audio") {
        @Volatile
        var running = true

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(format)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .setBufferSizeInBytes(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT).coerceAtLeast(burst * 16))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                return
            }
            // As short as the device allows; every stutter makes the buffer a little longer.
            var size = track.setBufferSizeInFrames(burst * 3)
            var stutters = 0
            val buf = FloatArray(burst)
            try {
                track.play()
                while (running) {
                    mixer.render(buf, burst)
                    keep(buf)
                    if (track.write(buf, 0, burst, AudioTrack.WRITE_BLOCKING) < 0) break
                    val n = track.underrunCount
                    if (n > stutters) {
                        stutters = n
                        if (size < burst * 12) size = track.setBufferSizeInFrames(size + burst)
                    }
                }
                track.pause()
            } catch (_: IllegalStateException) {
            } finally {
                track.release()
            }
        }
    }

    private fun keep(buf: FloatArray) {
        var p = wavePos
        for (v in buf) {
            wave[p] = v
            p = (p + 1) and (wave.size - 1)
        }
        wavePos = p
    }

    /** Copies the newest sound into [out], oldest first. */
    fun snapshot(out: FloatArray) {
        val p = wavePos
        for (i in out.indices) out[i] = wave[(p - out.size + i) and (wave.size - 1)]
    }

    private fun set(instrument: String): Array<Sample?> = synchronized(samples) {
        samples.getOrPut(instrument) {
            while (samples.size >= 3) samples.remove(samples.keys.first())
            arrayOfNulls(128)
        }
    }

    private fun sample(instrument: String, midi: Int): Sample {
        val s = set(instrument)
        return s[midi] ?: Synth.render(instrument, midi, rate).also { s[midi] = it }
    }

    /** Computes the notes of an instrument ahead, so that no key has to wait for its sound. */
    fun prepare(instrument: String, keys: IntRange) {
        val middle = (keys.first + keys.last) / 2
        worker.execute { for (m in keys.sortedBy { kotlin.math.abs(it - middle) }) sample(instrument, m) }
    }

    /** Starts a note; the result lets it go again with [off]. */
    fun on(instrument: String, midi: Int, gain: Float = 1f): Int = mixer.start(sample(instrument, midi), gain)

    fun off(id: Int) = mixer.release(id)

    fun allOff() = mixer.releaseAll()

    /** A few notes one after the other: the pitch and when it starts, in milliseconds. */
    private fun tune(instrument: String, gain: Float, vararg notes: Pair<Int, Long>) {
        for ((midi, at) in notes) main.postDelayed({
            val id = on(instrument, midi, gain)
            main.postDelayed({ off(id) }, 260)
        }, at)
    }

    fun good() = tune("musicbox", 0.45f, 76 to 120, 79 to 210, 84 to 300)
    fun oops() = tune("xylophone", 0.5f, 55 to 80, 52 to 220)
    fun win() = tune("musicbox", 0.6f, 60 to 0, 64 to 120, 67 to 240, 72 to 360, 76 to 480, 79 to 600, 84 to 760)
    fun sample(instrument: String) = tune(instrument, 0.9f, 60 to 0, 64 to 180, 67 to 360, 72 to 540)
    fun click(strong: Boolean) {
        on("drums", 63, if (strong) 0.4f else 0.2f)
    }
}
