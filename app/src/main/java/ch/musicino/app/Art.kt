package ch.musicino.app

import android.content.Context
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint

private val NAVY = rgb("#2b3a63")
private val ORANGE = rgb("#ff9a1f")
private val WOOD = rgb("#c97b3c")
private val GOLD = rgb("#ffc83d")

/** The color of a note: every C is red, every D orange and so on; black keys lie in between. */
fun noteColor(midi: Int): Int = NOTE_COLORS[Math.floorMod(midi, 12)]

private val NOTE_COLORS = listOf("#ff4b4b", "#e0592a", "#ff9130", "#d99a1c", "#ffd02e", "#4fc75a", "#22a98c", "#27b7e8", "#3f7fe0", "#6a6cf0", "#8a50d8", "#f062b4").map { rgb(it) }

/**
 * Tasto, the penguin pianist, in a 120 × 120 box; [sleepy] closes his eyes.
 * [wings] lifts his wings (0 to 1) when he dances, [tie] is the color of his bow tie.
 */
fun Ink.tasto(sleepy: Boolean = false, wings: Float = 0f, tie: Int = Look.MARK, baton: Boolean = true) {
    width = 3.2f
    outline = true
    ellipse(60f, 114f, 34f, 5f, Color.BLACK, stroke = false, alpha = 0.15f)
    ellipse(46f, 110f, 12f, 5.5f, ORANGE)
    ellipse(74f, 110f, 12f, 5.5f, ORANGE)
    canvas.save()
    canvas.rotate(wings * 115f, 29f, 60f)
    fill("M30 52Q8 66 12 92Q26 90 34 76Z", NAVY)
    canvas.restore()
    canvas.save()
    canvas.rotate(-wings * 115f, 91f, 60f)
    if (baton) {
        line("M104 88L117 58", INK, 5.5f)
        line("M104 88L117 58", Color.WHITE, 2.6f)
    }
    fill("M90 52Q112 66 108 92Q94 90 86 76Z", NAVY)
    canvas.restore()
    line("M56 14Q52 6 58 3M61 14Q61 5 68 4", INK, 3.4f)
    fill("M60 12C86 12 97 38 97 67C97 96 82 110 60 110C38 110 23 96 23 67C23 38 34 12 60 12Z", NAVY)
    fill("M60 58C78 58 84 68 84 80C84 98 74 106 60 106C46 106 36 98 36 80C36 68 42 58 60 58Z", Color.WHITE, stroke = false)
    ellipse(48f, 41f, 15f, 17f, Color.WHITE, stroke = false)
    ellipse(72f, 41f, 15f, 17f, Color.WHITE, stroke = false)
    light("M36 26Q44 16 56 16Q44 22 38 34Z", 0.3f)
    if (sleepy) line("M43 42q6 5 12 0M65 42q6 5 12 0", INK, 3.4f) else {
        for (x in floatArrayOf(50f, 70f)) {
            circle(x, 41f, 5.6f, INK, stroke = false)
            circle(x + 1.8f, 38.8f, 1.9f, Color.WHITE, stroke = false)
        }
    }
    ellipse(39f, 51f, 5f, 3f, rgb("#ff9bb0"), stroke = false)
    ellipse(81f, 51f, 5f, 3f, rgb("#ff9bb0"), stroke = false)
    fill("M50 50Q60 43 70 50Q60 62 50 50Z", ORANGE, w = 2.6f)
    fill("M60 70L43 61V80Z", tie, w = 2.6f)
    fill("M60 70L77 61V80Z", tie, w = 2.6f)
    circle(60f, 70.5f, 4.5f, tie, w = 2.6f)
    circle(60f, 87f, 2.3f, INK, stroke = false)
    circle(60f, 97f, 2.3f, INK, stroke = false)
}

/** An instrument in a 100 × 100 box. */
fun Ink.instrument(key: String) {
    width = 3f
    outline = true
    when (key) {
        "piano" -> {
            fill("M14 22Q14 14 22 14H78Q86 14 86 22V50H14Z", rgb("#3d8fe0"))
            fill("M10 48H90V74H10Z", Color.WHITE)
            for (i in 1..5) segment(10f + i * 13.3f, 48f, 10f + i * 13.3f, 74f, INK, 2f)
            for (i in listOf(1, 2, 4, 5)) fill("M${6f + i * 13.3f} 48h8v14h-8Z", INK, stroke = false)
            fill("M10 74H90V82H10Z", rgb("#2f6fb4"))
            line("M18 83V92M82 83V92", INK, 6f)
            light("M22 20H60V25H22Z", 0.5f)
        }
        "musicbox" -> {
            fill("M20 46L10 18L82 14L88 42Z", rgb("#ffb3d1"))
            fill("M14 46H86V86H14Z", rgb("#f0629f"))
            fill("M24 58H76V74H24Z", GOLD)
            for (i in 0..5) circle(30f + i * 8f, 62f + (i * 7 % 3) * 4f, 1.8f, INK, stroke = false)
            line("M87 64H95V54", INK, 4f); circle(95f, 51f, 4f, Color.WHITE)
            line("M46 36V22L58 20V34", INK, 3f); circle(42.5f, 36f, 4f, INK); circle(54.5f, 34f, 4f, INK)
        }
        "xylophone" -> {
            line("M10 34L90 44M10 74L90 62", INK, 6f)
            val c = listOf("#ff4b4b", "#ff9130", "#ffd02e", "#4fc75a", "#27b7e8", "#8a50d8")
            for (i in 0..5) {
                val h = 33f - i * 3.4f
                fill("M${11 + i * 13.4f} ${53 - h}h10.5v${h * 2}h-10.5Z", rgb(c[i]))
            }
            line("M30 92L56 56", INK, 4f); circle(57f, 54f, 6f, Color.WHITE)
            line("M74 92L84 52", INK, 4f); circle(84f, 50f, 6f, Color.WHITE)
        }
        "guitar" -> canvas.also { it.save(); it.rotate(38f, 50f, 50f) }.let {
            fill("M45 -4H55V44H45Z", rgb("#7a4a24"))
            fill("M42 -14H58V0H42Z", rgb("#5a3418"))
            fill("M50 36C66 32 72 46 66 56C80 62 80 98 50 98C20 98 20 62 34 56C28 46 34 32 50 36Z", ORANGE)
            circle(50f, 64f, 8.5f, rgb("#5a3418"))
            fill("M40 82H60V87H40Z", rgb("#5a3418"), w = 2f)
            for (x in listOf(47f, 50f, 53f)) segment(x, -8f, x, 84f, Color.WHITE, 1f)
            it.restore()
        }
        "violin" -> canvas.also { it.save(); it.rotate(28f, 50f, 50f) }.let {
            fill("M46.5 0H53.5V40H46.5Z", rgb("#2b1a10"))
            fill("M50 34C64 30 70 42 64 50C58 58 60 60 66 66C76 78 68 98 50 96C32 98 24 78 34 66C40 60 42 58 36 50C30 42 36 30 50 34Z", rgb("#c5522d"))
            line("M41 58q-4 6 0 12M59 58q4 6 0 12", INK, 2.4f)
            fill("M46 74H54V92H46Z", rgb("#2b1a10"), stroke = false)
            for (x in listOf(48.5f, 51.5f)) segment(x, 4f, x, 76f, Color.WHITE, 1f)
            circle(50f, 0f, 5f, rgb("#7a4a24"))
            it.restore()
            line("M8 78L92 34", INK, 5f); line("M8 78L92 34", rgb("#f3dcb8"), 2.4f)
        }
        "flute" -> canvas.also { it.save(); it.rotate(-35f, 50f, 50f) }.let {
            fill("M-4 43H104V57H-4Z", rgb("#58cfae"))
            fill("M-8 41H8V59H-8Z", rgb("#2a9d80"))
            fill("M80 41H86V59H80Z", rgb("#2a9d80"), w = 2f)
            fill("M14 45h10v5h-10Z", INK, stroke = false)
            for (i in 0..4) circle(38f + i * 9f, 50f, 2.8f, INK, stroke = false)
            light("M10 45.5H76V48H10Z", 0.55f)
            it.restore()
        }
        "trumpet" -> {
            line("M12 44H70", INK, 11f); line("M12 44H70", GOLD, 6f)
            line("M30 44V66Q30 72 36 72H60Q66 72 66 66V44", INK, 10f)
            line("M30 44V66Q30 72 36 72H60Q66 72 66 66V44", GOLD, 5f)
            for (x in listOf(40f, 48f, 56f)) { fill("M${x - 3} 34h6v34h-6Z", rgb("#ffe08a"), w = 2.4f); circle(x, 31f, 3.4f, Color.WHITE, w = 2.4f) }
            fill("M66 38Q82 38 92 20V68Q82 50 66 50Z", GOLD)
            ellipse(92f, 44f, 4f, 24f, rgb("#e09a00"))
            fill("M6 38H13V50H6Z", rgb("#ffe08a"))
        }
        "accordion" -> {
            fill("M34 22H66V82H34Z", rgb("#ffe9c9"))
            for (i in 0..3) fill("M${35 + i * 8f} 20l4 -4l4 4v62l-4 4l-4 -4Z", if (i % 2 == 0) rgb("#fff4e0") else rgb("#ff9b9b"), w = 2.2f)
            fill("M8 20Q8 16 12 16H34V86H12Q8 86 8 82Z", rgb("#e23d4b"))
            fill("M66 16H88Q92 16 92 20V82Q92 86 88 86H66Z", rgb("#e23d4b"))
            fill("M78 22H88V80H78Z", Color.WHITE, w = 2f)
            for (i in 1..5) segment(78f, 22 + i * 9.7f, 88f, 22 + i * 9.7f, INK, 1.8f)
            for (y in 0..3) for (x in 0..1) circle(16f + x * 10f, 30f + y * 14f, 2.8f, Color.WHITE, w = 1.6f)
        }
        "organ" -> {
            val hs = floatArrayOf(34f, 46f, 58f, 66f, 58f, 46f, 34f)
            hs.forEachIndexed { i, h ->
                val x = 14f + i * 10.4f
                fill("M$x ${74 - h}h9.6v${h}h-9.6Z", rgb("#dfe6f2"), w = 2.4f)
                fill("M${x + 2.4f} 60h4.8v5h-4.8Z", INK, stroke = false)
            }
            fill("M8 70H92V92H8Z", rgb("#8b5cf6"))
            fill("M20 76H80V84H20Z", Color.WHITE, w = 2f)
            for (i in 1..7) segment(20f + i * 7.5f, 76f, 20f + i * 7.5f, 84f, INK, 1.6f)
        }
        "space" -> {
            circle(50f, 50f, 25f, rgb("#7f6bf5"))
            light("M34 40Q40 29 52 29Q42 34 38 46Z", 0.5f)
            circle(58f, 58f, 5f, rgb("#5b46d0"), stroke = false); circle(43f, 60f, 3f, rgb("#5b46d0"), stroke = false)
            line("M26 58C4 70 10 78 50 62C90 46 96 32 72 36", INK, 9f)
            line("M26 58C4 70 10 78 50 62C90 46 96 32 72 36", rgb("#ffd23f"), 4.6f)
            for ((x, y) in listOf(16f to 24f, 84f to 76f, 80f to 14f)) fill("M$x ${y - 9}L${x + 2.6f} ${y - 2.6f}L${x + 9} ${y}L${x + 2.6f} ${y + 2.6f}L$x ${y + 9}L${x - 2.6f} ${y + 2.6f}L${x - 9} ${y}L${x - 2.6f} ${y - 2.6f}Z", Color.WHITE, w = 2f)
        }
        "cat" -> {
            fill("M20 48L18 12L42 28Z", ORANGE); fill("M80 48L82 12L58 28Z", ORANGE)
            fill("M50 24C76 24 86 42 86 58C86 78 70 88 50 88C30 88 14 78 14 58C14 42 24 24 50 24Z", ORANGE)
            line("M50 26V38M40 28V36M60 28V36", rgb("#c96a00"), 4f)
            circle(36f, 52f, 5.4f, INK, stroke = false); circle(64f, 52f, 5.4f, INK, stroke = false)
            circle(37.8f, 50f, 1.8f, Color.WHITE, stroke = false); circle(65.8f, 50f, 1.8f, Color.WHITE, stroke = false)
            ellipse(50f, 72f, 8f, 9f, rgb("#a3263d"), w = 2.6f)
            fill("M45 60H55L50 65Z", rgb("#ff8fa8"), w = 2.2f)
            line("M26 62L6 58M26 68L8 72M74 62L94 58M74 68L92 72", INK, 2.4f)
        }
        "drums" -> {
            line("M20 10L46 42M80 10L54 42", INK, 7f); line("M20 10L46 42M80 10L54 42", rgb("#f3c98b"), 3.4f)
            fill("M12 46V78Q12 92 50 92Q88 92 88 78V46Z", rgb("#ff4b5e"))
            line("M14 60L28 88L42 62L56 90L70 62L82 85L87 58", Color.WHITE, 3f)
            ellipse(50f, 46f, 38f, 12f, rgb("#fff4e0"))
        }
    }
}

/** The little picture of a song, in a 100 × 100 box. */
fun Ink.songArt(key: String) {
    width = 3f
    outline = true
    when (key) {
        "duck" -> {
            fill("M20 58Q12 50 10 42Q24 48 34 48Q50 48 56 44C44 26 60 10 74 16C88 22 86 40 78 46C92 62 78 84 52 84C32 84 20 74 20 58Z", rgb("#ffd02e"))
            fill("M84 26L98 32L84 38Z", ORANGE)
            fill("M34 62Q48 54 62 62Q54 76 40 72Z", rgb("#f2b200"))
            circle(72f, 28f, 3.6f, INK, stroke = false)
            line("M4 88q10-7 20 0t20 0t20 0t20 0t12 0", rgb("#2f8fe0"), 5f)
        }
        "lamb" -> {
            line("M34 74V92M46 78V92M60 78V92M70 74V92", INK, 6f)
            fill("M30 74Q12 74 16 58Q8 44 24 40Q26 24 42 30Q54 18 64 32Q82 30 80 48Q90 64 74 72Q64 84 52 76Q40 84 30 74Z", Color.WHITE)
            fill("M70 34Q88 30 92 44Q94 60 82 62Q70 60 68 46Z", rgb("#5b4a4a"))
            circle(83f, 45f, 3.4f, Color.WHITE, stroke = false); circle(84f, 45f, 1.8f, INK, stroke = false)
        }
        "bee" -> {
            ellipse(42f, 28f, 13f, 19f, rgb("#d8f1ff")); ellipse(62f, 26f, 12f, 18f, rgb("#d8f1ff"))
            ellipse(50f, 58f, 34f, 24f, rgb("#ffd02e"))
            line("M44 35V81M58 36V80", INK, 9f)
            circle(28f, 54f, 4f, INK, stroke = false); line("M22 64q5 5 11 1", INK, 2.6f)
            line("M26 38Q20 26 12 26M34 35Q32 22 26 18", INK, 3f)
            fill("M83 54L95 58L83 63Z", INK)
        }
        "cuckoo" -> {
            fill("M50 8L92 40H8Z", rgb("#b5472f")); fill("M18 40H82V88H18Z", WOOD)
            circle(50f, 68f, 15f, Color.WHITE); line("M50 68V58M50 68L58 72", INK, 3f)
            fill("M38 22H62V44H38Z", rgb("#5a3418"))
            fill("M42 40Q42 28 52 28Q62 28 62 40Z", rgb("#4fa8e8")); fill("M61 32L74 35L61 39Z", ORANGE, w = 2f); circle(55f, 34f, 2f, INK, stroke = false)
        }
        "hans" -> {
            line("M80 12V92", INK, 8f); line("M80 12V92", WOOD, 4f)
            circle(42f, 54f, 26f, rgb("#ffdcb8"))
            fill("M8 38Q42 24 78 38Q74 46 42 42Q12 46 8 38Z", rgb("#2f9e58")); fill("M22 36Q24 8 44 10Q62 12 62 36Q42 30 22 36Z", rgb("#3cbf6c"))
            line("M58 30L70 8", INK, 3f); fill("M60 26Q62 10 74 6Q74 20 60 26Z", rgb("#ff4b5e"), w = 2.4f)
            circle(34f, 56f, 3.6f, INK, stroke = false); circle(52f, 56f, 3.6f, INK, stroke = false); line("M34 67q9 7 18 0", INK, 3f)
        }
        "star" -> {
            fill("M50 8L62 36L92 39L69 59L76 89L50 73L24 89L31 59L8 39L38 36Z", rgb("#ffd02e"))
            circle(42f, 50f, 3.6f, INK, stroke = false); circle(58f, 50f, 3.6f, INK, stroke = false); line("M43 60q7 6 14 0", INK, 3f)
            light("M50 14L57 34L46 36Z", 0.6f)
        }
        "bridge" -> {
            fill("M20 26H34V80H20Z", rgb("#d9b98c")); fill("M66 26H80V80H66Z", rgb("#d9b98c"))
            fill("M18 26L27 8L36 26Z", rgb("#4fa8e8")); fill("M64 26L73 8L82 26Z", rgb("#4fa8e8"))
            line("M4 40Q14 58 20 36M34 34H66M80 36Q86 58 96 40", INK, 3.4f)
            fill("M2 58H98V67H2Z", rgb("#e0604f")); line("M2 86q12-7 24 0t24 0t24 0t24 0", rgb("#2f8fe0"), 5f)
            circle(27f, 42f, 3f, INK, stroke = false); circle(73f, 42f, 3f, INK, stroke = false)
        }
        "bell" -> {
            circle(50f, 82f, 8f, rgb("#e09a00")); circle(50f, 14f, 6f, GOLD)
            fill("M50 18C72 18 74 40 76 56Q78 68 88 76H12Q22 68 24 56C26 40 28 18 50 18Z", GOLD)
            light("M36 32Q32 44 32 58H38Q38 42 42 30Z"); line("M8 34Q2 46 6 58M92 34Q98 46 94 58", INK, 3.4f)
        }
        "joy" -> {
            for (i in 0..7) moved(50f, 50f, i * 45f) { fill("M-6 -32L0 -47L6 -32Z", ORANGE) }
            circle(50f, 50f, 29f, rgb("#ffd02e")); line("M36 46q5-7 10 0M54 46q5-7 10 0", INK, 3.4f)
            fill("M34 56H66Q62 72 50 72Q38 72 34 56Z", rgb("#a3263d"), w = 2.6f)
        }
        "cake" -> {
            for ((i, x) in listOf(32f, 50f, 68f).withIndex()) { fill("M${x - 3} 26h6v20h-6Z", rgb(listOf("#27b7e8", "#4fc75a", "#8a50d8")[i]), w = 2.4f); fill("M$x 8Q${x + 7} 18 $x 24Q${x - 7} 18 $x 8Z", ORANGE, w = 2.2f) }
            fill("M14 46H86V88H14Z", rgb("#ffd9a8")); fill("M14 46H86V60Q80 68 74 60Q68 54 62 60Q56 70 50 60Q44 54 38 60Q32 68 26 60Q20 54 14 60Z", rgb("#ff7fb0"))
            line("M14 74H86", rgb("#ff7fb0"), 4f); fill("M6 88H94V93H6Z", Color.WHITE)
        }
        "sleigh" -> {
            for ((x, d) in listOf(32f to 14f, 66f to -14f)) moved(x, 38f, d) { fill("M0 -10C14 -10 16 8 17 18Q18 26 24 32H-24Q-18 26 -17 18C-16 8 -14 -10 0 -10Z", GOLD); circle(0f, 36f, 5.5f, rgb("#e09a00")) }
            fill("M50 26L22 8V36Z", rgb("#ff4b5e")); fill("M50 26L78 8V36Z", rgb("#ff4b5e")); circle(50f, 24f, 7f, rgb("#ff4b5e"))
        }
        "tree" -> {
            fill("M44 78H56V94H44Z", WOOD); fill("M50 40L86 80H14Z", rgb("#2f9e58")); fill("M50 24L78 58H22Z", rgb("#37b266")); fill("M50 8L70 36H30Z", rgb("#43c776"))
            for ((x, y, c) in listOf(Triple(40f, 50f, "#ff4b5e"), Triple(60f, 46f, "#ffd02e"), Triple(34f, 72f, "#27b7e8"), Triple(54f, 68f, "#f062b4"), Triple(70f, 74f, "#ff9130"))) circle(x, y, 4f, rgb(c), w = 2f)
            fill("M50 -2L53 6L61 7L55 12L57 20L50 15L43 20L45 12L39 7L47 6Z", rgb("#ffd02e"), w = 2.2f)
        }
        "moon" -> {
            fill("M62 10C30 12 14 34 18 58C22 82 48 96 76 84C52 80 42 62 44 44C45 30 52 18 62 10Z", rgb("#ffe07a"))
            line("M28 54q5 4 9 0", INK, 3f)
            for ((x, y, r) in listOf(Triple(74f, 34f, 9f), Triple(88f, 58f, 6f), Triple(66f, 60f, 5f))) fill("M$x ${y - r}L${x + r * .3f} ${y - r * .3f}L${x + r} ${y}L${x + r * .3f} ${y + r * .3f}L$x ${y + r}L${x - r * .3f} ${y + r * .3f}L${x - r} ${y}L${x - r * .3f} ${y - r * .3f}Z", Color.WHITE, w = 2f)
        }
        else -> {
            line("M50 50Q46 74 52 96", INK, 7f); line("M50 50Q46 74 52 96", rgb("#2f9e58"), 3.6f)
            fill("M50 78Q66 62 80 70Q70 86 50 78Z", rgb("#3cbf6c")); fill("M49 84Q34 70 20 78Q30 92 49 84Z", rgb("#3cbf6c"))
            fill("M50 8Q78 6 78 32Q78 58 50 60Q22 58 22 32Q22 6 50 8Z", rgb("#ff4b72"))
            line("M50 34q-6-6 0-10q12-2 12 10q0 14-14 13q-14-2-13-16", INK, 3f); line("M26 40Q34 56 50 58M74 40Q70 50 60 55", INK, 2.6f)
        }
    }
}

/** The pictures of the music games, in a 100 × 100 box. */
fun Ink.quizArt(key: String) {
    width = 3f
    outline = true
    when (key) {
        "find" -> {
            for (i in 0..3) fill("M${8 + i * 21} 20h21v60h-21Z", if (i == 2) rgb("#ffd02e") else Color.WHITE)
            for (i in listOf(1, 3)) fill("M${1 + i * 21} 20h14v34h-14Z", INK)
            line("M72 78L90 96", INK, 10f); line("M72 78L90 96", WOOD, 5f)
            circle(60f, 64f, 20f, rgb("#bfe6ff"), alpha = 0.6f); line("M50 60q3-7 10-8", Color.WHITE, 4f)
        }
        "echo" -> {
            canvas.save(); canvas.scale(0.62f, 0.62f); canvas.translate(-8f, 32f); tasto(wings = 0.7f, baton = false); canvas.restore()
            width = 3f
            line("M70 40Q78 52 70 64M80 32Q92 52 80 72M90 24Q106 52 90 80", Look.MARK, 5f)
        }
        "read" -> {
            fill("M8 14H92V86H8Z", Color.WHITE)
            for (i in 0..4) segment(14f, 30f + i * 10, 86f, 30f + i * 10, INK, 2f)
            for ((x, y, c) in listOf(Triple(28f, 65f, "#ff4b4b"), Triple(50f, 50f, "#4fc75a"), Triple(72f, 40f, "#8a50d8"))) { segment(x + 6, y, x + 6, y - 26, INK, 3f); ellipse(x, y, 7.5f, 5.6f, rgb(c), w = 2.4f) }
        }
        else -> {
            fill("M30 8L54 40H40V92H20V40H6Z", rgb("#4fc75a")); fill("M70 92L46 60H60V8H80V60H94Z", rgb("#27b7e8"))
        }
    }
}

/** A sticker: an instrument on a round colored label. */
fun Ink.sticker(s: Sticker?) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    if (s == null) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.5f
        p.color = withAlpha(Look.ink, 0.3f)
        p.pathEffect = DashPathEffect(floatArrayOf(5f, 5f), 0f)
        canvas.drawCircle(0f, 0f, 26f, p)
        return
    }
    p.color = hsl(s.hue, 85.0, 84.0)
    canvas.drawCircle(0f, 0f, 27f, p)
    p.style = Paint.Style.STROKE
    p.strokeWidth = 3.5f
    p.color = hsl(s.hue, 75.0, 52.0)
    canvas.drawCircle(0f, 0f, 27f, p)
    canvas.save()
    canvas.scale(0.4f, 0.4f)
    canvas.translate(-50f, -50f)
    instrument(s.key)
    canvas.restore()
}

/** One of the three stars, in a box of 40 around the middle. */
fun Ink.winStar(gold: Boolean) = shape(Svg.path("M0 -18L5 -6L17.500 -5.500L7.800 2.600L11 15L0 8L-11 15L-7.800 2.600L-17.500 -5.500L-5 -6Z"),
    rgb(if (gold) "#ffcc33" else "#d5d5d5"), rgb(if (gold) "#a86a00" else "#a0a0a0"), 2.4f)

fun Context.tastoView(sleepy: Boolean = false) = ArtView(this, -2f, -2f, 124f, 124f) { tasto(sleepy) }
fun Context.stickerView(s: Sticker?) = ArtView(this, -30f, -30f, 60f, 60f) { sticker(s) }
fun Context.starView(gold: Boolean) = ArtView(this, -20f, -20f, 40f, 40f) { winStar(gold) }
fun Context.instrumentView(key: String) = ArtView(this, 0f, 0f, 100f, 100f) { instrument(key) }

/** The icons of the buttons, drawn in a 24 × 24 box. */
object Icons {
    val again: Ink.(Int) -> Unit = { c ->
        line("M20 11a8 8 0 1 0-2.3 5.7", c, 2.6f)
        line("M20 4v7h-7", c, 2.6f)
    }
    val record: Ink.(Int) -> Unit = { circle(12f, 12f, 8f, Look.MARK, stroke = false) }
    val stop: Ink.(Int) -> Unit = { c -> shape(Svg.path("M6 6H18V18H6Z"), c, c, 2f) }
    val play: Ink.(Int) -> Unit = { c -> shape(Svg.path("M7 4L20 12L7 20Z"), c, c, 2f) }
}
