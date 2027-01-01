package ch.musicino.app

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Something Tasto says, in the language of the app, in French or English. */
class Line(val text: String, val lang: String = Lang.code)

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
            if (!ready) error = tr("Die Sprachausgabe startet nicht.", "A voz do aparelho não inicia.")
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
                else -> locale
            })
            if (ok == TextToSpeech.LANG_MISSING_DATA || ok == TextToSpeech.LANG_NOT_SUPPORTED) {
                // Without a voice for the language, the word is only shown as text.
                if (line.lang != Lang.code) continue
                error = tr("Auf diesem Gerät fehlt die deutsche Stimme.", "Falta a voz em português neste aparelho.")
            }
            t.speak(line.text, TextToSpeech.QUEUE_ADD, null, "musicino-$token-$i")
        }
    }

    /** Stops speaking. */
    fun hush() {
        token++
        if (ready) tts?.stop()
    }

    private val locale get() = if (Lang.pt) Locale.forLanguageTag("pt-BR") else Locale.GERMANY

    /** Whether the device voice can speak the language of the app. */
    fun status(result: (String) -> Unit) = ensure {
        val ok = if (ready) tts?.isLanguageAvailable(locale) ?: -2 else -2
        result(tr("Sprachausgabe von Android: ", "Voz do Android: ") + when {
            !ready -> tr("startet nicht", "não inicia")
            ok >= TextToSpeech.LANG_AVAILABLE -> tr("Deutsch ist bereit", "o português está pronto")
            else -> tr("die deutsche Stimme fehlt", "falta a voz em português")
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
