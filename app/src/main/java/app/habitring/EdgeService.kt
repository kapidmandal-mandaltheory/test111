package app.habitring
import android.app.*
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.*
import android.widget.FrameLayout
import kotlin.math.abs

class EdgeService : Service() {
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private var handle: View? = null
    private var overlay: View? = null
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("edge", "Edge swipe", NotificationManager.IMPORTANCE_MIN))
        startForeground(1, Notification.Builder(this, "edge").setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle("Swipe from the edge to see your habits").build())
        close(); handle?.let { wm.removeView(it) }; handle = null
        if (!android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        val left = Store(this).p.getBoolean("left", false)
        val d = resources.displayMetrics.density
        var x0 = 0f
        handle = View(this).apply {
            background = GradientDrawable().apply { setColor(0x66777068); cornerRadius = 8 * d }
            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_DOWN) x0 = e.rawX
                if (e.action == MotionEvent.ACTION_MOVE && abs(e.rawX - x0) > 24 * d && overlay == null) open(left)
                true
            }
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (Build.VERSION.SDK_INT >= 29) v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
            }
        }
        val lp = params((16 * d).toInt(), (160 * d).toInt())
        lp.gravity = Gravity.CENTER_VERTICAL or if (left) Gravity.LEFT else Gravity.RIGHT
        wm.addView(handle, lp)
        return START_STICKY
    }

    private fun params(w: Int, h: Int) = WindowManager.LayoutParams(w, h,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)

    private fun open(left: Boolean) {
        val p = Store(this).p
        val mode = p.getInt("mode", 0)
        val strength = p.getInt("strength", 50)
        val m = resources.displayMetrics
        val pct = if (p.getBoolean("auto", true)) 96 else p.getInt("size", 85)
        val size = minOf(m.widthPixels, m.heightPixels) * pct / 100
        val root = FrameLayout(this)
        val ring = RingView(this) {
            close()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        root.addView(ring, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
        root.setOnClickListener { close() }
        val lp = params(-1, -1)
        if (mode == 0 && Build.VERSION.SDK_INT >= 31 && wm.isCrossWindowBlurEnabled) {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            lp.blurBehindRadius = strength
            root.setBackgroundColor(0x22000000)
        } else if (mode != 2) root.setBackgroundColor(Color.argb(strength * 2, 0, 0, 0))
        wm.addView(root, lp)
        overlay = root
        ring.translationX = (if (left) -1f else 1f) * m.widthPixels
        ring.animate().translationX(0f).setDuration(260)
    }
    private fun close() { overlay?.let { wm.removeView(it) }; overlay = null }
    override fun onDestroy() { close(); handle?.let { wm.removeView(it) } }
}
