package ch.musicino.app

/** An instrument: its name, what Tasto tells about it, and its name in French and English. */
class Instrument(val key: String, private val names: Text, private val articles: Text, private val facts: Text, val fr: String, val en: String, val hue: Double) {
    val name get() = names.toString()
    val article get() = articles.toString()
    val fact get() = facts.toString()
}

object Instruments {
    val ALL = listOf(
        Instrument("piano", Text("Klavier", "Piano"), Text("Das Klavier", "O piano"),
            Text("Drückst du eine Taste, schlägt ein kleiner Hammer auf die Saite.", "Quando você aperta uma tecla, um martelinho bate na corda."), "le piano", "the piano", 205.0),
        Instrument("musicbox", Text("Spieldose", "Caixinha"), Text("Die Spieldose", "A caixinha de música"),
            Text("Kleine Metallzungen klingen, wenn sich die Walze dreht.", "Pequenas lâminas de metal soam quando o cilindro gira."), "la boîte à musique", "the music box", 330.0),
        Instrument("xylophone", Text("Xylofon", "Xilofone"), Text("Das Xylofon", "O xilofone"),
            Text("Du schlägst mit Schlägeln auf Stäbe aus Holz. Kurze Stäbe klingen hoch.", "Você bate com baquetas em barras de madeira. As barras curtas têm som agudo."), "le xylophone", "the xylophone", 25.0),
        Instrument("guitar", Text("Gitarre", "Violão"), Text("Die Gitarre", "O violão"),
            Text("Sechs Saiten hat sie. Man zupft sie mit den Fingern.", "Ele tem seis cordas. A gente toca com os dedos."), "la guitare", "the guitar", 35.0),
        Instrument("violin", Text("Geige", "Violino"), Text("Die Geige", "O violino"),
            Text("Der Bogen streicht über die Saiten, und sie beginnen zu singen.", "O arco desliza sobre as cordas, e elas começam a cantar."), "le violon", "the violin", 12.0),
        Instrument("flute", Text("Flöte", "Flauta"), Text("Die Flöte", "A flauta"),
            Text("Man bläst hinein. Die Luft in der Flöte schwingt und klingt.", "A gente sopra, e o ar dentro da flauta vibra e soa."), "la flûte", "the flute", 165.0),
        Instrument("trumpet", Text("Trompete", "Trompete"), Text("Die Trompete", "O trompete"),
            Text("Sie ist aus Blech, und die Lippen brummen ins Mundstück.", "Ele é de metal, e os lábios vibram no bocal."), "la trompette", "the trumpet", 45.0),
        Instrument("accordion", Text("Akkordeon", "Sanfona"), Text("Das Akkordeon", "A sanfona"),
            Text("Man zieht es auseinander und drückt es zusammen, wie eine Lunge.", "A gente abre e fecha, como um pulmão. Ela anima as festas juninas!"), "l'accordéon", "the accordion", 355.0),
        Instrument("organ", Text("Orgel", "Órgão"), Text("Die Orgel", "O órgão"),
            Text("Sie hat ganz viele Pfeifen: kleine für hohe Töne, riesige für tiefe.", "Ele tem muitos tubos: pequenos para sons agudos, enormes para sons graves."), "l'orgue", "the organ", 270.0),
        Instrument("space", Text("Weltraum", "Espaço"), Text("Der Weltraum-Klang", "O som do espaço"),
            Text("So klingt ein Synthesizer. Er macht Musik aus Strom.", "Assim soa um sintetizador. Ele faz música com eletricidade."), "le synthétiseur", "the synthesizer", 245.0),
        Instrument("cat", Text("Katzenchor", "Gatos"), Text("Der Katzenchor", "O coral de gatos"),
            Text("Miau! Jede Taste ist eine andere Katze.", "Miau! Cada tecla é um gato diferente."), "le chat", "the cat", 30.0),
        Instrument("drums", Text("Trommeln", "Bateria"), Text("Die Trommeln", "A bateria"),
            Text("Jede Taste macht ein anderes Geräusch. Findest du das Becken?", "Cada tecla faz um barulho diferente. Você consegue achar o prato?"), "la batterie", "the drums", 0.0),
    )
    val KEYS = ALL.map { it.key }

    /** Those that can play a tune. */
    val TUNED = ALL.filter { it.key != "drums" }

    fun byKey(key: String?) = ALL.firstOrNull { it.key == key } ?: ALL[0]
}
