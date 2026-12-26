package ai.qazsmartvision.palmdemo.gallery

import ai.qazsmartvision.palmdemo.engine.PalmSdk
import ai.qazsmartvision.palmdemo.Config
import ai.qazsmartvision.palmdemo.R
import ai.qazsmartvision.palmdemo.live.PalmGate
import ai.qazsmartvision.palmdemo.ui.Images
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri

/** The template and a small copy of one photo, or the message explaining why there is none. */
internal class PalmAnalysis private constructor(
    val template: ByteArray?,
    val photo: Bitmap?,
    val error: Int,
) {
    companion object {
        /** Call on the worker thread. Enrolling also rejects cut-off and blurred palms. */
        fun run(context: Context, sdk: PalmSdk, uri: Uri, enrolling: Boolean = false): PalmAnalysis {
            val image = Images.decode(context, uri, Config.MAX_IMAGE_EDGE)
            try {
                val palm = sdk.detect(image)
                    ?: return PalmAnalysis(null, null, R.string.error_no_palm)
                if (!palm.isUsable) return PalmAnalysis(null, null, R.string.error_palm_side)
                if (enrolling && PalmGate.isCut(palm.bounds(), image.width, image.height)) {
                    return PalmAnalysis(null, null, R.string.error_cut)
                }
                if (enrolling && !sdk.isSharp(image, palm)) {
                    return PalmAnalysis(null, null, R.string.error_blurry)
                }
                return PalmAnalysis(sdk.extractTemplate(image, palm), preview(image), 0)
            } finally {
                image.recycle()
            }
        }

        /** A copy for the screen, which outlives the decoded photo. */
        private fun preview(image: Bitmap): Bitmap {
            val scale = minOf(1f, PREVIEW_EDGE / maxOf(image.width, image.height).toFloat())
            val small = Bitmap.createScaledBitmap(image,
                maxOf(1, (image.width * scale).toInt()), maxOf(1, (image.height * scale).toInt()), true)
            // createScaledBitmap returns the source itself when the size does not change.
            return if (small !== image) small else image.copy(Bitmap.Config.ARGB_8888, false)
        }

        private const val PREVIEW_EDGE = 512f
    }
}
