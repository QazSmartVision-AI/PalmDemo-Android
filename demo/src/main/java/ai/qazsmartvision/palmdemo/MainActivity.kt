package ai.qazsmartvision.palmdemo

import ai.qazsmartvision.palmdemo.enrolled.EnrolledActivity
import ai.qazsmartvision.palmdemo.gallery.EnrollActivity
import ai.qazsmartvision.palmdemo.gallery.IdentifyActivity
import ai.qazsmartvision.palmdemo.live.LiveEnrollActivity
import ai.qazsmartvision.palmdemo.live.LiveIdentifyActivity
import ai.qazsmartvision.palmdemo.ui.QuickstartActivity
import ai.qazsmartvision.palmsdk.PalmException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Home: Enroll, Identify, the list of enrolled palms, the quickstart and the license status. */
class MainActivity : AppCompatActivity() {
    private var target: Class<*> = IdentifyActivity::class.java
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) open(uri)
    }
    private lateinit var enrolledCount: TextView
    private var licenseError: Throwable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        if (savedInstanceState?.getBoolean(ENROLLING) == true) target = EnrollActivity::class.java
        enrolledCount = findViewById(R.id.enrolled_count)
        findViewById<View>(R.id.card_enroll).setOnClickListener {
            choose(R.string.enroll_title, EnrollActivity::class.java, LiveEnrollActivity::class.java)
        }
        findViewById<View>(R.id.card_identify).setOnClickListener {
            choose(R.string.identify_title, IdentifyActivity::class.java, LiveIdentifyActivity::class.java)
        }
        findViewById<View>(R.id.card_enrolled).setOnClickListener {
            startActivity(Intent(this, EnrolledActivity::class.java))
        }
        findViewById<View>(R.id.card_quickstart).setOnClickListener {
            startActivity(Intent(this, QuickstartActivity::class.java))
        }
        findViewById<View>(R.id.card_license).setOnClickListener { showLicenseDetails() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** Loads the models and counts the enrolled palms. */
    private fun refresh() {
        val app = PalmDemoApp.from(this)
        // The SDK (and its license) is created once; a failure here is shown on the license card.
        app.worker.execute {
            val error = runCatching { app.palm() }.exceptionOrNull()
            runOnUiThread { showLicense(error) }
        }
        app.worker.execute {
            val count = app.store().size()
            runOnUiThread {
                enrolledCount.text = resources.getQuantityString(R.plurals.people_count, count, count)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(ENROLLING, target == EnrollActivity::class.java)
    }

    /** error is null when QsvPalm.create succeeded (the license is activated). */
    private fun showLicense(error: Throwable?) {
        if (isFinishing) return
        licenseError = error
        val active = error == null
        val subtitle = findViewById<TextView>(R.id.license_subtitle)
        val icon = findViewById<ImageView>(R.id.license_icon)
        val color = ContextCompat.getColor(this, if (active) R.color.live else R.color.spoof)
        subtitle.text = if (error == null) getString(R.string.license_active)
            else getString(R.string.license_problem, error.message)
        subtitle.setTextColor(color)
        icon.setImageResource(if (active) R.drawable.ic_shield else R.drawable.ic_error)
        icon.imageTintList = ColorStateList.valueOf(color)
        icon.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this,
            if (active) R.color.live_container else R.color.spoof_container))
    }

    private fun showLicenseDetails() {
        val error = licenseError
        val text = StringBuilder()
        if (error == null) {
            text.append("Status: Activated\n")
        } else {
            val code = (error as? PalmException)?.code
            text.append("Status: Not activated").append(code?.let { " ($it)" } ?: "").append('\n')
            text.append(error.message).append('\n')
        }
        text.append("This app: ").append(packageName)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.license_details_title)
            .setMessage(text.toString())
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /** Live camera, or a gallery photo shown on the photo screen. */
    private fun choose(title: Int, photoScreen: Class<*>, liveScreen: Class<*>) {
        target = photoScreen
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setItems(arrayOf<CharSequence>(getString(R.string.source_live),
                getString(R.string.source_gallery))) { _, which ->
                if (which == 0) startActivity(Intent(this, liveScreen))
                else pickImage.launch("image/*")
            }
            .show()
    }

    private fun open(uri: Uri) {
        startActivity(Intent(this, target).setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private companion object {
        const val ENROLLING = "enrolling"
    }
}
