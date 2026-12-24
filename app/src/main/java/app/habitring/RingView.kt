package app.habitring
import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*

class RingView(c: Context, private val onCenter: () -> Unit) : View(c) {
    private val s = Store(c)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val step get() = 360f / s.count
    private val ink = 0xFF33312E.toInt()

    private fun circle(r: Float) = RectF(width / 2f - r, height / 2f - r, width / 2f + r, height / 2f + r)
    private val outer get() = width * .44f
    private val inner get() = width * .17f

    private fun sector(a: Float, r1: Float, r2: Float) = Path().apply {
        arcTo(circle(r2), a, step)
        arcTo(circle(r1), a + step, -step)
        close()
    }
    private fun line(color: Int, w: Float) = paint.apply { style = Paint.Style.STROKE; this.color = color; strokeWidth = w }
    private fun fill(color: Int) = paint.apply { style = Paint.Style.FILL; this.color = color }

    override fun onDraw(cv: Canvas) {
        val x = width / 2f; val y = height / 2f
        val habits = s.habits; val today = s.today; val n = s.count
        cv.drawCircle(x, y, width / 2f, fill(0xFFF1EDE3.toInt()))
        val t = if (habits.isEmpty()) 0f else (outer - inner) / habits.size
        habits.forEachIndexed { i, h ->
            val r2 = outer - i * t; val r1 = r2 - t
            for (d in 0 until n) {
                val path = sector(-90 + d * step, r1, r2)
                cv.drawPath(path, fill(Ui.tint(Ui.color(i), 0x38)))
                if (s.done(h, d)) {
                    cv.drawPath(path, fill(Ui.color(i)))
                    cv.save(); cv.clipPath(path)
                    line(0x8833312E.toInt(), width * .0015f)
                    var k = -width.toFloat()
                    while (k < width) { cv.drawLine(k, height.toFloat(), k + width, 0f, paint); k += width * .008f }
                    cv.restore()
                }
                cv.drawPath(path, line(0x77555049, width * .0015f))
                if (d == today) cv.drawPath(path, line(ink, width * .004f))
            }
        }
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT
        fill(ink).textSize = width * .027f
        for (d in 0 until n) {
            val a = Math.toRadians((-90 + (d + .5) * step))
            paint.color = if (d <= today) ink else 0xFFA8A39A.toInt()
            paint.isFakeBoldText = d == today
            cv.drawText("${d + 1}", x + (width * .47f) * cos(a).toFloat(), y + (width * .47f) * sin(a).toFloat() + paint.textSize / 3, paint)
        }
        paint.isFakeBoldText = false
        habits.forEachIndexed { i, h ->
            val r = outer - (i + .65f) * t
            val arc = Path().apply { addArc(circle(r), 180f, 180f) }
            fill(ink).textSize = min(t * .65f, width * .037f)
            paint.typeface = Typeface.create("casual", Typeface.NORMAL)
            paint.setShadowLayer(8f, 0f, 0f, Color.WHITE)
            cv.drawTextOnPath(h.take(26), arc, 0f, 0f, paint)
            paint.clearShadowLayer()
        }
        paint.typeface = Typeface.DEFAULT
        val title = if (s.month) java.time.LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
            else if (today >= 42) "Cycle done" else "Day ${today + 1}"
        fill(ink).textSize = width * .042f
        cv.drawText(title, x, y - width * .01f, paint)
        paint.textSize = width * .024f
        cv.drawText("Tap: edit habits", x, y + width * .04f, paint)
        cv.drawText("Hold: switch view", x, y + width * .075f, paint)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action != MotionEvent.ACTION_UP) return true
        val dx = e.x - width / 2f; val dy = e.y - height / 2f
        val r = hypot(dx, dy)
        if (r < inner) {
            if (e.eventTime - e.downTime > 600) { s.month = !s.month; invalidate() } else onCenter()
            return true
        }
        val habits = s.habits
        if (r > outer || habits.isEmpty()) return true
        val a = (Math.toDegrees(atan2(dy, dx).toDouble()) + 450) % 360
        val d = (a / step).toInt().coerceIn(0, s.count - 1)
        val i = ((outer - r) / ((outer - inner) / habits.size)).toInt().coerceIn(0, habits.size - 1)
        if (d <= s.today) { s.toggle(habits[i], d); invalidate() }
        return true
    }
    override fun onMeasure(w: Int, h: Int) {
        val n = min(MeasureSpec.getSize(w), MeasureSpec.getSize(h).takeIf { it > 0 } ?: MeasureSpec.getSize(w))
        setMeasuredDimension(n, n)
    }
}
