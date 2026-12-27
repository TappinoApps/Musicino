package ch.piantino.app

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Something Tasto says, in German, French or English. */
class Line(val text: String, val lang: String = "de")

/** Tasto's voice: the device's text-to-speech reads what he says. */
object Voice {
    private lateinit var app: Context
    private var tts: TextToSpeech? = null
    private var ready = false
    private var token = 0
    private val main = Handler(Looper.getMainLooper())

    /** Last problem of the device voice, for the parents' area. */
    var error = ""
        private set

    fun init(context: Context) {
        app = context.applicationContext
    }

    private fun ensure(then: () -> Unit) {
        if (tts != null) {
            if (ready) then()
            return
        }
        tts = TextToSpeech(app) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (!ready) error = "Die Sprachausgabe startet nicht."
            main.post(then)
        }
    }

    fun speak(text: String) = speak(listOf(Line(text)))

    /** Says [lines], stopping whatever Tasto was saying. [force] speaks even when reading aloud is off (voice test). */
    fun speak(lines: List<Line>, force: Boolean = false) {
        if (!force && !Store.voice) return
        hush()
        val my = token
        ensure { if (my == token) say(lines) }
    }

    private fun say(lines: List<Line>) {
        val t = tts ?: return
        if (!ready) return
        t.setSpeechRate(Store.rate + 0.05f)
        t.setPitch(1.15f)
        for ((i, line) in lines.withIndex()) {
            val ok = t.setLanguage(when (line.lang) {
                "fr" -> Locale.FRANCE
                "en" -> Locale.UK
                else -> Locale.GERMANY
            })
            if (ok == TextToSpeech.LANG_MISSING_DATA || ok == TextToSpeech.LANG_NOT_SUPPORTED) {
                // Without a voice for the language, the word is only shown as text.
                if (line.lang != "de") continue
                error = "Auf diesem Gerät fehlt die deutsche Stimme."
            }
            t.speak(line.text, TextToSpeech.QUEUE_ADD, null, "piantino-$token-$i")
        }
    }

    /** Stops speaking. */
    fun hush() {
        token++
        if (ready) tts?.stop()
    }

    /** Whether the device voice can speak German. */
    fun germanStatus(result: (String) -> Unit) = ensure {
        val ok = if (ready) tts?.isLanguageAvailable(Locale.GERMANY) ?: -2 else -2
        result("Sprachausgabe von Android: " + when {
            !ready -> "startet nicht"
            ok >= TextToSpeech.LANG_AVAILABLE -> "Deutsch ist bereit"
            else -> "die deutsche Stimme fehlt"
        })
    }

    fun installVoice(context: Context) {
        try {
            context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        }
    }
}
