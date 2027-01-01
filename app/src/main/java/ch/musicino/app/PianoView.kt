package ch.musicino.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** The keys. Many fingers can play at once, and a finger can slide from key to key. */
@SuppressLint("ClickableViewAccessibility")
class PianoView(context: Context) : View(context) {
    var keyboard = Keyboard(60, 8)
        set(value) {
            letGo()
            field = value
            invalidate()
        }
    var onPress: (Int) -> Unit = {}
    var onRelease: (Int) -> Unit = {}

    /** The name on a key, or null for none. */
    var label: (Int) -> String? = { null }
    var colors = true

    /** The key to play next: it glows and an arrow bounces over it. */
    var hint: Int? = null
        set(value) {
            if (field != value) {
                field = value
                hintAt = SystemClock.uptimeMillis()
                invalidate()
            }
        }

    /** False while Tasto plays: touches do nothing. */
    var open = true
        set(value) {
            field = value
            if (!value) letGo()
        }

    private var hintAt = 0L
    private val fingers = HashMap<Int, Int>()
    private val lit = HashMap<Int, Int>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private val d = resources.displayMetrics.density

    init {
        contentDescription = tr("Klavier", "Piano")
    }

    /** Shows a key pressed by the app itself. */
    fun light(midi: Int, on: Boolean) {
        val n = (lit[midi] ?: 0) + if (on) 1 else -1
        if (n > 0) lit[midi] = n else lit.remove(midi)
        invalidate()
    }

    fun dark() {
        lit.clear()
        invalidate()
    }

    private val unit get() = width / keyboard.whites.toFloat()
    private val blackHeight get() = height * 0.58f

    /** The middle of a key, in pixels. */
    fun centerX(midi: Int) = keyboard.center(midi) * unit

    private fun keyAt(x: Float, y: Float): Int? {
        if (y < -30 * d) return null
        val u = x / unit
        if (y < blackHeight) for (m in keyboard.all) if (isBlack(m) && abs(u - keyboard.center(m)) < BLACK / 2 + 0.03f) return m
        return keyboard.white[u.toInt().coerceIn(0, keyboard.whites - 1)]
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) requestUnbufferedDispatch(e)
                if (open) move(e.getPointerId(e.actionIndex), keyAt(e.getX(e.actionIndex), e.getY(e.actionIndex)))
            }
            // Only fingers that began on the open keys may slide.
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                val id = e.getPointerId(i)
                if (id in fingers) move(id, keyAt(e.getX(i), e.getY(i)))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                move(e.getPointerId(e.actionIndex), null)
                fingers.remove(e.getPointerId(e.actionIndex))
            }
            MotionEvent.ACTION_CANCEL -> letGo()
        }
        return true
    }

    private fun move(finger: Int, key: Int?) {
        val old = fingers[finger]?.takeIf { it != NONE }
        if (old == key) return
        fingers[finger] = key ?: NONE
        if (old != null && old !in fingers.values) onRelease(old)
        if (key != null) onPress(key)
        invalidate()
    }

    fun letGo() {
        val keys = fingers.values.filter { it != NONE }.toSet()
        fingers.clear()
        keys.forEach { onRelease(it) }
        invalidate()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        // Glissandos to the edge of the screen are music, not the "back" gesture.
        systemGestureExclusionRects = listOf(Rect(0, 0, r - l, b - t))
    }

    override fun onDraw(canvas: Canvas) {
        for (m in keyboard.white) key(canvas, m)
        for (m in keyboard.all) if (isBlack(m)) key(canvas, m)
        hint?.takeIf { it in keyboard }?.let { arrow(canvas, it) }
    }

    private fun key(canvas: Canvas, midi: Int) {
        val black = isBlack(midi)
        val down = midi in lit || midi in fingers.values
        val hinted = midi == hint
        val u = unit
        val c = centerX(midi)
        val half = if (black) u * BLACK / 2 else u / 2 - 1.2f * d
        val bottom = (if (black) blackHeight else height.toFloat()) - 1.5f * d
        val press = if (down) (if (black) 5f else 4f) * d else 0f
        val lip = (if (black) 7f else 9f) * d
        val r = min(half * 0.45f, 14 * d)
        val color = noteColor(midi)
        val pulse = 0.5f + 0.5f * sin((SystemClock.uptimeMillis() - hintAt) / 170f)

        // The front edge of the key, which gets thinner when it goes down.
        shape(c - half, bottom, c + half, r)
        paint.style = Paint.Style.FILL
        paint.color = when {
            down -> mix(color, Color.BLACK, 0.35f)
            black -> 0xFF05060C.toInt()
            else -> 0xFFC9CEDA.toInt()
        }
        canvas.drawPath(path, paint)
        val face = bottom - lip + press
        shape(c - half, face, c + half, r)
        paint.color = when {
            down -> color
            hinted -> mix(if (black) KEY_BLACK else Color.WHITE, color, 0.35f + 0.5f * pulse)
            black -> KEY_BLACK
            else -> Color.WHITE
        }
        canvas.drawPath(path, paint)
        if (black && !down) {
            paint.color = 0x38FFFFFF
            rect.set(c - half * 0.6f, 0f, c - half * 0.25f, face * 0.8f)
            canvas.drawRoundRect(rect, half * 0.2f, half * 0.2f, paint)
        }
        shape(c - half, bottom, c + half, r)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.6f * d
        paint.color = INK
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL

        val text = label(midi)
        val dot = min(half * (if (black) 0.72f else 0.6f), 30 * d)
        val cy = face - dot - (if (black) 6 else 9) * d
        if (colors && !black) {
            paint.color = if (down) Color.WHITE else color
            canvas.drawCircle(c, cy, dot, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f * d
            paint.color = INK
            canvas.drawCircle(c, cy, dot, paint)
            paint.style = Paint.Style.FILL
        }
        if (text != null) {
            paint.typeface = Look.HEAVY
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = dot * if (text.length > 2) 0.85f else 1.25f
            paint.color = when {
                black -> Color.WHITE
                else -> INK
            }
            canvas.drawText(text, c, cy + paint.textSize * 0.34f, paint)
        }
    }

    private fun shape(left: Float, bottom: Float, right: Float, r: Float) {
        path.reset()
        rect.set(left, -2 * r, right, bottom)
        path.addRoundRect(rect, r, r, Path.Direction.CW)
    }

    private fun arrow(canvas: Canvas, midi: Int) {
        val t = (SystemClock.uptimeMillis() - hintAt) / 1000f
        val c = centerX(midi)
        val s = min(unit * 0.3f, 20 * d)
        val y = (if (isBlack(midi)) height * 0.3f else height * 0.56f) - abs(sin(t * 4.5f)) * 14 * d
        path.reset()
        path.moveTo(c - s * 0.45f, y - s * 1.7f)
        path.lineTo(c + s * 0.45f, y - s * 1.7f)
        path.lineTo(c + s * 0.45f, y - s * 0.7f)
        path.lineTo(c + s, y - s * 0.7f)
        path.lineTo(c, y + s * 0.5f)
        path.lineTo(c - s, y - s * 0.7f)
        path.lineTo(c - s * 0.45f, y - s * 0.7f)
        path.close()
        paint.color = Look.SUN
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = 3 * d
        paint.color = INK
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        postInvalidateOnAnimation()
    }

    private companion object {
        /** The width of a black key, in white key widths. */
        const val BLACK = 0.62f
        const val NONE = -1
        const val KEY_BLACK = 0xFF23283A.toInt()
    }
}

fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
    (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
    (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
    (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
)
