package ai.qazsmartvision.palmdemo.engine

import ai.qazsmartvision.palmdemo.Config
import ai.qazsmartvision.palmsdk.Palm
import ai.qazsmartvision.palmsdk.PalmTemplate
import ai.qazsmartvision.palmsdk.QsvPalm
import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF

/** A detected palm. */
internal class DemoPalm(private val box: RectF, val isUsable: Boolean, val source: Palm) {
    fun bounds(): RectF = RectF(box)
}

/** The Palm SDK behind the calls the demo makes. Templates are the SDK's serialized bytes. */
internal class PalmSdk private constructor(private val sdk: QsvPalm) {
    fun detect(image: Bitmap): DemoPalm? =
        sdk.detect(image)?.let { DemoPalm(it.bounds(), it.isUsable, it) }

    fun extractTemplate(image: Bitmap, palm: DemoPalm): ByteArray =
        sdk.extractTemplate(image, palm.source).toByteArray()

    /** False for a palm too blurred to enroll. */
    fun isSharp(image: Bitmap, palm: DemoPalm): Boolean =
        sdk.sharpness(image, palm.source) >= Config.MIN_SHARPNESS

    companion object {
        /** Scores above this are the same palm. */
        const val MATCH_THRESHOLD = Config.MATCH_THRESHOLD
        val TEMPLATE_SIZE = PalmTemplate.SIZE

        fun verify(a: ByteArray, b: ByteArray): Float =
            PalmTemplate.verify(PalmTemplate.fromByteArray(a), PalmTemplate.fromByteArray(b))

        /** Checks the license and loads the models. */
        fun create(context: Context): PalmSdk = PalmSdk(QsvPalm.create(context, Config.LICENSE))
    }
}
