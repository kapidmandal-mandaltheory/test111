package app.habitring
import android.app.*
import android.content.*
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.widget.*
import org.json.JSONObject
import java.net.URL

class MainActivity : Activity() {
    private val s by lazy { Store(this) }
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
        if (s.p.getBoolean("update", true)) update(false)
    }
    override fun onDestroy() { unregisterReceiver(receiver); super.onDestroy() }
    override fun onResume() { super.onResume(); build() }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    private fun restart() { if (s.p.getBoolean("on", false)) startForegroundService(Intent(this, EdgeService::class.java)) }

    private fun build() {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply { orientation = 1; setPadding(pad, pad * 2, pad, pad * 2) }
        fun text(t: String, size: Float = 16f) = col.addView(TextView(this).apply {
            text = t; textSize = size; setTextColor(0xFF33312E.toInt()); setPadding(0, pad, 0, pad / 3)
            typeface = android.graphics.Typeface.SERIF })
        fun button(t: String, f: () -> Unit) = col.addView(Button(this).apply { text = t; isAllCaps = false; setOnClickListener { f() } })
        fun switch(t: String, key: String, def: Boolean, f: (Boolean) -> Unit = {}) = col.addView(Switch(this).apply {
            text = t; isChecked = s.p.getBoolean(key, def); setPadding(0, pad / 2, 0, pad / 2)
            setOnCheckedChangeListener { _, v -> s.p.edit().putBoolean(key, v).apply(); f(v) } })
        fun slider(t: String, key: String, def: Int, lo: Int) { text(t); col.addView(SeekBar(this).apply {
            min = lo; max = 100; progress = s.p.getInt(key, def)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar, v: Int, u: Boolean) { s.p.edit().putInt(key, v).apply() }
                override fun onStartTrackingTouch(b: SeekBar) {}
                override fun onStopTrackingTouch(b: SeekBar) {}
            }) }) }
        fun choice(key: String, def: Int, vararg names: String, f: (Int) -> Unit) = col.addView(RadioGroup(this).apply {
            names.forEachIndexed { i, n -> addView(RadioButton(context).apply { text = n; id = i + 1 }) }
            check(def + 1)
            setOnCheckedChangeListener { _, id -> f(id - 1) } })

        text("Habit Ring", 30f)
        col.addView(RingView(this) { toast("Edit your habits below") })
        text("Your habits, one per line (up to 7)")
        val edit = EditText(this).apply { setText(s.habits.joinToString("\n")) }
        col.addView(edit)
        button("Save habits") { s.habits = edit.text.lines().map { it.trim() }.filter { it.isNotEmpty() }; build() }
        button("Start a new 42-day cycle") {
            AlertDialog.Builder(this).setMessage("Start again at day 1? The current circle will be cleared.")
                .setPositiveButton("Start again") { _, _ -> s.newCycle(); build() }.setNegativeButton("Cancel", null).show()
        }
        text("Edge swipe", 22f)
        switch("Show swipe handle", "on", false) { on ->
            if (!on) stopService(Intent(this, EdgeService::class.java))
            else if (Settings.canDrawOverlays(this)) restart()
            else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        text("Swipe inward from the grey bar on the screen edge, or just tap it. Start on the bar, not at the very edge of the screen.", 13f)
        button("Show the circle now (test)") {
            if (Settings.canDrawOverlays(this)) startForegroundService(Intent(this, EdgeService::class.java).setAction("open"))
            else toast("Turn on Show swipe handle and allow Display over other apps first")
        }
        choice("left", if (s.p.getBoolean("left", false)) 0 else 1, "Left edge", "Right edge") {
            s.p.edit().putBoolean("left", it == 0).apply(); restart() }
        text("Background behind the circle")
        choice("mode", s.p.getInt("mode", 0), "Blur (Android 12+, otherwise dim)", "Dim", "Clear") { s.p.edit().putInt("mode", it).apply() }
        slider("Blur or dim strength", "strength", 50, 0)
        switch("Fit circle to screen automatically", "auto", true)
        slider("Circle size when automatic is off", "size", 85, 50)
        text("Updates", 22f)
        switch("Check GitHub for updates on open", "update", true)
        button("Check now") { update(true) }
        setContentView(ScrollView(this).apply { setBackgroundColor(0xFFF1EDE3.toInt()); addView(col) })
        if (Settings.canDrawOverlays(this)) restart()
    }

    private fun update(manual: Boolean) = Thread {
        try {
            val json = JSONObject(URL("https://api.github.com/repos/${getString(R.string.repo)}/releases/latest").readText())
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
