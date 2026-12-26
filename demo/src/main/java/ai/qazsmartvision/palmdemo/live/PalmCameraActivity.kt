package ai.qazsmartvision.palmdemo.live

import ai.qazsmartvision.palmdemo.engine.DemoPalm
import ai.qazsmartvision.palmdemo.engine.PalmSdk
import ai.qazsmartvision.palmdemo.PalmDemoApp
import ai.qazsmartvision.palmdemo.R
import ai.qazsmartvision.palmdemo.ui.Images
import ai.qazsmartvision.palmsdk.PalmException
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.util.Size
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

/** Full-screen camera that hands upright frames to the subclass, one at a time. */
abstract class PalmCameraActivity : AppCompatActivity() {
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else fail(R.string.camera_permission_denied)
    }
    private var cameraProvider: ProcessCameraProvider? = null
    private var useFront = false

    /** True when the preview, and so the overlay, is mirrored. */
    protected var mirrored = false
        private set

    protected lateinit var boxes: PalmBoxView
    protected lateinit var hint: TextView
    private lateinit var previewView: PreviewView
    private lateinit var timing: TextView

    /** Called on the analysis thread. The frame is recycled when this returns. */
    internal abstract fun process(frame: Bitmap)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_live)
        useFront = savedInstanceState?.getBoolean(USE_FRONT) ?: false
        previewView = findViewById(R.id.preview)
        boxes = findViewById(R.id.boxes)
        hint = findViewById(R.id.hint)
        timing = findViewById(R.id.timing)
        findViewById<View>(R.id.close).setOnClickListener { finish() }
        findViewById<View>(R.id.switch_camera).setOnClickListener {
            useFront = !useFront
            boxes.clear()
            bindCamera()
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            permission.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(USE_FRONT, useFront)
    }

    /** Runs on the analysis thread, between frames. */
    protected fun onAnalysisThread(action: () -> Unit) = analysisExecutor.execute(action)

    /** Shows how long the last frame took. Call on the analysis thread; null means the step did not run. */
    protected fun showTiming(detectMs: Long, extractMs: Long?) {
        var text = getString(R.string.live_timing, detectMs, extractMs?.let { "$it ms" } ?: "-")
        Log.i("PalmTime", text)
        runOnUiThread { timing.text = text }
    }

    internal fun showPalm(palm: DemoPalm?, width: Int, height: Int, @ColorRes color: Int, label: String? = null) {
        val list = listOfNotNull(palm?.let {
            PalmBoxView.Box(it.bounds(), ContextCompat.getColor(this, color), label)
        })
        boxes.showBoxes(list, width, height, mirrored)
    }

    private fun startCamera() {
        if (!cameraEnabled) return
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                cameraProvider = future.get()
                bindCamera()
            } catch (error: Exception) {
                fail(R.string.camera_unavailable)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCamera() {
        val provider = cameraProvider ?: return
        if (isFinishing) return
        var selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        try {
            if (!provider.hasCamera(selector)) {
                useFront = !useFront
                selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            }
        } catch (error: Exception) {
            Log.w(TAG, "Camera information unavailable.", error)
        }
        mirrored = useFront
        // Preview and analysis share 16:9 so that boxes line up with the preview.
        val previewSize = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .build()
        val analysisSize = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(1280, 720),
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        val preview = Preview.Builder().setResolutionSelector(previewSize).build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(analysisSize)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        analysis.setAnalyzer(analysisExecutor) { image -> analyze(image) }
        provider.unbindAll()
        try {
            provider.bindToLifecycle(this, selector, preview, analysis)
        } catch (error: IllegalArgumentException) {
            fail(R.string.camera_unavailable)
        } catch (error: IllegalStateException) {
            fail(R.string.camera_unavailable)
        }
    }

    private fun analyze(image: ImageProxy) {
        val frame = image.use { Images.upright(it.toBitmap(), it.imageInfo.rotationDegrees) }
        try {
            process(frame)
        } catch (error: Exception) {
            // A license problem cannot be recovered from; anything else may pass.
            if (error is PalmException) {
                runOnUiThread {
                    if (!isFinishing) {
                        Toast.makeText(this, error.message, Toast.LENGTH_LONG).show()
                        finish()
                    }
                }
            } else {
                Log.w(TAG, "Frame analysis failed.", error)
            }
        } finally {
            frame.recycle()
        }
    }

    private fun fail(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        analysisExecutor.shutdown()
    }

    internal companion object {
        /** Tests turn the camera off and pass their own frames to process. */
        @Volatile var cameraEnabled = true
        private const val TAG = "PalmCamera"
        private const val USE_FRONT = "useFront"
    }
}
