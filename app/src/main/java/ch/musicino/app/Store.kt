package ch.musicino.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** An age level: how many white keys the piano has and how much the games ask for. */
class Age(val key: String, val name: String, val sub: String, val color: Int, val low: Int, val whites: Int)

val AGES = listOf(
    Age("mini", "Mini", "3 bis 5 Jahre", rgb("#ff8a3d"), 60, 8),
    Age("kids", "Kinder", "6 bis 8 Jahre", rgb("#2fae62"), 60, 10),
    Age("pro", "Profis", "9 bis 12 Jahre", rgb("#2f7de1"), 60, 15),
    Age("adult", "Eltern", "Für Grosse", rgb("#8b5cf6"), 48, 22),
)

/** A sticker in the album: an instrument on a colored label. */
class Sticker(val key: String, val hue: Double)

/** A key of a recording, pressed or let go. */
class Tap(val at: Long, val midi: Int, val down: Boolean)

/** Everything the app remembers between visits, kept as JSON in the app's preferences. */
object Store {
    private const val PREFS = "musicino"
    private const val KEY = "state"
    private lateinit var appContext: Context

    val stickers = ArrayList<Sticker>()

    /** The best stars of every song ("song_…") and game ("quiz_…"). */
    val stars = HashMap<String, Int>()
    var age = "mini"
    var instrument = "piano"
    var visual = "bubbles"
    var speed = 1f
    var recording: List<Tap> = emptyList()
    var recordedWith = "piano"

    // Settings of the parents' area
    var voice = true
    var rate = 0.95f
    var names = "de"
    var colors = true
    var learn = ""
    var theme = "" // "" follows the phone, "light" or "dark"
    var limit = 0 // minutes a day, 0 is unlimited

    private var dayDate = ""
    private var daySeconds = 0
    private var dayUnlocked = false

    fun load(context: Context) {
        appContext = context.applicationContext
        val raw = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        try {
            val j = JSONObject(raw)
            j.optJSONArray("stickers")?.let { a ->
                for (i in 0 until a.length()) a.getJSONObject(i).let { stickers.add(Sticker(it.optString("k"), it.optDouble("h", 50.0))) }
            }
            j.optJSONObject("stars")?.let { b -> b.keys().forEach { stars[it] = b.getInt(it) } }
            age = j.optString("age").takeIf { k -> AGES.any { it.key == k } } ?: "mini"
            instrument = Instruments.byKey(j.optString("instrument")).key
            visual = j.optString("visual", "bubbles")
            speed = j.optDouble("speed", 1.0).toFloat()
            j.optJSONArray("rec")?.let { a ->
                recording = (0 until a.length() / 3).map { Tap(a.getLong(it * 3), a.getInt(it * 3 + 1), a.getInt(it * 3 + 2) == 1) }
            }
            recordedWith = Instruments.byKey(j.optString("recWith")).key
            j.optJSONObject("set")?.let { s ->
                voice = s.optBoolean("voice", true)
                rate = s.optDouble("rate", 0.95).toFloat()
                names = s.optString("names", "de")
                colors = s.optBoolean("colors", true)
                learn = s.optString("learn", "")
                theme = s.optString("theme", "").takeIf { it == "light" || it == "dark" } ?: ""
                limit = s.optInt("limit", 0)
            }
            j.optJSONObject("day")?.let { d ->
                dayDate = d.optString("d")
                daySeconds = d.optInt("s")
                dayUnlocked = d.optBoolean("u")
            }
        } catch (_: Exception) {
        }
    }

    fun save() {
        val j = JSONObject()
            .put("stickers", JSONArray().apply { stickers.forEach { put(JSONObject().put("k", it.key).put("h", it.hue)) } })
            .put("stars", JSONObject().apply { stars.forEach { (k, v) -> put(k, v) } })
            .put("age", age).put("instrument", instrument).put("visual", visual).put("speed", speed.toDouble())
            .put("rec", JSONArray().apply { recording.forEach { put(it.at); put(it.midi); put(if (it.down) 1 else 0) } })
            .put("recWith", recordedWith)
            .put("set", JSONObject().put("voice", voice).put("rate", rate.toDouble()).put("names", names).put("colors", colors)
                .put("learn", learn).put("theme", theme).put("limit", limit))
            .put("day", JSONObject().put("d", dayDate).put("s", daySeconds).put("u", dayUnlocked))
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, j.toString()).apply()
    }

    private fun day() {
        val c = Calendar.getInstance()
        val today = "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH) + 1}-${c.get(Calendar.DAY_OF_MONTH)}"
        if (dayDate != today) {
            dayDate = today; daySeconds = 0; dayUnlocked = false
        }
    }

    val minutesToday: Int get() = day().let { daySeconds / 60 }

    fun countSeconds(n: Int) {
        day(); daySeconds += n; save()
    }

    fun unlockToday() {
        day(); dayUnlocked = true; save()
    }

    /** True when the playing time set by the parents is used up and they have not unlocked more. */
    val limitReached: Boolean get() = day().let { limit > 0 && daySeconds >= limit * 60 && !dayUnlocked }

    val ageLevel: Age get() = AGES.first { it.key == age }

    /** Keeps the best result and gives a sticker for it. */
    fun reward(key: String, won: Int): Sticker {
        stars[key] = maxOf(won, stars[key] ?: 0)
        // First one of every instrument, then any.
        val missing = Instruments.KEYS.filter { k -> stickers.none { it.key == k } }
        val s = Sticker((missing.ifEmpty { Instruments.KEYS }).random(), (0 until 12).random() * 30.0)
        stickers.add(s)
        if (stickers.size > 120) stickers.removeAt(0)
        save()
        return s
    }
}
