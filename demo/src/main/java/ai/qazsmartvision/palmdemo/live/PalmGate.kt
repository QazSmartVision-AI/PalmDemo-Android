package ai.qazsmartvision.palmdemo.live

import ai.qazsmartvision.palmdemo.engine.DemoPalm
import ai.qazsmartvision.palmdemo.R
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Decides when a live frame is good enough to use: a usable palm, large enough, inside the frame
 * and held still. Use from one thread.
 */
internal class PalmGate(private val zone: Zone) {
    private var x = 0f
    private var y = 0f
    private var still = 0

    /**
     * Returns the hint to show, or null when this frame can be used: the whole palm must be
     * inside the guide frame, near its middle.
     */
    fun check(palm: DemoPalm?, width: Int, height: Int): Int? {
        if (palm == null || !palm.isUsable) {
            reset()
            return if (palm == null) R.string.capture_hint_no_palm else R.string.capture_hint_turn
        }
        val box = palm.bounds()
        val side = min(width, height)
        if (max(box.width(), box.height()) < zone.minSpan * side) {
            reset()
            return R.string.live_hint_closer
        }
        val part = zone.guide
        if (part != null) {
            val guide = RectF(part.left * width, part.top * height, part.right * width, part.bottom * height)
            if (box.width() > guide.width() || box.height() > guide.height()) {
                reset()
                return R.string.live_hint_farther
            }
            if (!guide.contains(box) || abs(box.centerX() - width / 2f) > zone.maxOffCenter * width ||
                abs(box.centerY() - height / 2f) > zone.maxOffCenter * height) {
                reset()
                return R.string.live_hint_center
            }
        } else if (box.left < 1 || box.top < 1 || box.right > width - 1 || box.bottom > height - 1) {
            // At or past the edge.
            reset()
            return R.string.live_hint_inside
        }
        val moved = hypot(box.centerX() - x, box.centerY() - y)
        still = if (still > 0 && moved < zone.maxShift * side) still + 1 else 1
        x = box.centerX()
        y = box.centerY()
        return if (still < STILL_FRAMES) R.string.live_hint_still else null
    }

    fun reset() {
        still = 0
    }

    /**
     * Where a live palm must be: [guide] holds the whole palm, as parts of the frame (null: anywhere
     * in it); its middle
     * may be [maxOffCenter] from the frame's; it may move [maxShift] between frames and still
     * count as held still; [minSpan] is its smallest size, as a part of the short side.
     */
    class Zone(
        private val part: FloatArray?,
        val maxOffCenter: Float, val maxShift: Float, val minSpan: Float,
    ) {
        val guide: RectF? get() = part?.let { RectF(it[0], it[1], it[2], it[3]) }
    }

    companion object {
        /** Strict: an enrolled scan is used for every later match. */
        val ENROLLMENT = Zone(floatArrayOf(0.09f, 0.15f, 0.91f, 0.85f), maxOffCenter = 0.10f, maxShift = 0.07f, minSpan = 0.5f)
        /** Loose, so that identifying stays quick: the palm only has to be whole in the frame. */
        val IDENTIFICATION = Zone(null, maxOffCenter = 0f, maxShift = 0.12f, minSpan = 0.4f)

        /** Whether the palm reaches the edge of the image, so part of it is probably missing. */
        fun isCut(box: RectF, width: Int, height: Int): Boolean {
            val margin = 0.01f * min(width, height)
            return box.left < margin || box.top < margin ||
                box.right > width - margin || box.bottom > height - margin
        }

        private const val STILL_FRAMES = 2
    }
}
