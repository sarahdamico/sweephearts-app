package com.thelaststudioonearth.sweephearts.data.connection

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

enum class ConnectionStatus {
    /** Signed in, but Firestore hasn't confirmed anything from the server yet. */
    Connecting,
    Online,
    Offline,
}

/** Whether Firestore's view of the signed-in user's data is live. */
private enum class ServerSync { NotSignedIn, Waiting, Live, CacheOnly }

/**
 * Whether the app can reach Firebase, from two signals: Android's view of the network, and whether
 * Firestore is serving the signed-in user's profile from the server or only from its cache. The
 * app has no offline mode, so screens use this to say when what they show may be out of date.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ConnectionMonitor(
    private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val connectTimeout: Duration = 10.seconds,
) {
    private val retries = MutableStateFlow(0)

    val status: Flow<ConnectionStatus> = combine(networkAvailable(), serverSync(), retries) { network, sync, _ ->
        network to sync
    }.transformLatest { (network, sync) ->
        when {
            !network -> emit(ConnectionStatus.Offline)
            sync == ServerSync.CacheOnly -> emit(ConnectionStatus.Offline)
            sync == ServerSync.Live || sync == ServerSync.NotSignedIn -> emit(ConnectionStatus.Online)
            else -> {
                // Firestore keeps trying quietly when it can't connect, so give up waiting after a
                // while and report the app as offline.
                emit(ConnectionStatus.Connecting)
                delay(connectTimeout)
                emit(ConnectionStatus.Offline)
            }
        }
    }.distinctUntilChanged()
        // The wait above is real time. Running it here keeps it so whatever collects the status,
        // including a UI test whose screen coroutines run on a slower test clock.
        .flowOn(Dispatchers.Default)

    /** Starts waiting for the server again, for a Retry button. */
    fun retry() {
        retries.value++
    }

    private fun networkAvailable(): Flow<Boolean> = callbackFlow {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        fun hasInternet() = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(hasInternet())
            }

            override fun onLost(network: Network) {
                trySend(hasInternet())
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(hasInternet())
            }
        }
        trySend(hasInternet())
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun serverSync(): Flow<ServerSync> = signedInUid().flatMapLatest { uid ->
        if (uid == null) {
            flowOf(ServerSync.NotSignedIn)
        } else {
            callbackFlow {
                trySend(ServerSync.Waiting)
                // Firestore answers from the phone's cache before the server replies, so a cached
                // answer only means the connection was lost once the server has answered at least once.
                var serverHasAnswered = false
                val registration = firestore.collection("users").document(uid)
                    .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                        when {
                            // A failed listener says nothing about the connection; other parts of the
                            // app report the error itself.
                            error != null -> Unit
                            snapshot == null -> Unit
                            !snapshot.metadata.isFromCache -> {
                                serverHasAnswered = true
                                trySend(ServerSync.Live)
                            }
                            serverHasAnswered -> trySend(ServerSync.CacheOnly)
                            else -> trySend(ServerSync.Waiting)
                        }
                    }
                awaitClose { registration.remove() }
            }
        }
    }.distinctUntilChanged()

    private fun signedInUid(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()
}
