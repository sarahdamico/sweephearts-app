package com.thelaststudioonearth.sweephearts.harness

import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Another household member acting from their own phone: a separate Firebase client signed in as
 * [user], whose reads and writes go through the security rules like the app's do.
 */
class MemberSession private constructor(
    val user: TestUser,
    val uid: String,
    val firestore: FirebaseFirestore,
    private val app: FirebaseApp,
) {
    /** Closes this member's connection to the emulator. */
    fun shutDown() = FirebaseEmulators.shutDownFirestore(app)

    companion object {
        fun signIn(user: TestUser): MemberSession {
            val app = FirebaseEmulators.app("member-${user.googleSubject}")
            val uid = user.signIn(FirebaseEmulators.auth(app))
            return MemberSession(user, uid, FirebaseEmulators.freshFirestore(app), app)
        }
    }
}
