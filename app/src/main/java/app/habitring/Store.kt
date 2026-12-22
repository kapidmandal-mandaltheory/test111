package app.habitring
import android.content.Context
import java.time.LocalDate

class Store(c: Context) {
    val p = c.getSharedPreferences("habits", 0)
    var habits: List<String>
        get() = p.getString("list", "Wake-up mobility\nLower-body strength\nPost-meal move\nPush and pull\nCore and hinge reset")!!
            .lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(7)
        set(v) = p.edit().putString("list", v.joinToString("\n")).apply()
    var month: Boolean
        get() = p.getBoolean("month", true)
        set(v) = p.edit().putBoolean("month", v).apply()
    private val start: Long get() {
        if (!p.contains("start")) newCycle()
        return p.getLong("start", 0)
    }
    private val base: Long get() = if (month) LocalDate.now().withDayOfMonth(1).toEpochDay() else start
    val count: Int get() = if (month) LocalDate.now().lengthOfMonth() else 42
    val today: Int get() = (LocalDate.now().toEpochDay() - base).toInt()
    fun newCycle() = p.edit().putLong("start", LocalDate.now().toEpochDay()).apply()
    fun done(h: String, d: Int) = p.getBoolean("$h|${base + d}", false)
    fun toggle(h: String, d: Int) = p.edit().putBoolean("$h|${base + d}", !done(h, d)).apply()
}
