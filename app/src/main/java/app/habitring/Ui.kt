package app.habitring
import android.content.Context
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.widget.LinearLayout
import android.widget.TextView

object Ui {
    private val colors = intArrayOf(0xFFD0605E.toInt(), 0xFFE39A47.toInt(), 0xFFD9BC48.toInt(), 0xFF5FA672.toInt(),
        0xFF4C9BB5.toInt(), 0xFF6F82CF.toInt(), 0xFFAF6DB3.toInt())
    fun color(i: Int) = colors[i % colors.size]
    fun tint(c: Int, a: Int) = (c and 0xFFFFFF) or (a shl 24)

    fun legend(c: Context, s: Store, size: Float): LinearLayout {
        val box = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val today = s.today
        s.habits.forEachIndexed { i, h ->
            val ok = today in 0 until s.count && s.done(h, today)
            box.addView(TextView(c).apply {
                text = SpannableString("\u25CF  " + h + (if (ok) "   \u2713" else "")).apply {
                    setSpan(ForegroundColorSpan(color(i)), 0, 1, 0)
                }
                textSize = size
                setTextColor(0xFF33312E.toInt())
                setPadding(0, 6, 0, 6)
            })
        }
        return box
    }
}
