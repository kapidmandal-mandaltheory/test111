package app.habitring
import android.app.*
import android.content.*
import android.content.pm.PackageInstaller
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.URL

private val INK = 0xFF33312E.toInt()
private val PAPER = 0xFFF1EDE3.toInt()
private val CARD = 0xFFFFFBF2.toInt()

class MainActivity : Activity() {
    private val s by lazy { Store(this) }
    private var tab = 0
    private lateinit var col: LinearLayout
    private lateinit var scroll: ScrollView
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION)
                @Suppress("DEPRECATION") startActivity(i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!)
            else toast("Update was not installed")
        }
    }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, IntentFilter("app.habitring.INSTALL"), RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, IntentFilter("app.habitring.INSTALL"))
        val dp = resources.displayMetrics.density
        val pad = (16 * dp).toInt()
        col = LinearLayout(this).apply { orientation = 1; setPadding(pad, pad, pad, pad) }
        scroll = ScrollView(this).apply { addView(col) }
        val bar = TabBar(this, listOf("Today", "Habits", "Bar", "More")) { tab = it; build(); scroll.scrollTo(0, 0) }
        val root = LinearLayout(this).apply { orientation = 1; setBackgroundColor(PAPER) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(bar, LinearLayout.LayoutParams(-1, (64 * dp).toInt()).apply { setMargins(pad, 0, pad, pad / 2) })
        setContentView(root)
        window.statusBarColor = PAPER
        window.navigationBarColor = PAPER
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (s.p.getBoolean("update", true)) update(false)
    }
    override fun onDestroy() { unregisterReceiver(receiver); super.onDestroy() }
    override fun onResume() { super.onResume(); build(); if (Settings.canDrawOverlays(this)) restart() }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    private fun restart() { if (s.p.getBoolean("on", false)) startForegroundService(Intent(this, EdgeService::class.java)) }
    private fun go(i: Intent) = try { startActivity(i) } catch (e: Exception) { toast("Not available on this phone") }

    private fun build() {
        col.removeAllViews()
        val dp = resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()
        var cur: LinearLayout = col
        fun text(t: CharSequence, size: Float = 15f, color: Int = INK, bold: Boolean = false) = cur.addView(TextView(this).apply {
            text = t; textSize = size; setTextColor(color); setPadding(0, px(6), 0, px(6))
            typeface = Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL) })
        fun card(title: String?, body: () -> Unit) {
            val c = LinearLayout(this).apply {
                orientation = 1; setPadding(px(18), px(12), px(18), px(16)); elevation = px(2).toFloat()
                background = GradientDrawable().apply { setColor(CARD); cornerRadius = px(22).toFloat(); setStroke(px(1), 0x22000000) } }
            col.addView(c, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, px(14)) })
            val prev = cur; cur = c
            if (title != null) text(title, 20f, bold = true)
            body(); cur = prev
        }
        fun button(t: String, primary: Boolean = false, f: () -> Unit) = cur.addView(Button(this).apply {
            text = t; isAllCaps = false; textSize = 15f; setTextColor(if (primary) PAPER else INK); stateListAnimator = null
            background = GradientDrawable().apply { setColor(if (primary) INK else 0x00000000); cornerRadius = px(14).toFloat(); setStroke(px(1), INK) }
            setOnClickListener { f() } }, LinearLayout.LayoutParams(-1, px(48)).apply { setMargins(0, px(4), 0, px(4)) })
        fun switch(t: String, key: String, def: Boolean, f: (Boolean) -> Unit = {}) = cur.addView(Switch(this).apply {
            text = t; textSize = 15f; setTextColor(INK); isChecked = s.p.getBoolean(key, def); setPadding(0, px(8), 0, px(8))
            setOnCheckedChangeListener { _, v -> s.p.edit().putBoolean(key, v).apply(); f(v) } })
        fun slider(t: String, key: String, def: Int, lo: Int, hi: Int = 100) { text(t, 14f); cur.addView(SeekBar(this).apply {
            min = lo; max = hi; progress = s.p.getInt(key, def)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar, v: Int, u: Boolean) { s.p.edit().putInt(key, v).apply() }
                override fun onStartTrackingTouch(b: SeekBar) {}
                override fun onStopTrackingTouch(b: SeekBar) { restart() }
            }) }) }
        fun choice(def: Int, vararg names: String, f: (Int) -> Unit) = cur.addView(RadioGroup(this).apply {
            names.forEachIndexed { i, n -> addView(RadioButton(context).apply { text = n; textSize = 15f; setTextColor(INK); id = i + 1 }) }
            check(def + 1)
            setOnCheckedChangeListener { _, id -> f(id - 1) } })
        val grey = 0xFF7A756B.toInt()

        when (tab) {
            0 -> {
                text("Habit Ring", 32f, bold = true)
                val done = s.habits.count { s.today in 0 until s.count && s.done(it, s.today) }
                text("Today: $done of ${s.habits.size} habits done", 15f, grey)
                card(null) {
                    val w = resources.displayMetrics.widthPixels - px(32 + 36 + 2)
                    cur.addView(RingView(this) { toast("Open the Habits tab to edit") }, LinearLayout.LayoutParams(w, w))
                }
                card("Which strip is which") {
                    cur.addView(Ui.legend(this, s, 16f))
                    text("Each habit has its own colour. The first habit is the outer ring. Today is outlined in dark.", 13f, grey)
                }
                card("Calendar view") {
                    choice(if (s.month) 0 else 1, "Current month", "42-day cycle") { s.month = it == 0; build() }
                    text("Tip: hold the centre of the circle to switch the view.", 13f, grey)
                }
            }
            1 -> {
                text("Habits", 32f, bold = true)
                card("Your habits") {
                    text("One per line, up to 7. The first line is the outer ring.", 13f, grey)
                    val edit = EditText(this).apply { setText(s.habits.joinToString("\n")); setTextColor(INK); minLines = 4 }
                    cur.addView(edit)
                    button("Save habits", true) { s.habits = edit.text.lines().map { it.trim() }.filter { it.isNotEmpty() }; build() }
                }
                card("Colours") { cur.addView(Ui.legend(this, s, 16f)) }
                card("42-day cycle") {
                    text("Start the 42-day cycle again at day 1. Your month view is not affected.", 13f, grey)
                    button("Start a new cycle") {
                        AlertDialog.Builder(this).setMessage("Start again at day 1 of the 42-day cycle?")
                            .setPositiveButton("Start again") { _, _ -> s.newCycle(); build() }.setNegativeButton("Cancel", null).show()
                    }
                }
            }
            2 -> {
                text("Swipe bar", 32f, bold = true)
                card("Bar") {
                    switch("Show swipe bar", "on", false) { on ->
                        if (!on) stopService(Intent(this, EdgeService::class.java))
                        else if (Settings.canDrawOverlays(this)) restart()
                        else go(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    }
                    text("Swipe inward from the bar, or tap it. Swipe the circle back toward its edge, tap outside it, or press Back to close. Start on the bar, not at the very edge.", 13f, grey)
                    button("Show the circle now (test)", true) {
                        if (Settings.canDrawOverlays(this)) startForegroundService(Intent(this, EdgeService::class.java).setAction("open"))
                        else toast("Turn on Show swipe bar and allow Display over other apps first")
                    }
                }
                card("Position and size") {
                    slider("Across the screen: left edge to right edge", "barX", if (s.p.getBoolean("left", false)) 0 else 100, 0)
                    button("Snap to left edge") { s.p.edit().putInt("barX", 0).apply(); restart(); build() }
                    button("Snap to right edge") { s.p.edit().putInt("barX", 100).apply(); restart(); build() }
                    slider("Up and down", "barPos", 50, 0)
                    slider("Length (dp)", "barLen", 120, 40, 300)
                    slider("Thickness (dp)", "barThick", 8, 4, 24)
                    slider("Visibility", "barAlpha", 80, 20)
                }
                card("Background behind the circle") {
                    choice(s.p.getInt("mode", 0), "Blur (Android 12+, otherwise dim)", "Dim", "Clear") { s.p.edit().putInt("mode", it).apply() }
                    slider("Blur or dim strength", "strength", 50, 0)
                }
                card("Circle size") {
                    switch("Fit to screen automatically", "auto", true)
                    slider("Size when automatic is off", "size", 85, 50)
                }
            }
            else -> {
                text("More", 32f, bold = true)
                card("Phone settings") {
                    button("App settings") { go(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
                    button("Display over other apps permission") { go(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
                    button("Hide or change the notification") {
                        go(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName).putExtra(Settings.EXTRA_CHANNEL_ID, "edge2")) }
                    button("Battery settings") { go(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
                card("Updates") {
                    switch("Check GitHub for updates on open", "update", true)
                    button("Check now", true) { update(true) }
                }
                card("About this version") {
                    val pi = packageManager.getPackageInfo(packageName, 0)
                    @Suppress("DEPRECATION") val code = pi.versionCode
                    val fmt = java.text.SimpleDateFormat("d MMM yyyy, HH:mm", java.util.Locale.getDefault())
                    val last = s.p.getLong("lastCheck", 0)
                    text("Version ${pi.versionName} (build $code)\nInstalled: ${fmt.format(pi.lastUpdateTime)}\n" +
                        "Updates from: ${getString(R.string.repo)}\nLast update check: ${if (last == 0L) "never" else fmt.format(last)}\n" +
                        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                        "View: ${if (s.month) "current month" else "42-day cycle"}, habits: ${s.habits.size}/7", 14f)
                }
            }
        }
    }

    private fun update(manual: Boolean) = Thread {
        try {
            val json = JSONObject(URL("https://api.github.com/repos/${getString(R.string.repo)}/releases/latest").readText())
            s.p.edit().putLong("lastCheck", System.currentTimeMillis()).apply()
            val v = json.getString("tag_name").removePrefix("v").toInt()
            @Suppress("DEPRECATION") val mine = packageManager.getPackageInfo(packageName, 0).versionCode
            runOnUiThread {
                if (v <= mine) { if (manual) toast("You have the latest version") }
                else AlertDialog.Builder(this).setMessage("Version 1.$v is ready.")
                    .setPositiveButton("Update") { _, _ -> install(json.getJSONArray("assets").getJSONObject(0).getString("browser_download_url")) }
                    .setNegativeButton("Later", null).show()
            }
        } catch (e: Exception) { if (manual) runOnUiThread { toast("Could not check. Connect to the internet and confirm a public release exists.") } }
    }.start()

    private fun install(url: String) {
        if (!packageManager.canRequestPackageInstalls()) {
            toast("Allow installs for Habit Ring, then tap Check now")
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        toast("Downloading update")
        Thread {
            try {
                val pi = packageManager.packageInstaller
                val id = pi.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
                pi.openSession(id).use { session ->
                    session.openWrite("apk", 0, -1).use { out ->
                        URL(url).openStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                    session.commit(PendingIntent.getBroadcast(this, id, Intent("app.habitring.INSTALL").setPackage(packageName), flags).intentSender)
                }
            } catch (e: Exception) { runOnUiThread { toast("Download failed. Try again.") } }
        }.start()
    }
}
