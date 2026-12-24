package app.habitring
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

class TabBar(c: Context, private val names: List<String>, private val onSelect: (Int) -> Unit) : View(c) {
    private val dp = c.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var sel = 0
    private var l = 0f
    private var r = 0f
    private val running = ArrayList<ValueAnimator>()
    private val cw get() = width / names.size.toFloat()
    private val m get() = 8 * dp

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { l = sel * cw + m; r = (sel + 1) * cw - m }

    private fun go(to: Int) {
        running.forEach { it.cancel() }
        running.clear()
        val nl = to * cw + m
        val nr = (to + 1) * cw - m
        val right = to > sel
        sel = to
        fun anim(from: Float, dest: Float, ms: Long, ip: TimeInterpolator, put: (Float) -> Unit) {
            ValueAnimator.ofFloat(from, dest).apply {
                duration = ms
                interpolator = ip
                addUpdateListener { put(it.animatedValue as Float); invalidate() }
                running.add(this)
                start()
            }
        }
        // The edge that leads moves fast; the edge that trails lags and overshoots, so the pill stretches, then snaps.
        anim(l, nl, if (right) 400L else 170L, if (right) OvershootInterpolator(1.4f) else DecelerateInterpolator()) { l = it }
        anim(r, nr, if (right) 170L else 400L, if (right) DecelerateInterpolator() else OvershootInterpolator(1.4f)) { r = it }
    }

    override fun onDraw(cv: Canvas) {
        val h = height.toFloat()
        paint.style = Paint.Style.FILL
        paint.color = 0xFFFFFBF2.toInt()
        cv.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2, h / 2, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp
        paint.color = 0x22000000
        cv.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2, h / 2, paint)
        paint.style = Paint.Style.FILL
        paint.color = 0xFF33312E.toInt()
        val pad = m * .6f
        cv.drawRoundRect(l, pad, r, h - pad, (h - 2 * pad) / 2, (h - 2 * pad) / 2, paint)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 14 * dp
        paint.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        names.forEachIndexed { i, n ->
            val cx = (i + .5f) * cw
            paint.color = if (cx in l..r) 0xFFF1EDE3.toInt() else 0xFF33312E.toInt()
            cv.drawText(n, cx, h / 2 + paint.textSize / 3, paint)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) {
            val i = (e.x / cw).toInt().coerceIn(0, names.size - 1)
            if (i != sel) { go(i); onSelect(i) }
        }
        return true
    }
}
