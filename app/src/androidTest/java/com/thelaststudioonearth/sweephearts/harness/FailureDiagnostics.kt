package com.thelaststudioonearth.sweephearts.harness

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.printToLog
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.File

/**
 * When a test fails, saves a screenshot and logs the screen's semantics tree, so a failure on the
 * emulator can be diagnosed afterwards. Declare it with a higher rule order than the other rules,
 * so it runs while the app is still open.
 *
 * Screenshots land in the app's external files directory, under `test-failures/`; pull them with
 * `adb pull /sdcard/Android/data/com.thelaststudioonearth.sweephearts/files/test-failures`.
 */
class FailureDiagnostics(private val compose: ComposeTestRule) : TestWatcher() {

    override fun failed(error: Throwable, description: Description) {
        val testName = "${description.testClass.simpleName}.${description.methodName}"
        // Every window is printed, since a dialog or an open menu is a separate root.
        runCatching { compose.onAllNodes(isRoot(), useUnmergedTree = true).printToLog("$TAG:$testName", maxDepth = Int.MAX_VALUE) }
            .onFailure { Log.w(TAG, "Couldn't print the semantics tree for $testName", it) }
        runCatching { saveScreenshot(testName) }
            .onFailure { Log.w(TAG, "Couldn't save a screenshot for $testName", it) }
    }

    private fun saveScreenshot(testName: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val screenshot = checkNotNull(instrumentation.uiAutomation.takeScreenshot()) { "No screenshot" }
        val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "test-failures").apply { mkdirs() }
        val file = File(directory, "$testName.png")
        file.outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "Saved failure screenshot to ${file.absolutePath}")
    }

    private companion object {
        const val TAG = "TestFailure"
    }
}
