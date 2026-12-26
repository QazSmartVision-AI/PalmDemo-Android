package ai.qazsmartvision.palmdemo.ui

import ai.qazsmartvision.palmdemo.R
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/** In-app quickstart: how to add the Palm SDK, detect, compare, store templates and fix usual problems. */
class QuickstartActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(this@QuickstartActivity, R.color.background))
        }
        root.addView(titleBar(getString(R.string.quickstart_title), ContextCompat.getColor(this, R.color.brand_primary),
            onBack = { finish() }), ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
        }
        body.addView(text(getString(R.string.quickstart_intro), 15f, secondary = true))

        body.addView(step(1, "Add the SDK",
            text("Copy ${getString(R.string.quickstart_aar)} into libs/ and add it to the app: implementation files(\"libs/${getString(R.string.quickstart_aar)}\"). The models and the native library are inside the AAR."),
            text("Set your license in the app (Config.kt in the demo). The SDK checks it when the engine is created, for this app's package name."),
        ))
        body.addView(step(2, "Create the engine",
            text("Create one QsvPalm, reuse it, and call it off the main thread."),
            code("""
                import ai.qazsmartvision.palmsdk.QsvPalm

                val sdk = QsvPalm.create(context, licenseText)   // checks the license, loads the models
            """),
        ))
        body.addView(step(3, "Detect a palm",
            text("detect returns the palm, or null when there is none. Pass an upright, unmirrored bitmap."),
            code("""
                val palm = withContext(Dispatchers.Default) { sdk.detect(bitmap) } ?: return
                if (!palm.isUsable) return   // for example the back of the hand
                if (sdk.sharpness(bitmap, palm) < 0.4f) return   // too blurred to enroll
            """),
            text("Camera frames in YUV 4:2:0 can be passed as they are. Leave them unmirrored."),
            code("""
                val frame = YuvFrame(width, height, y, yRowStride, u, uRowStride, uPixelStride,
                    v, vRowStride, vPixelStride)
                val palm = sdk.detectYuv420(frame, rotationDegrees) ?: return
            """),
        ))
        body.addView(step(4, "Extract a template and compare",
            text("A template is the palm's features. Compare two templates for a 1:1 verification."),
            code("""
                val template = sdk.extractTemplate(bitmap, palm)
                val score = PalmTemplate.verify(enrolled, template)   // same palm when score > 0.71
            """),
            text("For a YUV frame, pass the same frame and rotation as to detectYuv420."),
            code("""
                val template = sdk.extractTemplateYuv420(frame, rotationDegrees, palm)
            """),
        ))
        body.addView(step(5, "Store a template",
            text("Save a template as 512 bytes and read it back later. Templates never leave the device."),
            code("""
                val saved: ByteArray = template.toByteArray()
                val restored = PalmTemplate.fromByteArray(saved)
            """),
        ))
        body.addView(step(6, "Thresholds",
            bullets(
                "Match (0.71): two templates of the same palm score above this.",
                "Left and right hands are different palms. Enroll them under different names.",
            ),
        ))
        body.addView(step(7, "Troubleshooting",
            bullets(
                "License error (PalmException): the license is invalid, is for another package name, or has expired. The message says which.",
                "Missing models or native library: check that the AAR is in libs/ and that the app's ABIs are included.",
                "No palm found: show the open palm to the camera, larger and well lit.",
                "The emulator's camera is a virtual scene; use a device for real palms.",
            ),
        ))

        root.addView(ScrollView(this).apply { addView(body) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun text(s: String, size: Float = 15f, secondary: Boolean = false): TextView = TextView(this).apply {
        text = s.trimIndent()
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(ContextCompat.getColor(this@QuickstartActivity,
            if (secondary) R.color.on_surface_variant else R.color.on_surface))
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun code(s: String): HorizontalScrollView {
        val view = TextView(this).apply {
            text = s.trimIndent()
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(ContextCompat.getColor(this@QuickstartActivity, R.color.on_surface))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(android.graphics.Color.WHITE)
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(view)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
        }
    }

    private fun bullets(vararg items: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        items.forEach { item ->
            addView(TextView(this@QuickstartActivity).apply {
                text = "•  $item"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(ContextCompat.getColor(this@QuickstartActivity, R.color.on_surface))
                setPadding(0, dp(3), 0, dp(3))
            })
        }
    }

    /** A numbered card with a title and its parts. */
    private fun step(number: Int, title: String, vararg parts: View): LinearLayout {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@QuickstartActivity).apply {
                text = number.toString()
                setTextColor(android.graphics.Color.WHITE)
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ContextCompat.getColor(this@QuickstartActivity, R.color.brand_primary))
                }
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            })
            addView(TextView(this@QuickstartActivity).apply {
                text = title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@QuickstartActivity, R.color.on_surface))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(10) }
            })
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(ContextCompat.getColor(this@QuickstartActivity, R.color.surface_variant))
            }
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) }
            addView(header)
            parts.forEach { addView(it) }
        }
    }
}
