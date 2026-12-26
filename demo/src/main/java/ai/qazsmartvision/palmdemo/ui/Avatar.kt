package ai.qazsmartvision.palmdemo.ui

import ai.qazsmartvision.palmdemo.R
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * The round pictures that stand for people. A palm crop would not tell a person who it is, and
 * is biometric data, so none is shown or stored.
 */
internal object Avatar {
    private const val SIZE = 256
    private val COLORS = intArrayOf(
        0xFF1F5FC9.toInt(), 0xFF00796B.toInt(), 0xFF2E7D32.toInt(), 0xFF8E24AA.toInt(),
        0xFFC2185B.toInt(), 0xFFD84315.toInt(), 0xFF5D4037.toInt(), 0xFF455A64.toInt(),
    )

    /** The name's initial on a color; a name always gets the same color. */
    fun of(name: String): Bitmap {
        val clean = name.trim()
        val color = COLORS[Math.floorMod(clean.lowercase(Locale.ROOT).hashCode(), COLORS.size)]
        val initial = if (clean.isEmpty()) "?"
            else String(Character.toChars(clean.codePointAt(0))).uppercase(Locale.getDefault())
        return circle(color) { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.WHITE
                textSize = SIZE * 0.46f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            val metrics = paint.fontMetrics
            canvas.drawText(initial, SIZE / 2f, SIZE / 2f - (metrics.ascent + metrics.descent) / 2, paint)
        }
    }

    /** A hand on gray, for a palm that matches nobody. */
    fun unknown(context: Context): Bitmap = circle(ContextCompat.getColor(context, R.color.neutral_bar)) { canvas ->
        val icon = ContextCompat.getDrawable(context, R.drawable.ic_hand)!!.mutate()
        icon.setTint(Color.WHITE)
        icon.setBounds(SIZE / 4, SIZE / 4, SIZE * 3 / 4, SIZE * 3 / 4)
        icon.draw(canvas)
    }

    private fun circle(color: Int, content: (Canvas) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawCircle(SIZE / 2f, SIZE / 2f, SIZE / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        content(canvas)
        return bitmap
    }
}
