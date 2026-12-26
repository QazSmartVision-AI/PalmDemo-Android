package ai.qazsmartvision.palmdemo.live

import ai.qazsmartvision.palmdemo.engine.PalmSdk
import ai.qazsmartvision.palmdemo.ui.Avatar
import ai.qazsmartvision.palmdemo.PalmDemoApp
import ai.qazsmartvision.palmdemo.R
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Identifies from the live camera (1:N).
 *
 * Two modes: "Real-time" keeps analyzing and updating the result; "Stop on match" stops once a
 * palm is identified as an enrolled person and opens [LiveMatchActivity]. "Scan again" there
 * resumes analysis; "Done" closes this screen too.
 */
class LiveIdentifyActivity : PalmCameraActivity() {
    // Used only on the analysis thread.
    private val gate = PalmGate(PalmGate.IDENTIFICATION)

    /** "Stop on match" mode; read by the analyzer. */
    @Volatile private var stopOnMatch = true
    /** True while a match is shown; frames are skipped. */
    @Volatile private var holding = false
    /** Bumped by [resume] on the UI thread, so a result from before it is not shown after it. */
    @Volatile private var session = 0
    private val matchScreen = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == LiveMatchActivity.RESULT_DONE) finish() else resume()
    }

    private lateinit var panel: View
    private lateinit var photo: ImageView
    private lateinit var title: TextView
    private lateinit var detail: TextView
    private lateinit var modeRealtime: TextView
    private lateinit var modeStop: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        findViewById<TextView>(R.id.title).setText(R.string.identify_title)
        hint.setText(R.string.capture_hint_no_palm)
        panel = findViewById(R.id.panel)
        photo = findViewById(R.id.panel_photo)
        title = findViewById(R.id.panel_title)
        detail = findViewById(R.id.panel_detail)
        modeRealtime = findViewById(R.id.mode_realtime)
        modeStop = findViewById(R.id.mode_stop)
        findViewById<View>(R.id.modes).visibility = View.VISIBLE
        setMode(getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(STOP_ON_MATCH, true))
        modeRealtime.setOnClickListener { setMode(false) }
        modeStop.setOnClickListener { setMode(true) }
    }

    private fun setMode(stop: Boolean) {
        stopOnMatch = stop
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(STOP_ON_MATCH, stop).apply()
        for ((option, selected) in listOf(modeRealtime to !stop, modeStop to stop)) {
            option.isSelected = selected
            option.backgroundTintList = ColorStateList.valueOf(if (selected) Color.WHITE else Color.TRANSPARENT)
            option.setTextColor(if (selected) ContextCompat.getColor(this, R.color.brand_primary) else Color.WHITE)
        }
    }

    /** Clears the shown result and starts analyzing again. */
    private fun resume() {
        session++
        boxes.clear()
        panel.visibility = View.GONE
        hint.visibility = View.VISIBLE
        hint.setText(R.string.capture_hint_no_palm)
        onAnalysisThread {
            gate.reset()
            holding = false
        }
    }

    override fun process(frame: Bitmap) {
        if (holding) return
        val frameSession = session
        val app = PalmDemoApp.from(this)
        val sdk = app.palm()
        val store = app.store()
        val start = SystemClock.elapsedRealtime()
        val palm = sdk.detect(frame)
        val detectMs = SystemClock.elapsedRealtime() - start
        val message = gate.check(palm, frame.width, frame.height)
        val width = frame.width
        val height = frame.height
        if (message != null) {
            showTiming(detectMs, null)
            runOnUiThread {
                if (isFinishing || frameSession != session) return@runOnUiThread
                showPalm(palm, width, height, R.color.brand_accent)
                // While the palm settles, keep the last result on screen.
                if (message != R.string.live_hint_still) {
                    panel.visibility = View.GONE
                    hint.visibility = View.VISIBLE
                    hint.setText(message)
                }
            }
            return
        }
        val extractStart = SystemClock.elapsedRealtime()
        val template = sdk.extractTemplate(frame, palm!!)
        showTiming(detectMs, SystemClock.elapsedRealtime() - extractStart)
        val best = store.search(template, 1).firstOrNull()
        val person = best?.takeIf { it.score > PalmSdk.MATCH_THRESHOLD }?.let { store.get(it.id) }
        val score = best?.score ?: 0f
        val enrolled = store.size()
        // In "Stop on match" mode, an enrolled match ends analysis and opens the result.
        val stop = stopOnMatch && person != null
        if (stop) holding = true
        runOnUiThread {
            if (isFinishing || frameSession != session) return@runOnUiThread
            if (stop) matchScreen.launch(LiveMatchActivity.intent(this, person!!.name, score, PalmSdk.MATCH_THRESHOLD))
            val color = if (person != null) R.color.live else R.color.unknown
            showPalm(palm, width, height, color, person?.name ?: getString(R.string.identify_unknown))
            hint.visibility = View.GONE
            panel.visibility = View.VISIBLE
            photo.setImageBitmap(if (person != null) Avatar.of(person.name) else Avatar.unknown(this))
            title.text = person?.name ?: getString(
                if (enrolled == 0) R.string.identify_empty else R.string.identify_unknown)
            title.setTextColor(ContextCompat.getColor(this,
                if (person != null) R.color.camera_live else R.color.camera_on_panel))
            detail.text = when {
                person != null -> getString(R.string.identify_match, score, PalmSdk.MATCH_THRESHOLD)
                enrolled == 0 -> getString(R.string.identify_empty_detail)
                else -> getString(R.string.live_unknown_detail, score, PalmSdk.MATCH_THRESHOLD)
            }
        }
    }

    private companion object {
        const val PREFS = "live_identify"
        const val STOP_ON_MATCH = "stopOnMatch"
    }
}
