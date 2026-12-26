package ai.qazsmartvision.palmdemo.gallery

import ai.qazsmartvision.palmdemo.engine.PalmSdk
import ai.qazsmartvision.palmdemo.PalmDemoApp
import ai.qazsmartvision.palmdemo.R
import ai.qazsmartvision.palmdemo.enrolled.Names
import ai.qazsmartvision.palmdemo.enrolled.Person
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout

/** Analyzes a photo and enrolls its palm under a name. */
class EnrollActivity : AppCompatActivity() {
    private lateinit var progress: View
    private lateinit var content: View
    private lateinit var errorView: View
    private lateinit var errorText: TextView
    private lateinit var face: ImageView
    private lateinit var matchHint: TextView
    private lateinit var nameLayout: TextInputLayout
    private lateinit var name: MaterialAutoCompleteTextView
    private lateinit var save: MaterialButton

    private var analysis: PalmAnalysis? = null
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_enroll)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        progress = findViewById(R.id.progress)
        content = findViewById(R.id.content)
        errorView = findViewById(R.id.error)
        errorText = findViewById(R.id.error_text)
        face = findViewById(R.id.face)
        matchHint = findViewById(R.id.match_hint)
        nameLayout = findViewById(R.id.name_layout)
        name = findViewById(R.id.name)
        save = findViewById(R.id.save)
        findViewById<View>(R.id.error_button).setOnClickListener { finish() }
        save.setOnClickListener { enroll() }
        name.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                nameLayout.error = null
                updateSave()
            }
        })
        val uri = intent.data
        if (uri == null) finish() else analyze(uri)
    }

    private fun analyze(uri: Uri) {
        showOnly(progress)
        val app = PalmDemoApp.from(this)
        app.worker.execute {
            try {
                val result = PalmAnalysis.run(this, app.palm(), uri, enrolling = true)
                val store = app.store()
                val best = result.template?.let { store.search(it, 1).firstOrNull() }
                    ?.takeIf { it.score > PalmSdk.MATCH_THRESHOLD }
                val similar = best?.let { store.get(it.id) }
                val similarScore = best?.score ?: 0f
                val names = store.people().map { it.name }
                runOnUiThread { show(result, similar, similarScore, names) }
            } catch (error: Exception) {
                runOnUiThread { showError(getString(R.string.error_processing, error.message)) }
            }
        }
    }

    private fun show(result: PalmAnalysis, similar: Person?, similarScore: Float, names: List<String>) {
        if (isFinishing) return
        if (result.error != 0) {
            showError(getString(result.error))
            return
        }
        analysis = result
        showOnly(content)
        face.setImageBitmap(result.photo)
        name.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, names))
        if (similar != null) {
            // Probably someone already enrolled: suggest adding this photo to them.
            matchHint.visibility = View.VISIBLE
            matchHint.text = getString(R.string.enroll_similar, similar.name, similarScore)
            name.setText(similar.name, false)
        } else {
            matchHint.visibility = View.GONE
            name.setText(Names.random(names), false)
        }
        updateSave()
    }

    private fun enroll() {
        val current = analysis ?: return
        if (saving) return
        val template = current.template ?: return
        val value = name.text?.toString()?.trim().orEmpty()
        if (value.isEmpty()) {
            nameLayout.error = getString(R.string.enroll_name_required)
            return
        }
        saving = true
        updateSave()
        val app = PalmDemoApp.from(this)
        app.worker.execute {
            try {
                val store = app.store()
                val existing = store.findByName(value) != null
                val person = store.enroll(value, template)
                runOnUiThread {
                    Toast.makeText(this,
                        if (existing) getString(R.string.enroll_added_photo, person.name, person.photoCount)
                        else getString(R.string.enroll_done, person.name),
                        Toast.LENGTH_LONG).show()
                    finish()
                }
            } catch (error: Exception) {
                runOnUiThread {
                    saving = false
                    updateSave()
                    Toast.makeText(this, getString(R.string.error_processing, error.message),
                        Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun updateSave() {
        val hasName = !name.text?.toString()?.trim().isNullOrEmpty()
        save.isEnabled = analysis != null && hasName && !saving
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
