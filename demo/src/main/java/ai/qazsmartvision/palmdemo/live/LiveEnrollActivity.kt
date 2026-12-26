package ai.qazsmartvision.palmdemo.live

import ai.qazsmartvision.palmdemo.engine.PalmSdk
import ai.qazsmartvision.palmdemo.PalmDemoApp
import ai.qazsmartvision.palmdemo.R
import ai.qazsmartvision.palmdemo.enrolled.Names
import ai.qazsmartvision.palmdemo.enrolled.Person
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Enrolls from the live camera without a shutter: takes [SAMPLES] templates of the same palm
 * while it is held still, then asks for a name.
 */
class LiveEnrollActivity : PalmCameraActivity() {
    // Used only on the analysis thread.
    private val gate = PalmGate(PalmGate.ENROLLMENT)
    private val templates = ArrayList<ByteArray>()
    private var lastSampleAt = 0L

    /** True while the name dialog is open; frames are skipped. */
    @Volatile private var holding = false
    @Volatile private var restart = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        findViewById<TextView>(R.id.title).setText(R.string.enroll_title)
        hint.setText(R.string.capture_hint_no_palm)
        boxes.guide = PalmGate.ENROLLMENT.guide
    }

    override fun process(frame: Bitmap) {
        if (holding) return
        if (restart) {
            restart = false
            templates.clear()
            gate.reset()
        }
        val app = PalmDemoApp.from(this)
        val sdk = app.palm()
        val start = SystemClock.elapsedRealtime()
        val palm = sdk.detect(frame)
        val detectMs = SystemClock.elapsedRealtime() - start
        var extractMs: Long? = null
        var message = gate.check(palm, frame.width, frame.height)
        // A short pause between samples so they are not the same instant.
        if (message == null && SystemClock.elapsedRealtime() - lastSampleAt >= SAMPLE_GAP_MS) {
            // A blurred scan would be stored and weaken every later match.
            val sharp = sdk.isSharp(frame, palm!!)
            val extractStart = SystemClock.elapsedRealtime()
            val template = if (sharp) sdk.extractTemplate(frame, palm!!) else null
            if (sharp) extractMs = SystemClock.elapsedRealtime() - extractStart
            val first = templates.firstOrNull()
            if (template == null) {
                message = R.string.live_hint_blurry
            } else if (first != null && PalmSdk.verify(first, template) <= PalmSdk.MATCH_THRESHOLD) {
                message = R.string.live_hint_same_palm
            } else {
                templates.add(template)
                lastSampleAt = SystemClock.elapsedRealtime()
            }
        }
        showTiming(detectMs, extractMs)
        val count = templates.size
        val done = count == SAMPLES
        if (done) holding = true
        val width = frame.width
        val height = frame.height
        val similar = if (done) app.store().search(templates[0], 1).firstOrNull()
            ?.takeIf { it.score > PalmSdk.MATCH_THRESHOLD }?.let { app.store().get(it.id) } else null
        val names = if (done) app.store().people().map { it.name } else emptyList()
        val samples = if (done) ArrayList(templates) else null
        val text = message
        runOnUiThread {
            if (isFinishing) return@runOnUiThread
            showPalm(palm, width, height, if (text == null) R.color.live else R.color.brand_accent)
            hint.text = when {
                text != null && count > 0 -> getString(R.string.live_progress, getString(text), count, SAMPLES)
                text != null -> getString(text)
                else -> getString(R.string.live_progress, getString(R.string.live_hint_still), count, SAMPLES)
            }
            if (samples != null) askName(samples, similar, names)
        }
    }

    private fun askName(samples: List<ByteArray>, similar: Person?, names: List<String>) {
        val input = EditText(this).apply {
            setText(similar?.name ?: Names.random(names))
            setSingleLine()
            setSelectAllOnFocus(true)
        }
        val margin = (24 * resources.displayMetrics.density).toInt()
        val box = FrameLayout(this).apply {
            setPadding(margin, 0, margin, 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.enroll_name_label)
            .setMessage(similar?.let { getString(R.string.live_similar, it.name) })
            .setView(box)
            .setCancelable(false)
            .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
            .setNeutralButton(R.string.live_scan_again) { _, _ ->
                restart = true
                holding = false
            }
            .setPositiveButton(R.string.enroll_save) { _, _ ->
                save(input.text.toString().trim().ifEmpty { Names.random(names) }, samples)
            }
            .show()
    }

    private fun save(name: String, samples: List<ByteArray>) {
        val app = PalmDemoApp.from(this)
        app.worker.execute {
            val result = runCatching { samples.forEach { app.store().enroll(name, it) } }
            runOnUiThread {
                val message = if (result.isSuccess) getString(R.string.enroll_done, name)
                    else getString(R.string.error_processing, result.exceptionOrNull()?.message)
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    internal companion object {
        const val SAMPLES = 3
        private const val SAMPLE_GAP_MS = 400L
    }
}
