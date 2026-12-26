package ai.qazsmartvision.palmdemo

import ai.qazsmartvision.palmdemo.engine.PalmSdk
import ai.qazsmartvision.palmdemo.enrolled.PalmStore
import android.app.Application
import android.content.Context
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Owns the SDK instance, the enrolled-palm store and the background worker. */
class PalmDemoApp : Application() {
    /** Background thread for image decoding, inference and storage. */
    internal val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private var sdk: PalmSdk? = null
    private var palms: PalmStore? = null

    /** Loads the models on first use. Call off the main thread. */
    @Synchronized
    internal fun palm(): PalmSdk = sdk ?: PalmSdk.create(this).also { sdk = it }

    @Synchronized
    internal fun store(): PalmStore = palms ?: PalmStore(File(filesDir, "palms")).also { palms = it }

    internal companion object {
        fun from(context: Context): PalmDemoApp = context.applicationContext as PalmDemoApp
    }
}
