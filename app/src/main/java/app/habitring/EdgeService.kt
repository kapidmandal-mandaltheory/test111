package app.habitring
import android.animation.ValueAnimator
import android.app.*
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.FrameLayout
import android.widget.LinearLayout

class EdgeService : Service() {
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private var handle: View? = null
    private var overlay: Overlay? = null
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val p = Store(this).p
        val d = resources.displayMetrics.density
        val nm = getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("edge")
        nm.createNotificationChannel(NotificationChannel("edge2", "Swipe bar running", NotificationManager.IMPORTANCE_MIN))
        val tap = PendingIntent.getService(this, 0, Intent(this, EdgeService::class.java).setAction("open"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        startForeground(1, Notification.Builder(this, "edge2").setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle("Habit Ring").setContentText("Tap to open your circle").setContentIntent(tap).build())
        if (!android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        val bx = p.getInt("barX", if (p.getBoolean("left", false)) 0 else 100)
        val left = bx < 50
        val wantOpen = i?.action == "open"
        if (wantOpen && handle != null) { open(left); return START_STICKY }
        close(); handle?.let { wm.removeView(it) }; handle = null

        val len = (p.getInt("barLen", 120) * d).toInt()
        val thick = (p.getInt("barThick", 8) * d).toInt()
        val winH = maxOf(len, (64 * d).toInt())
        val shade = Color.argb(p.getInt("barAlpha", 80) * 255 / 100, 0x77, 0x70, 0x68)
        val pill = View(this).apply { background = GradientDrawable().apply { setColor(shade); cornerRadius = thick / 2f } }
        val box = FrameLayout(this)
        box.addView(pill, FrameLayout.LayoutParams(thick, len, Gravity.CENTER_VERTICAL or (if (bx <= 5) Gravity.RIGHT else if (bx >= 95) Gravity.LEFT else Gravity.CENTER_HORIZONTAL)))
        val inward = if (left) 1 else -1
        var x0 = 0f
        var y0 = 0f
        box.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY }
                MotionEvent.ACTION_MOVE -> if ((e.rawX - x0) * inward > 16 * d) open(left)
                MotionEvent.ACTION_UP -> if (Math.abs(e.rawX - x0) < 8 * d && Math.abs(e.rawY - y0) < 8 * d) open(left)
            }
            true
        }
        box.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (Build.VERSION.SDK_INT >= 29) v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
        }
        handle = box
        val lp = WindowManager.LayoutParams((48 * d).toInt(), winH, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.LEFT
        lp.x = (resources.displayMetrics.widthPixels - (48 * d).toInt()) * bx / 100
        lp.y = (resources.displayMetrics.heightPixels - winH) * p.getInt("barPos", 50) / 100
        wm.addView(box, lp)
        if (wantOpen) open(left)
        return START_STICKY
    }

    private fun open(left: Boolean) {
        if (overlay != null) return
        val p = Store(this).p
        val mode = p.getInt("mode", 0)
        val strength = p.getInt("strength", 50)
        val m = resources.displayMetrics
        val pct = if (p.getBoolean("auto", true)) 96 else p.getInt("size", 85)
        val size = minOf(m.widthPixels, m.heightPixels) * pct / 100
        val root = Overlay(this, left) { o -> if (overlay === o) close() }
        val ring = RingView(this) {
            close()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        val d = m.density
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        column.addView(ring, LinearLayout.LayoutParams(size, size))
        val leg = Ui.legend(this, Store(this), 15f).apply {
            setPadding((16 * d).toInt(), (10 * d).toInt(), (16 * d).toInt(), (10 * d).toInt())
            background = GradientDrawable().apply { setColor(0xEEF1EDE3.toInt()); cornerRadius = 18 * d }
        }
        column.addView(leg, LinearLayout.LayoutParams(-2, -2).apply { topMargin = (10 * d).toInt() })
        root.addView(column, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        val lp = WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
        val blur = mode == 0 && Build.VERSION.SDK_INT >= 31 && wm.isCrossWindowBlurEnabled
        if (blur) {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            lp.blurBehindRadius = 1
            root.setBackgroundColor(Color.argb(40, 0, 0, 0))
        } else if (mode != 2) root.setBackgroundColor(Color.argb(strength * 2, 0, 0, 0))
        wm.addView(root, lp)
        overlay = root
        if (blur) ValueAnimator.ofInt(1, maxOf(1, strength)).apply {
            duration = 250
            addUpdateListener { a ->
                if (overlay === root) { lp.blurBehindRadius = a.animatedValue as Int; wm.updateViewLayout(root, lp) }
            }
            start()
        }
        column.translationX = (if (left) -1f else 1f) * m.widthPixels
        column.animate().translationX(0f).setDuration(260)
    }

    private fun close() { overlay?.let { try { wm.removeView(it) } catch (e: Exception) { } }; overlay = null }
    override fun onDestroy() { close(); handle?.let { wm.removeView(it) } }
}
