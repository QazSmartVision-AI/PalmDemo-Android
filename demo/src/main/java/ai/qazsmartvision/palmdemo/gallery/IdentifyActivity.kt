package ai.qazsmartvision.palmdemo.gallery

import ai.qazsmartvision.palmdemo.engine.PalmSdk
import ai.qazsmartvision.palmdemo.ui.Avatar
import ai.qazsmartvision.palmdemo.Config
import ai.qazsmartvision.palmdemo.PalmDemoApp
import ai.qazsmartvision.palmdemo.R
import ai.qazsmartvision.palmdemo.enrolled.Person
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.util.Locale
import kotlin.math.roundToInt

/** Analyzes a photo and identifies its palm against the enrolled people (1:N). */
class IdentifyActivity : AppCompatActivity() {
    private lateinit var progress: View
    private lateinit var content: View
    private lateinit var errorView: View
    private lateinit var errorText: TextView

    /** A search result with the person's details resolved on the worker. */
    private class Candidate(val person: Person, val score: Float)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_identify)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        progress = findViewById(R.id.progress)
        content = findViewById(R.id.content)
        errorView = findViewById(R.id.error)
        errorText = findViewById(R.id.error_text)
        findViewById<View>(R.id.error_button).setOnClickListener { finish() }
        findViewById<View>(R.id.done).setOnClickListener { finish() }
        val uri = intent.data
        if (uri == null) finish() else identify(uri)
    }

    private fun identify(uri: Uri) {
        showOnly(progress)
        val app = PalmDemoApp.from(this)
        app.worker.execute {
            try {
                val result = PalmAnalysis.run(this, app.palm(), uri)
                val store = app.store()
                val searchStart = System.nanoTime()
                val candidates = result.template?.let { template ->
                    store.search(template, Config.TOP_MATCHES).mapNotNull { match ->
                        store.get(match.id)?.let { Candidate(it, match.score) }
                    }
                } ?: emptyList()
                val searchMillis = (System.nanoTime() - searchStart) / 1e6f
                val enrolled = store.size()
                runOnUiThread { show(result, candidates, enrolled, searchMillis) }
            } catch (error: Exception) {
                runOnUiThread { showError(getString(R.string.error_processing, error.message)) }
            }
        }
    }

    private fun show(result: PalmAnalysis, candidates: List<Candidate>, enrolled: Int,
                     searchMillis: Float) {
        if (isFinishing) return
        if (result.error != 0) {
            showError(getString(result.error))
            return
        }
        val threshold = PalmSdk.MATCH_THRESHOLD
        showOnly(content)
        findViewById<ImageView>(R.id.probe).setImageBitmap(result.photo)

        val match = findViewById<ImageView>(R.id.match)
        val title = findViewById<TextView>(R.id.result_title)
        val subtitle = findViewById<TextView>(R.id.result_subtitle)
        val candidatesCard = findViewById<View>(R.id.candidates_card)

        val best = candidates.firstOrNull()
        if (enrolled == 0) {
            title.setText(R.string.identify_empty)
            subtitle.setText(R.string.identify_empty_detail)
            match.setImageBitmap(Avatar.unknown(this))
            candidatesCard.visibility = View.GONE
            return
        }
        if (best != null && best.score > threshold) {
            title.text = best.person.name
            title.setTextColor(ContextCompat.getColor(this, R.color.live))
            subtitle.text = getString(R.string.identify_match, best.score, threshold)
            match.setImageBitmap(Avatar.of(best.person.name))
        } else {
            title.setText(R.string.identify_unknown)
            subtitle.text = getString(R.string.identify_unknown_detail, threshold)
            match.setImageBitmap(Avatar.unknown(this))
        }

        candidatesCard.visibility = View.VISIBLE
        findViewById<TextView>(R.id.candidates_title).text = getString(
            R.string.identify_candidates,
            resources.getQuantityString(R.plurals.people_count, enrolled, enrolled),
            searchMillis)
        val list = findViewById<LinearLayout>(R.id.candidates)
        list.removeAllViews()
        val inflater = LayoutInflater.from(this)
        for (candidate in candidates) {
            val row = inflater.inflate(R.layout.item_candidate, list, false)
            row.findViewById<ImageView>(R.id.candidate_avatar).setImageBitmap(Avatar.of(candidate.person.name))
            row.findViewById<TextView>(R.id.candidate_name).text = candidate.person.name
            row.findViewById<TextView>(R.id.candidate_score).text =
                String.format(Locale.US, "%.2f", candidate.score)
            val bar = row.findViewById<LinearProgressIndicator>(R.id.candidate_bar)
            bar.progress = (candidate.score * 100).roundToInt()
            bar.setIndicatorColor(ContextCompat.getColor(this,
                if (candidate.score > threshold) R.color.live else R.color.neutral_bar))
            list.addView(row)
        }
    }

    private fun showError(message: String) {
        errorText.text = message
        showOnly(errorView)
    }

    private fun showOnly(visible: View) {
        progress.visibility = if (visible === progress) View.VISIBLE else View.GONE
        content.visibility = if (visible === content) View.VISIBLE else View.GONE
        errorView.visibility = if (visible === errorView) View.VISIBLE else View.GONE
    }
}
