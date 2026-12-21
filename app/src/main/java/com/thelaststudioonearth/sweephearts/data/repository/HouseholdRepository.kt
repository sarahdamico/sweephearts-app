package com.thelaststudioonearth.sweephearts.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.thelaststudioonearth.sweephearts.di.AppGraph
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "household_settings")

data class FirebaseTestResult(
    val isSuccess: Boolean,
    val message: String,
    val latencyMs: Long = 0,
    val appName: String = "",
    val projectId: String = ""
)

class HouseholdRepository(
    private val context: Context,
    private val clock: Clock = AppGraph.container.clock,
) {
    private val householdKey = stringPreferencesKey("household_id")
    private val firestore: FirebaseFirestore = AppGraph.container.firestore

    val householdId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[householdKey] ?: generateDefaultHouseholdId()
    }

    suspend fun getHouseholdIdOnce(): String {
        return householdId.first()
    }

    suspend fun setHouseholdId(newId: String) {
        val cleanId = newId.trim().uppercase()
        if (cleanId.isNotBlank()) {
            context.dataStore.edit { prefs ->
                prefs[householdKey] = cleanId
            }
        }
    }

    suspend fun testFirebaseConnection(): FirebaseTestResult {
        val startTime = clock.millis()
        return try {
            val app = FirebaseApp.getInstance()
            val appName = app.name
            val projectId = app.options.projectId ?: "unknown"

            // Write and read test doc to verify Firestore read/write capabilities
            val testDocRef = firestore.collection("_system_pings").document("ping_test")
            val payload = mapOf(
                "timestamp" to clock.millis(),
                "status" to "ok"
            )
            testDocRef.set(payload).await()
            val snapshot = testDocRef.get().await()

            val latency = clock.millis() - startTime
            if (snapshot.exists()) {
                FirebaseTestResult(
                    isSuccess = true,
                    message = "Connected! Successfully wrote & read from Firestore.",
                    latencyMs = latency,
                    appName = appName,
                    projectId = projectId
                )
            } else {
                FirebaseTestResult(
                    isSuccess = false,
                    message = "Write succeeded but test document was not found.",
                    latencyMs = latency,
                    appName = appName,
                    projectId = projectId
                )
            }
        } catch (e: Exception) {
            FirebaseTestResult(
                isSuccess = false,
                message = "Connection failed: ${e.localizedMessage ?: "Unknown error"}",
                latencyMs = clock.millis() - startTime
            )
        }
    }

    private fun generateDefaultHouseholdId(): String {
        val randomSuffix = UUID.randomUUID().toString().take(6).uppercase()
        return "HH-$randomSuffix"
    }
}
