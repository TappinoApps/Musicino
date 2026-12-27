package ch.piantino.app

/** An instrument: its name, what Tasto tells about it, and its name in French and English. */
class Instrument(val key: String, val name: String, val article: String, val fact: String, val fr: String, val en: String, val hue: Double)

object Instruments {
    val ALL = listOf(
        Instrument("piano", "Klavier", "Das Klavier", "Drückst du eine Taste, schlägt ein kleiner Hammer auf die Saite.", "le piano", "the piano", 205.0),
        Instrument("musicbox", "Spieldose", "Die Spieldose", "Kleine Metallzungen klingen, wenn sich die Walze dreht.", "la boîte à musique", "the music box", 330.0),
        Instrument("xylophone", "Xylofon", "Das Xylofon", "Du schlägst mit Schlägeln auf Stäbe aus Holz. Kurze Stäbe klingen hoch.", "le xylophone", "the xylophone", 25.0),
        Instrument("guitar", "Gitarre", "Die Gitarre", "Sechs Saiten hat sie. Man zupft sie mit den Fingern.", "la guitare", "the guitar", 35.0),
        Instrument("violin", "Geige", "Die Geige", "Der Bogen streicht über die Saiten, und sie beginnen zu singen.", "le violon", "the violin", 12.0),
        Instrument("flute", "Flöte", "Die Flöte", "Man bläst hinein. Die Luft in der Flöte schwingt und klingt.", "la flûte", "the flute", 165.0),
        Instrument("trumpet", "Trompete", "Die Trompete", "Sie ist aus Blech, und die Lippen brummen ins Mundstück.", "la trompette", "the trumpet", 45.0),
        Instrument("accordion", "Akkordeon", "Das Akkordeon", "Man zieht es auseinander und drückt es zusammen, wie eine Lunge.", "l'accordéon", "the accordion", 355.0),
        Instrument("organ", "Orgel", "Die Orgel", "Sie hat ganz viele Pfeifen: kleine für hohe Töne, riesige für tiefe.", "l'orgue", "the organ", 270.0),
        Instrument("space", "Weltraum", "Der Weltraum-Klang", "So klingt ein Synthesizer. Er macht Musik aus Strom.", "le synthétiseur", "the synthesizer", 245.0),
        Instrument("cat", "Katzenchor", "Der Katzenchor", "Miau! Jede Taste ist eine andere Katze.", "le chat", "the cat", 30.0),
        Instrument("drums", "Trommeln", "Die Trommeln", "Jede Taste macht ein anderes Geräusch. Findest du das Becken?", "la batterie", "the drums", 0.0),
    )
    val KEYS = ALL.map { it.key }

    /** Those that can play a tune. */
    val TUNED = ALL.filter { it.key != "drums" }

    fun byKey(key: String?) = ALL.firstOrNull { it.key == key } ?: ALL[0]
}
