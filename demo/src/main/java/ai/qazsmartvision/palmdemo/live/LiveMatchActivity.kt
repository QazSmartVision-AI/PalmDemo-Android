package ai.qazsmartvision.palmdemo.live

import ai.qazsmartvision.palmdemo.R
import ai.qazsmartvision.palmdemo.ui.Avatar
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar

/**
 * The live camera's "Stop on match" result. "Scan again" (or Back) returns to the camera;
 * "Done" closes the camera too.
 */
class LiveMatchActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_live_match)
        val name = intent.getStringExtra(NAME).orEmpty()
        // Back, without a result, also scans again.
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        findViewById<View>(R.id.scan_again).setOnClickListener { finish() }
        findViewById<View>(R.id.done).setOnClickListener {
            setResult(RESULT_DONE)
            finish()
        }
        findViewById<ImageView>(R.id.avatar).setImageBitmap(Avatar.of(name))
        findViewById<TextView>(R.id.result_title).text = name
        findViewById<TextView>(R.id.result_subtitle).text = getString(
            R.string.identify_match, intent.getFloatExtra(SCORE, 0f), intent.getFloatExtra(THRESHOLD, 0f))
    }

    internal companion object {
        /** Result code: close the live camera as well. */
        const val RESULT_DONE = RESULT_FIRST_USER
        private const val NAME = "name"
        private const val SCORE = "score"
        private const val THRESHOLD = "threshold"

        fun intent(context: Context, name: String, score: Float, threshold: Float): Intent =
            Intent(context, LiveMatchActivity::class.java).putExtra(NAME, name).putExtra(SCORE, score)
                .putExtra(THRESHOLD, threshold)
    }
}
