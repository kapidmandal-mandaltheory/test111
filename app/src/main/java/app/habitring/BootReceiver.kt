package app.habitring
import android.content.*
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        try {
            if (Store(c).p.getBoolean("on", false) && Settings.canDrawOverlays(c))
                c.startForegroundService(Intent(c, EdgeService::class.java))
        } catch (e: Exception) { }
    }
}
