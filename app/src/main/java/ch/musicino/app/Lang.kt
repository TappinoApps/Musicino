package ch.musicino.app

// The languages of the app: German and Brazilian Portuguese. No Android in here: the tests run on the JVM.

object Lang {
    /** True for Portuguese, false for German. Every screen sets it when it is built. */
    var pt = false

    /** The language Tasto speaks: "de" or "pt". */
    val code get() = if (pt) "pt" else "de"
}

/** A text in every language; as a string it is the one for the current language. */
class Text(val de: String, val pt: String) {
    override fun toString() = if (Lang.pt) pt else de
}

/** The text for the current language. */
fun tr(de: String, pt: String) = if (Lang.pt) pt else de
