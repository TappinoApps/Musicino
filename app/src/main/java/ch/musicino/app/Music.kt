package ch.musicino.app

import kotlin.math.abs
import kotlin.math.max

// The songs and the rules of playing them. No Android in here: the tests run on the JVM.

/** The white keys of an octave, as semitones above C. */
val WHITES = intArrayOf(0, 2, 4, 5, 7, 9, 11)

fun isBlack(midi: Int) = Math.floorMod(midi, 12) !in WHITES

/** What the notes are called: "de" (C D E F G A H), "en" (… B), "do" (Do Re Mi …, in Portuguese with accents) or "off". */
object NoteNames {
    private val DE = listOf("C", "Cis", "D", "Dis", "E", "F", "Fis", "G", "Gis", "A", "B", "H")
    private val EN = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "B♭", "B")
    private val DO = listOf("Do", "Do♯", "Re", "Re♯", "Mi", "Fa", "Fa♯", "Sol", "Sol♯", "La", "Si♭", "Si")

    private val DO_PT = listOf("Dó", "Dó♯", "Ré", "Ré♯", "Mi", "Fá", "Fá♯", "Sol", "Sol♯", "Lá", "Si♭", "Si")

    fun of(midi: Int, style: String): String = when (style) {
        "en" -> EN
        "do" -> if (Lang.pt) DO_PT else DO
        else -> DE
    }[Math.floorMod(midi, 12)]
}

/** The keys on the screen: [whites] white keys from [low] on, and the black ones between them. */
class Keyboard(val low: Int, val whites: Int) {
    /** The white keys from left to right. */
    val white = IntArray(whites).also { a ->
        var m = low
        for (i in a.indices) {
            while (isBlack(m)) m++
            a[i] = m++
        }
    }
    val high = white.last()
    val all get() = low..high

    /** Where the middle of a key is, in white key widths from the left. */
    fun center(midi: Int): Float {
        if (isBlack(midi)) return center(midi - 1) + 0.5f + nudge(midi)
        return white.indexOf(midi) + 0.5f
    }

    /** On a real piano the black keys stand a little apart from the middle. */
    private fun nudge(midi: Int) = when (Math.floorMod(midi, 12)) {
        1, 6 -> -0.08f
        3, 10 -> 0.08f
        else -> 0f
    }

    operator fun contains(midi: Int) = midi in low..high

    companion object {
        /** The keyboard for a song: at least [whites] white keys from middle C, wider when the song needs more. */
        fun covering(lowest: Int, highest: Int, whites: Int): Keyboard {
            var low = minOf(60, lowest)
            if (isBlack(low)) low--
            var k = Keyboard(low, whites)
            while (k.high < highest) k = Keyboard(low, k.whites + 1)
            return k
        }
    }
}

/** A note of a song: when it starts and how long it sounds, in beats, and the syllable sung to it. */
class Note(val midi: Int, val start: Double, val length: Double, var syllable: String = "", var line: Int = 0)

/**
 * A song. [score] is written as note names with a length in beats ("G:2", one beat when left out), "'" for the
 * octave above and "," for the one below, "-" for a rest and "|" between bars.
 * [lyrics] has a syllable for every note, "_" where a syllable goes on, "~" between two words sung on one note, and "/" where a new line begins.
 */
class Song(val key: String, val title: String, val level: Int, val bpm: Int, val beats: Double, val hue: Double, val score: String, val lyrics: String = "") {
    val notes: List<Note> = ArrayList<Note>().also { list ->
        var t = 0.0
        for (token in score.split(Regex("\\s+")).filter { it.isNotEmpty() && it != "|" }) {
            val m = requireNotNull(TOKEN.matchEntire(token)) { "$key: $token" }
            val len = m.groupValues[4].ifEmpty { "1" }.toDouble()
            if (token[0] != '-') {
                val base = WHITES["CDEFGAB".indexOf(m.groupValues[1])]
                val sharp = when (m.groupValues[2]) {
                    "#" -> 1
                    "b" -> -1
                    else -> 0
                }
                val octave = when (m.groupValues[3]) {
                    "'" -> 72
                    "," -> 48
                    else -> 60
                }
                list.add(Note(octave + base + sharp, t, len))
            }
            t += len
        }
        var i = 0
        var line = 0
        for (s in lyrics.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            if (s == "/") line++ else {
                list.getOrNull(i)?.let { it.syllable = if (s == "_") "" else s.replace('~', ' '); it.line = line }
                i++
            }
        }
    }
    val end = notes.last().let { it.start + it.length }

    /** The beats before the first full bar. */
    val pickup = score.substringBefore("|").trim().split(Regex("\\s+")).sumOf { it.substringAfter(":", "1").toDouble() }.let { if (it < beats) it else 0.0 }
    val lowest = notes.minOf { it.midi }
    val highest = notes.maxOf { it.midi }

    /** The same tune with another title and other words. */
    fun with(title: String, lyrics: String = this.lyrics) = Song(key, title, level, bpm, beats, hue, score, lyrics)

    companion object {
        private val TOKEN = Regex("(?:([A-G])([#b]?)([',]?)|-)(?::([0-9.]+))?")
    }
}

/** Songs that belong to everyone (old folk songs and classics). Level 1 is the easiest. */
object Songs {
    private const val ELISE_TURN = "E':.5 D#':.5 | E':.5 D#':.5 E':.5 B:.5 D':.5 C':.5 | A:1 -:.5 C:.5 E:.5 A:.5 | B:1 -:.5"
    private const val ODE_A = "E E F G | G F E D | C C D E |"
    private const val TANNE = "C:.5 | F:.75 F:.25 F:1.5 G:.5 | A:.75 A:.25 A:1.5 A:.5 | G:.5 A:.5 Bb E | G F"
    private const val TANNE_TEXT = "O Tan- nen- baum, o Tan- nen- baum, / wie treu sind dei- ne Blät- ter!"
    private const val TWINKLE = "C C G G | A A G:2 | F F E E | D D C:2 |"
    private const val BIRDS = "C:1.5 E:.5 G C' | A C':.5 A:.5 G:2 | F:1.5 G:.5 E C | D:2 C -"

    private const val STAR_PT = "Bri- lha, bri- lha sem pa- rar, / es- tre- li- nha do lu- ar!"
    private const val CIRCLE = "F F A A | C' C' Bb A | G Bb A G | F:2 A C' | Bb A G F | E C Bb G | A F G E"
    private const val FISH_TEXT = "Co- mo po- de~o pei- xe vi- vo / vi- ver fo- ra da~á- gua fri- a?"
    private const val ALONE = "sem a tu- a, sem a tu- a, / sem a tu- a com- pa- nhi- a?"

    private val GERMAN = listOf(
        Song("duck", "Alle meine Entchen", 1, 104, 4.0, 48.0,
            "C D E F | G:2 G:2 | A A A A | G:4 | A A A A | G:4 | F F F F | E:2 E:2 | D D D D | C:4",
            "Al- le mei- ne Ent- chen / schwim- men auf dem See, schwim- men auf dem See, / Köpf- chen in das Was- ser, / Schwänz- chen in die Höh."),
        Song("lamb", "Mary hat ein Lamm", 1, 112, 4.0, 330.0,
            "E D C D | E E E:2 | D D D:2 | E G G:2 | E D C D | E E E E | D D E D | C:4",
            "Ma- ry had a lit- tle lamb, / lit- tle lamb, lit- tle lamb, / Ma- ry had a lit- tle lamb, / its fleece was white as snow."),
        Song("bee", "Summ, summ, summ", 1, 92, 4.0, 40.0,
            "G F E:2 | D:.5 E:.5 F:.5 D:.5 C:2 | E:.5 F:.5 G:.5 E:.5 D:.5 E:.5 F:.5 D:.5 | E:.5 F:.5 G:.5 E:.5 D:.5 E:.5 F:.5 D:.5 | G F E:2 | D:.5 E:.5 F:.5 D:.5 C:2",
            "Summ, summ, summ, / Bien- chen, summ he- rum! / Ei, wir tun dir nichts zu- lei- de, / flieg nur aus in Wald und Hei- de! / Summ, summ, summ, / Bien- chen, summ he- rum!"),
        Song("cuckoo", "Kuckuck, Kuckuck", 1, 126, 3.0, 150.0,
            "G E - | G E - | D C D | C:2 - | D D E | F:2 D | E E F | G:2 E | G E - | G E - | F E D | C:2 -",
            "Ku- ckuck, Ku- ckuck, ruft's aus dem Wald. / Las- set uns sin- gen, tan- zen und sprin- gen! / Früh- ling, Früh- ling wird es nun bald."),
        Song("hans", "Hänschen klein", 1, 112, 4.0, 100.0,
            "G E E:2 | F D D:2 | C D E F | G G G:2 | G E E:2 | F D D:2 | C E G G | C:4 | D D D D | D E F:2 | E E E E | E F G:2 | G E E:2 | F D D:2 | C E G G | C:4",
            "Häns- chen klein ging al- lein / in die wei- te Welt hin- ein. / Stock und Hut steht ihm gut, / ist gar wohl- ge- mut. / A- ber Mut- ter wei- net sehr, / hat ja nun kein Häns- chen mehr. / Da be- sinnt sich das Kind, / läuft nach Haus ge- schwind."),
        Song("star", "Funkel, funkel, kleiner Stern", 1, 104, 4.0, 230.0,
            "$TWINKLE G G F F | E E D:2 | G G F F | E E D:2 | C C G G | A A G:2 | F F E E | D D C:2",
            "Twin- kle, twin- kle, lit- tle star, / how I won- der what you are! / Up a- bove the world so high, / like a dia- mond in the sky. / Twin- kle, twin- kle, lit- tle star, / how I won- der what you are!"),
        Song("bridge", "London Bridge", 1, 112, 4.0, 205.0,
            "G:1.5 A:.5 G F | E F G:2 | D E F:2 | E F G:2 | G:1.5 A:.5 G F | E F G:2 | D:2 G:2 | E C:3",
            "Lon- don Bridge is fal- ling down, / fal- ling down, fal- ling down, / Lon- don Bridge is fal- ling down, / my fair la- dy."),
        Song("bug", "Auf der Mauer, auf der Lauer", 1, 132, 4.0, 85.0,
            "C C C D | E E E E | D C D E | C:2 C:2 | E E E F | G G G G | F E F G | E:2 E:2 | G G G G | A A A:2 | F F F F | G G G:2 | C C C D | E E E E | D C D E | C:2 C:2",
            "Auf der Mau- er, auf der Lau- er / sitzt 'ne klei- ne Wan- ze. / Auf der Mau- er, auf der Lau- er / sitzt 'ne klei- ne Wan- ze. / Seht euch nur die Wan- ze an, / wie die Wan- ze tan- zen kann! / Auf der Mau- er, auf der Lau- er / sitzt 'ne klei- ne Wan- ze."),
        Song("fox", "Fuchs, du hast die Gans gestohlen", 1, 116, 4.0, 20.0,
            "C D E F | G G G G | A F C' A | G:4 | A F C' A | G:4 | G F F F | F E E E | E D E D | C E G:2 | G F F F | F E E E | E D E D | C:4",
            "Fuchs, du hast die Gans ge- stoh- len, / gib sie wie- der her, gib sie wie- der her, / sonst wird dich der Jä- ger ho- len / mit dem Schiess- ge- wehr, _ _ / sonst wird dich der Jä- ger ho- len / mit dem Schiess- ge- wehr."),
        Song("bell", "Bruder Jakob", 2, 108, 4.0, 25.0,
            "C D E C | C D E C | E F G:2 | E F G:2 | G:.5 A:.5 G:.5 F:.5 E C | G:.5 A:.5 G:.5 F:.5 E C | C G, C:2 | C G, C:2",
            "Bru- der Ja- kob, Bru- der Ja- kob, / schläfst du noch? Schläfst du noch? / Hörst du nicht die Glo- cken? / Hörst du nicht die Glo- cken? / Ding, dang, dong, ding, dang, dong."),
        Song("joy", "Ode an die Freude", 2, 112, 4.0, 15.0,
            "$ODE_A E:1.5 D:.5 D:2 | $ODE_A D:1.5 C:.5 C:2 | D D E C | D E:.5 F:.5 E C | D E:.5 F:.5 E D | C D G,:2 | $ODE_A D:1.5 C:.5 C:2",
            "Freu- de, schö- ner Göt- ter- fun- ken, / Toch- ter aus E- ly- si- um, / wir be- tre- ten feu- er- trun- ken, / Himm- li- sche, dein Hei- lig- tum! / Dei- ne Zau- ber bin- den _ wie- der, / was die _ Mo- de streng ge- teilt; / al- le Men- schen wer- den Brü- der, / wo dein sanf- ter Flü- gel weilt."),
        Song("cake", "Zum Geburtstag viel Glück", 2, 100, 3.0, 340.0,
            "C:.75 C:.25 | D C F | E:2 C:.75 C:.25 | D C G | F:2 C:.75 C:.25 | C' A F | E D Bb:.75 Bb:.25 | A F G | F:2",
            "Zum Ge- burts- tag viel Glück, / zum Ge- burts- tag viel Glück, / zum Ge- burts- tag, lie- bes Kind, / zum Ge- burts- tag viel Glück!"),
        Song("sleigh", "Jingle Bells", 2, 132, 4.0, 355.0,
            "E E E:2 | E E E:2 | E G C:1.5 D:.5 | E:4 | F F F:1.5 F:.5 | F E E E:.5 E:.5 | E D D E | D:2 G:2 | E E E:2 | E E E:2 | E G C:1.5 D:.5 | E:4 | F F F:1.5 F:.5 | F E E E:.5 E:.5 | G G F D | C:4",
            "Jin- gle bells, jin- gle bells, / jin- gle all the way! / Oh, what fun it is to ride / in a one- horse o- pen sleigh, hey! / Jin- gle bells, jin- gle bells, / jin- gle all the way! / Oh, what fun it is to ride / in a one- horse o- pen sleigh!"),
        Song("donkey", "Der Kuckuck und der Esel", 2, 116, 4.0, 215.0,
            "G | E G E G | F F - F | D F D F | E:2 - G:.5 F:.5 | E E E E | F F - F:.5 E:.5 | D D D D | E E - C | C D E F | G:1.5 A:.5 G F | E E D D | C:2",
            "Der Ku- ckuck und der E- sel, / die hat- ten gro- ssen Streit, / wer _ wohl am bes- ten sän- ge, / wer _ wohl am bes- ten sän- ge / zur schö- nen Mai- en- zeit, _ _ / zur schö- nen Mai- en- zeit."),
        Song("birds", "Alle Vögel sind schon da", 2, 112, 4.0, 190.0,
            "$BIRDS | G G F F | E G:.5 E:.5 D:2 | G G F F | E G:.5 E:.5 D:2 | $BIRDS",
            "Al- le Vö- gel sind schon _ da, / al- le Vö- gel, al- le! / Welch ein Sin- gen, Mu- si- _ ziern, / Pfei- fen, Zwit- schern, Ti- ri- _ liern! / Früh- ling will nun ein- mar- _ schiern, / kommt mit Sang und Schal- le."),
        Song("tree", "O Tannenbaum", 3, 92, 3.0, 140.0,
            "$TANNE -:.5 $TANNE -:.5 C':.5 | C':.5 A:.5 D':1.5 C':.5 | C':.5 Bb:.5 Bb:1.5 Bb:.5 | Bb:.5 G:.5 C':1.5 Bb:.5 | Bb:.5 A:.5 A -:.5 $TANNE",
            "$TANNE_TEXT / $TANNE_TEXT / Du grünst nicht nur zur Som- mer- zeit, / nein, auch im Win- ter, wenn es schneit. / $TANNE_TEXT"),
        Song("moon", "Stille Nacht", 3, 96, 3.0, 245.0,
            "G:1.5 A:.5 G | E:3 | G:1.5 A:.5 G | E:3 | D':2 D' | B:3 | C':2 C' | G:3 | A:2 A | C':1.5 B:.5 A | G:1.5 A:.5 G | E:3 | A:2 A | C':1.5 B:.5 A | G:1.5 A:.5 G | E:3 | D':2 D' | F':1.5 D':.5 B | C':3 | E':3 | C':1.5 G:.5 E | G:1.5 F:.5 D | C:3",
            "Stil- _ le Nacht, hei- li- ge Nacht! / Al- les schläft, ein- sam wacht / nur das trau- te, hoch- hei- li- ge Paar. / Hol- der Kna- be im lo- cki- gen Haar, / schlaf in himm- li- scher Ruh, _ / schlaf _ in himm- li- scher Ruh."),
        Song("cradle", "Guten Abend, gut' Nacht", 3, 84, 3.0, 265.0,
            "E:.5 E:.5 | G:1.5 E:.5 E | G - E:.5 G:.5 | C' B:1.5 A:.5 | A G D:.5 E:.5 | F D D:.5 E:.5 | F - D:.5 F:.5 | B:.5 A:.5 G B | C' - C:.5 C:.5 | C':2 A:.5 F:.5 | G:2 E:.5 C:.5 | F G A | G:2 C:.5 C:.5 | C':2 A:.5 F:.5 | G:2 E:.5 C:.5 | F E D | C:2",
            "Gu- ten A- bend, gut' Nacht, / mit _ Ro- sen be- dacht, _ / mit _ Näg- lein be- _ steckt, / schlupf _ un- _ ter die Deck'. / Mor- gen früh, wenn Gott will, / wirst du wie- der ge- weckt, / mor- gen früh, wenn Gott will, / wirst du wie- der ge- weckt."),
        Song("rose", "Für Elise", 3, 116, 3.0, 350.0,
            "$ELISE_TURN E:.5 G#:.5 B:.5 | C':1 -:.5 E:.5 $ELISE_TURN E:.5 C':.5 B:.5 | A:2"),
    )

    private fun tune(key: String) = GERMAN.first { it.key == key }

    /**
     * For Brazil: its own folk songs, and tunes known everywhere. The usual Portuguese words of the birthday song and of
     * "Twinkle, twinkle" are not known to be free, so these have the old English words and words of our own.
     */
    private val BRAZILIAN = listOf(
        Song("soldier", "Marcha, soldado", 1, 184, 4.0, 110.0,
            "G:2 G E | C:2 C E | G G G E | D:3 E | F F F D | G:2 G A | G F E D | C:4",
            "Mar- cha, sol- da- do, / ca- be- ça de pa- pel! / Quem não mar- char di- rei- to / vai pre- so pro quar- tel."),
        Song("melon", "Capelinha de melão", 1, 168, 4.0, 85.0,
            "E F | G G E F | G:2 G G | A:2 C':2 | G:2 D E | F E D E | F F F A | G:2 F:2 | E:2",
            "Ca- pe- li- nha de me- lão / é de São Jo- ão, / é de cra- vo, é de ro- sa,~é / de man- je- ri- cão."),
        tune("lamb").with("Mary Had a Little Lamb"),
        Song("balloon", "Cai, cai, balão", 1, 160, 4.0, 20.0,
            "G | G:1.5 F:.5 E G | G:1.5 F:.5 E G | A G F E | D:3 D:.5 E:.5 | F D:.5 E:.5 F D:.5 E:.5 | F:2 G A | G F E D | C:4",
            "Cai, cai, ba- lão, cai, cai, ba- lão, / na ru- a do sa- bão. / Não cai, não, não cai, não, não cai, não, / cai a- qui na mi- nha mão!"),
        tune("star").with("Brilha, brilha, estrelinha",
            "$STAR_PT / Lá no céu, tão lon- ge~as- sim, / pis- ca, pis- ca só pra mim. / $STAR_PT"),
        tune("bridge"),
        Song("lollipop", "Pirulito que bate, bate", 1, 144, 4.0, 335.0,
            "E:.5 F:.5 | G:.5 G G:.5 F E | A A:2 D:.5 E:.5 | F:.5 F F:.5 E D | G:3 E | G:.5 G G:.5 F E | A C' B A | G F E D | C:3",
            "Pi- ru- li- to que ba- te, ba- te, / pi- ru- li- to que já ba- teu. / Quem gos- ta de mim é e- la, / quem gos- ta de- la sou eu."),
        Song("tomcat", "Atirei o pau no gato", 2, 104, 4.0, 40.0,
            "G:1.5 F:.5 E:.5 D:.5 E:.5 F:.5 | G G G A:.5 G:.5 | F F F G:.5 F:.5 | E E E C:.5 C:.5 | A A A B:.5 A:.5 | G G G F:.5 E:.5 | G F:.5 E:.5 G:.5 F:.5 E:.5 D:.5 | C C' C':2",
            "A- ti- rei o pau no ga- to- to, / mas o ga- to- to não mor- reu- reu- reu. / Do- na Chi- ca- ca ad- mi- rou- se- se / do ber- ro, do ber- ro que~o ga- to deu: / Mi- au!"),
        Song("circle", "Ciranda, cirandinha", 2, 176, 4.0, 300.0,
            "C C | $CIRCLE | F:2 C C | $CIRCLE | F:2",
            "Ó ci- ran- da, ci- ran- di- nha, / va- mos to- dos ci- ran- dar! / Va- mos dar a mei- a vol- ta, / vol- ta~e mei- a va- mos dar. / " +
                "O a- nel que tu me des- te / e- ra vi- dro~e se que- brou; / o a- mor que tu me ti- nhas / e- ra pou- co~e se~a- ca- bou."),
        Song("canoe", "A canoa virou", 2, 168, 4.0, 200.0,
            "G G | G:2 G F | E:2 G G | C' C' C' B | A:2 A A | D' D' D' C' | B B B A | G:2 A B | C':2",
            "A ca- no- a vi- rou, / pois dei- xa- ram~e- la vi- rar. / Foi por cau- sa da Ma- ri- a / que não sou- be re- mar."),
        Song("fish", "Peixe vivo", 2, 168, 4.0, 185.0,
            "E G | G F F A | A G E G | G F D F | F E E G | G F F A | A G E G | G F D F | F E - C:.5 C:.5 | A:1.5 B:.5 C':1.5 B:.5 | A G - C:.5 C:.5 | A:1.5 B:.5 C':1.5 B:.5 | " +
                "A G E G | G F F A | A G E G | G F D F | F E E G | G F F A | A G E G | G F D E | C C",
            "$FISH_TEXT / $FISH_TEXT / Co- mo po- de- rei vi- ver, _ / co- mo po- de- rei vi- ver _ / $ALONE / $ALONE"),
        tune("bell").with("Frère Jacques", "Frè- re Jac- ques, Frè- re Jac- ques, / dor- mez- vous? Dor- mez- vous? / Son- nez les ma- ti- nes! / Son- nez les ma- ti- nes! / Din, din, don, din, din, don."),
        tune("cake").with("Parabéns (Happy Birthday)",
            "Hap- py birth- day to you, / hap- py birth- day to you, / hap- py birth- day, dear Tas- to, / hap- py birth- day to you!"),
        tune("joy").with("Ode à Alegria",
            "Can- ta, can- ta, que~a- le- gri- a, / to- do mun- do~a ce- le- brar! / Vem co- mi- go nes- ta ro- da, / va- mos jun- tos, vem dan- çar! / " +
                "Can- ta~o ven- to, can- ta~o _ ri- o, / can- ta~a _ ter- ra, can- ta~o mar; / to- da gen- te nu- ma fes- ta, / to- dos jun- tos a can- tar!"),
        tune("sleigh"),
        Song("herb", "Alecrim dourado", 3, 132, 4.0, 130.0,
            "G:2 F:2 | E E:.5 D:.5 E G | F:.5 F:.5 F:.5 E:.5 F G | F:.5 F:.5 F:.5 E:.5 F G | E:2 E:2 | - C D C | A:4 | - A:.5 A:.5 A B | G G:.5 G:.5 G A | F F:.5 F:.5 F G | E:4",
            "A- le- crim, a- le- crim dou- ra- do / que nas- ceu no cam- po / sem ser se- me- a- do. / Foi meu a- mor / que me dis- se~as- sim / que~a flor do cam- po é o a- le- crim."),
        Song("street", "Se essa rua fosse minha", 3, 120, 4.0, 225.0,
            "E E | A A E C | A, C G F | E:2 B,:2 | -:2 E E | B B G# E | F E C' B | A:4 | -:2 E E | A A C' B | A G F E | G:2 F:2 | -:2 F D | E:2 B G# | E D C B, | A,:4",
            "Se~es- sa ru- a, se~es- sa ru- a fos- se mi- nha, / eu man- da- va, eu man- da- va la- dri- lhar / com pe- dri- nhas, com pe- dri- nhas de bri- lhan- te, / pa- ra~o meu, pa- ra~o meu a- mor pas- sar."),
        // The words are by Pedro Sinzig (1876–1952).
        tune("moon").with("Noite Feliz",
            "Noi- te fe- liz! Noi- te fe- liz! / Ó Se- nhor, Deus de~a- mor, / po- bre- zi- nho nas- ceu em Be- lém. / Eis na la- pa Je- sus, nos- so bem. / " +
                "Dor- me~em paz, ó Je- sus, _ / dor- me~em paz, ó _ Je- sus!"),
        tune("rose").with("Para Elisa"),
    )

    /** Every song of the app; a tune that both languages have is in it twice, with the same key. */
    val ALL = GERMAN + BRAZILIAN

    /** The songs for the language of the app. */
    val list get() = if (Lang.pt) BRAZILIAN else GERMAN

    fun byKey(key: String?) = (list + ALL).firstOrNull { it.key == key } ?: list[0]
}

/** How a song is practised: listen, play with the song waiting for every note, or play in time. */
enum class Way(private val text: Text) {
    LISTEN(Text("Zuhören", "Ouvir")), WAIT(Text("Mitspielen", "Tocar junto")), BEAT(Text("Im Takt", "No ritmo"));

    val label get() = text.toString()
}

enum class Fate { OPEN, HIT, MISSED }

/** One pass through a song. The screen calls [tick] for every frame and [press] for every key. */
class SongRun(val song: Song, val way: Way, private val speed: Float) {
    /** Where the song is, in beats; it begins before the first note, so that the notes can come falling. */
    var time = if (way == Way.BEAT) -max(4.0, song.beats) else -2.0
        private set
    val fate = Array(song.notes.size) { Fate.OPEN }
    var wrong = 0
        private set
    private var next = 0
    private val sounding = HashSet<Int>()
    private val beatsPerSecond get() = song.bpm * speed / 60.0

    /** The note to play now (or the one coming next). */
    val current: Note? get() = song.notes.getOrNull(next)
    val currentIndex get() = next
    val hits get() = fate.count { it == Fate.HIT }
    val finished get() = next >= song.notes.size && time >= song.end + 0.5

    /** True while the song stands still until the child finds the key. */
    val waiting get() = way == Way.WAIT && current.let { it != null && time >= it.start }

    /** Called when the song itself plays a key (true) or lets it go (false). */
    var onKey: (Note, Boolean) -> Unit = { _, _ -> }

    /** Called on every beat, with its number from the first full bar on; the ones before it are negative. */
    var onBeat: (Int) -> Unit = {}
    var onMissed: (Note) -> Unit = {}

    fun tick(seconds: Double) {
        val before = time
        time += seconds * beatsPerSecond
        val beatNow = kotlin.math.floor(time - song.pickup).toInt()
        if (kotlin.math.floor(before - song.pickup).toInt() != beatNow) onBeat(beatNow)
        when (way) {
            Way.LISTEN -> {
                for (i in sounding.toList()) {
                    val n = song.notes[i]
                    // A tiny gap, so that repeated notes are heard one by one.
                    if (time >= n.start + n.length * 0.92) {
                        sounding.remove(i); onKey(n, false)
                    }
                }
                while (next < song.notes.size && time >= song.notes[next].start) {
                    fate[next] = Fate.HIT
                    sounding.add(next)
                    onKey(song.notes[next], true)
                    next++
                }
            }
            Way.WAIT -> current?.let { if (time > it.start) time = it.start }
            Way.BEAT -> while (next < song.notes.size && time > song.notes[next].start + window) {
                if (fate[next] == Fate.OPEN) {
                    fate[next] = Fate.MISSED
                    onMissed(song.notes[next])
                }
                next++
            }
        }
    }

    /** How far beside the beat a key still counts, in beats. */
    private val window get() = (0.3 * beatsPerSecond).coerceIn(0.3, 0.75)

    /** The child pressed a key: the note it hit, or null. */
    fun press(midi: Int): Note? {
        when (way) {
            Way.LISTEN -> return null
            Way.WAIT -> {
                val n = current ?: return null
                if (n.midi != midi) {
                    wrong++
                    return null
                }
                fate[next] = Fate.HIT
                next++
                // Who already knows the song may play ahead: it catches up.
                time = max(time, n.start)
                return n
            }
            Way.BEAT -> {
                val i = song.notes.indices.filter { fate[it] == Fate.OPEN && song.notes[it].midi == midi && abs(song.notes[it].start - time) <= window }
                    .minByOrNull { abs(song.notes[it].start - time) }
                if (i == null) {
                    if (time > -0.5) wrong++
                    return null
                }
                fate[i] = Fate.HIT
                return song.notes[i]
            }
        }
    }

    /** One to three stars; whoever plays to the end always gets one. */
    val stars: Int
        get() {
            val n = song.notes.size.toDouble()
            val good = if (way == Way.WAIT) 1 - wrong / n else (hits - wrong * 0.25) / n
            return when {
                good >= 0.88 -> 3
                good >= 0.6 -> 2
                else -> 1
            }
        }
}
