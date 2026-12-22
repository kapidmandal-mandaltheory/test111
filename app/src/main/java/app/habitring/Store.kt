package app.habitring
import android.content.Context
import java.time.LocalDate

class Store(c: Context) {
    val p = c.getSharedPreferences("habits", 0)
    var habits: List<String>
        get() = p.getString("list", "Wake-up mobility\nLower-body strength\nPost-meal move\nPush and pull\nCore and hinge reset")!!
            .lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(7)
        set(v) = p.edit().putString("list", v.joinToString("\n")).apply()
    private val start: Long get() {
        if (!p.contains("start")) newCycle()
        return p.getLong("start", 0)
    }
    val today get() = (LocalDate.now().toEpochDay() - start).toInt()
    fun newCycle() = p.edit().putLong("start", LocalDate.now().toEpochDay()).apply()
    fun done(h: String, d: Int) = p.getBoolean("$h|${start + d}", false)
    fun toggle(h: String, d: Int) = p.edit().putBoolean("$h|${start + d}", !done(h, d)).apply()
}
