package com.thelaststudioonearth.sweephearts.harness

import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/** Connects test code to the local Firebase emulators started by `npm run test:ui`. */
internal object FirebaseEmulators {
    // A demo- project needs no credentials and can't reach real Firebase services, so a
    // misconfigured test can't touch real data.
    const val PROJECT_ID = "demo-sweephearts"

    // The development machine as seen from the Android emulator. The ports match firebase.json.
    const val HOST = "10.0.2.2"
    const val FIRESTORE_PORT = 8180
    const val AUTH_PORT = 9099

    private val demoOptions = FirebaseOptions.Builder()
        .setProjectId(PROJECT_ID)
        .setApplicationId("1:000000000000:android:0000000000000000")
        .setApiKey("demo-api-key")
        .build()

    private val authsOnEmulator = mutableSetOf<String>()
    private val currentFirestores = mutableMapOf<String, FirebaseFirestore>()

    /** The FirebaseApp named [name] for the demo project, created on first use. */
    fun app(name: String): FirebaseApp {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return FirebaseApp.getApps(context).firstOrNull { it.name == name }
            ?: FirebaseApp.initializeApp(context, demoOptions, name)
    }

    @Synchronized
    fun auth(app: FirebaseApp): FirebaseAuth {
        val auth = FirebaseAuth.getInstance(app)
        // The emulator can only be configured once per instance, before first use.
        if (authsOnEmulator.add(app.name)) auth.useEmulator(HOST, AUTH_PORT)
        return auth
    }

    /**
     * A new Firestore client for [app]. The previous client is shut down first, so no documents it
     * cached can leak into the next test.
     */
    @Synchronized
    fun freshFirestore(app: FirebaseApp): FirebaseFirestore {
        currentFirestores.remove(app.name)?.terminate()?.let(::await)
        val firestore = FirebaseFirestore.getInstance(app).apply {
            useEmulator(HOST, FIRESTORE_PORT)
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
        currentFirestores[app.name] = firestore
        return firestore
    }

    /** Shuts down [app]'s Firestore client, closing its connection to the emulator. */
    @Synchronized
    fun shutDownFirestore(app: FirebaseApp) {
        currentFirestores.remove(app.name)?.terminate()?.let(::await)
    }

    /**
     * Deletes every document and every account in the emulators. Shut down the clients from the
     * previous test first: the emulator can fail to clear while clients are still connected.
     */
    fun clearAll() {
        clearFirestore()
        http("DELETE", "http://$HOST:$AUTH_PORT/emulator/v1/projects/$PROJECT_ID/accounts")
    }

    // The Firestore emulator sometimes answers a clear with HTTP 500 while it is still tidying up a
    // client connection that has just closed ("Stream is already completed" in firestore-debug.log).
    // The same request succeeds moments later, so retry that one failure a few times.
    private fun clearFirestore() {
        val url = "http://$HOST:$FIRESTORE_PORT/emulator/v1/projects/$PROJECT_ID/databases/(default)/documents"
        repeat(CLEAR_ATTEMPTS - 1) {
            try {
                http("DELETE", url)
                return
            } catch (error: EmulatorHttpException) {
                if (error.status != 500) throw error
                Thread.sleep(CLEAR_RETRY_DELAY_MS)
            }
        }
        http("DELETE", url)
    }

    fun http(method: String, url: String, jsonBody: String? = null, headers: Map<String, String> = emptyMap()): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            headers.forEach(connection::setRequestProperty)
            if (jsonBody != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(jsonBody.toByteArray()) }
            }
            val status = connection.responseCode
            val isSuccess = status in 200..299
            val response = (if (isSuccess) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (!isSuccess) throw EmulatorHttpException(method, url, status, response)
            return response
        } finally {
            connection.disconnect()
        }
    }
}

private const val CLEAR_ATTEMPTS = 5
private const val CLEAR_RETRY_DELAY_MS = 300L

internal class EmulatorHttpException(method: String, url: String, val status: Int, response: String) :
    IllegalStateException("$method $url failed with HTTP $status: $response. Are the emulators running (npm run test:ui)?")

private const val TASK_TIMEOUT_SECONDS = 15L

/** Waits for a Play Services task from a test thread. Never call this on the main thread. */
internal fun <T> await(task: Task<T>): T = Tasks.await(task, TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
