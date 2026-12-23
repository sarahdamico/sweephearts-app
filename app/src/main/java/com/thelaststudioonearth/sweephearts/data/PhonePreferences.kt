package com.thelaststudioonearth.sweephearts.data

import android.content.Context

/**
 * Small settings this phone keeps for each person signed in on it, such as their Chores tab filters.
 * These are choices about how the app looks, not household data, so keeping them on the phone fits
 * the online-only rule (docs/adr/0001-online-only-no-local-data.md).
 */
interface PhonePreferences {
    fun get(uid: String, key: String): String?

    fun set(uid: String, key: String, value: String)
}

/** [PhonePreferences] kept in the app's private SharedPreferences, which outlive closing the app. */
class SharedPhonePreferences(context: Context) : PhonePreferences {
    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    override fun get(uid: String, key: String): String? = prefs.getString(storedKey(uid, key), null)

    override fun set(uid: String, key: String, value: String) {
        prefs.edit().putString(storedKey(uid, key), value).apply()
    }

    private fun storedKey(uid: String, key: String) = "$uid/$key"

    private companion object {
        const val FILE_NAME = "sweephearts_phone_preferences"
    }
}

/** [PhonePreferences] that last only as long as this object, for tests. */
class MemoryPhonePreferences : PhonePreferences {
    private val values = mutableMapOf<Pair<String, String>, String>()

    override fun get(uid: String, key: String): String? = values[uid to key]

    override fun set(uid: String, key: String, value: String) {
        values[uid to key] = value
    }
}
