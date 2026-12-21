package com.thelaststudioonearth.sweephearts.harness

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Clock
import java.time.Instant

/**
 * Writes test data straight into the Firestore emulator, bypassing the security rules, so a test
 * can start from any state. Field values may be String, Boolean, Int, Long, Double, Instant
 * (stored as a timestamp), null, List, or Map.
 */
class Seeder(private val clock: Clock) {

    /** Creates the document at [path], such as "households/home/chores/dishes". */
    fun document(path: String, fields: Map<String, Any?>) {
        val segments = path.split('/')
        require(segments.size % 2 == 0) { "A document path has an even number of segments: $path" }
        val collectionPath = segments.dropLast(1).joinToString("/")
        val documentId = segments.last()
        val url = "${documentUrl(collectionPath)}?documentId=$documentId"
        val body = JSONObject().put("fields", encodeFields(fields)).toString()
        // The emulator treats the "owner" token as an administrator that the rules don't apply to.
        FirebaseEmulators.http("POST", url, body, mapOf("Authorization" to "Bearer owner"))
    }

    /** Whether the document at [path] exists, read as an administrator. */
    fun documentExists(path: String): Boolean {
        val connection = URL(documentUrl(path)).openConnection() as HttpURLConnection
        return try {
            connection.setRequestProperty("Authorization", "Bearer owner")
            when (val status = connection.responseCode) {
                200 -> true
                404 -> false
                else -> error("Checking $path failed with HTTP $status")
            }
        } finally {
            connection.disconnect()
        }
    }

    /** A user document, as the sign-in flow creates it. */
    fun user(uid: String, name: String, householdIds: List<String> = emptyList(), currentHouseholdId: String? = householdIds.firstOrNull()) {
        document(
            "users/$uid",
            mapOf(
                "name" to name,
                "householdIds" to householdIds,
                "currentHouseholdId" to currentHouseholdId,
                "createdAt" to clock.instant(),
            ),
        )
    }

    /**
     * A household whose members are [members] (user ID to display name), plus a user document for
     * each member that lists it and makes it current. The first member is recorded as the creator.
     */
    fun household(id: String, name: String, members: Map<String, String>) {
        require(members.isNotEmpty()) { "A household needs at least one member." }
        val now = clock.instant()
        document(
            "households/$id",
            mapOf(
                "name" to name,
                "members" to members.mapValues { (_, memberName) -> mapOf("name" to memberName, "joinedAt" to now) },
                "createdAt" to now,
                "createdBy" to members.keys.first(),
                "shoppingTrip" to null,
            ),
        )
        members.forEach { (uid, memberName) -> user(uid, memberName, householdIds = listOf(id)) }
    }

    private fun encodeFields(fields: Map<*, *>): JSONObject = JSONObject().apply {
        fields.forEach { (key, value) -> put(key as String, encodeValue(value)) }
    }

    private fun encodeValue(value: Any?): JSONObject = JSONObject().apply {
        when (value) {
            null -> put("nullValue", JSONObject.NULL)
            is String -> put("stringValue", value)
            is Boolean -> put("booleanValue", value)
            is Int, is Long -> put("integerValue", value.toString())
            is Double -> put("doubleValue", value)
            is Instant -> put("timestampValue", value.toString())
            is List<*> -> put("arrayValue", JSONObject().put("values", JSONArray(value.map(::encodeValue))))
            is Map<*, *> -> put("mapValue", JSONObject().put("fields", encodeFields(value)))
            else -> throw IllegalArgumentException("Can't seed a ${value::class.simpleName}: $value")
        }
    }

    private fun documentUrl(path: String) =
        "http://${FirebaseEmulators.HOST}:${FirebaseEmulators.FIRESTORE_PORT}/v1/projects/" +
            "${FirebaseEmulators.PROJECT_ID}/databases/(default)/documents/$path"
}
