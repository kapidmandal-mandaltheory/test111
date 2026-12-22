package app.habitring
import android.content.Context
import android.view.*
import android.widget.FrameLayout
import kotlin.math.abs

class Overlay(c: Context, private val left: Boolean, private val onClose: (Overlay) -> Unit) : FrameLayout(c) {
    private val slop = ViewConfiguration.get(c).scaledTouchSlop * 2
    private var x0 = 0f
    private var hadFocus = false
    private var closing = false
    private val ring get() = getChildAt(0)
    private fun toward(e: MotionEvent) = if (left) x0 - e.x else e.x - x0

    fun dismiss() {
        if (closing) return
        closing = true
        ring.animate().translationX((if (left) -1f else 1f) * width).setDuration(180).withEndAction { onClose(this) }
    }
    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) x0 = e.x
        return e.action == MotionEvent.ACTION_MOVE && toward(e) > slop
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> x0 = e.x
            MotionEvent.ACTION_MOVE -> ring.translationX = (if (left) -1 else 1) * maxOf(0f, toward(e))
            MotionEvent.ACTION_UP -> {
                if (abs(e.x - x0) < slop) dismiss()
                else if (toward(e) > ring.width * .2f) dismiss()
                else ring.animate().translationX(0f).setDuration(150)
            }
            MotionEvent.ACTION_CANCEL -> ring.animate().translationX(0f).setDuration(150)
        }
        return true
    }
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) dismiss(); return true }
        return super.dispatchKeyEvent(e)
    }
    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        if (f) hadFocus = true else if (hadFocus) dismiss()
    }
}
