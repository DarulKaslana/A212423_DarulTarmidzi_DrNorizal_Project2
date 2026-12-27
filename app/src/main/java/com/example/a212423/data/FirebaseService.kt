package com.example.a212423.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/**
 * Shared community transit post stored in Cloud Firestore ("community_transit_posts").
 */
data class CommunityTransitPost(
    val documentId: String = "",
    val uid: String = "",
    val ticketId: String = "",
    val passengerName: String = "",
    val origin: String = "",
    val destination: String = "",
    val transportType: String = "",
    val distanceKm: Double = 0.0,
    val totalFare: Double = 0.0,
    val co2SavedKg: Double = 0.0,
    val crowdStatus: String = "Moderate",
    val bookingTimestamp: String = "",
    val createdAtMs: Long = 0L
)

/**
 * Project 2 Pillar 2: Cloud Integration (Firebase Firestore + Anonymous Auth)
 * Safely checks whether Firebase has been initialized via google-services.json so the app
 * never crashes if configured later, and provides real-time Firestore read/write/delete when active.
 */
class FirebaseService(context: Context) {

    private val appContext = context.applicationContext

    val isConfigured: Boolean
        get() = FirebaseApp.getApps(appContext).isNotEmpty()

    val currentUserId: String?
        get() = if (isConfigured) FirebaseAuth.getInstance().currentUser?.uid else null

    private fun ensureAuthenticated(onReady: (uid: String) -> Unit, onError: (String) -> Unit) {
        if (!isConfigured) {
            onError("Firebase google-services.json not found in app/. Add it from Firebase Console to enable live cloud sync.")
            return
        }
        val auth = FirebaseAuth.getInstance()
        val existingUid = auth.currentUser?.uid
        if (existingUid != null) {
            onReady(existingUid)
            return
        }
        auth.signInAnonymously()
            .addOnSuccessListener { result ->
                val uid = result.user?.uid
                if (uid != null) {
                    onReady(uid)
                } else {
                    onError("Anonymous sign-in returned no UID.")
                }
            }
            .addOnFailureListener { e ->
                onError("Firebase Auth failed (enable Anonymous sign-in in Firebase Console): ${e.localizedMessage}")
            }
    }

    private var activeListener: ListenerRegistration? = null

    /**
     * Subscribes to live updates from the Firestore collection 'community_transit_posts'.
     */
    fun observeCommunityPosts(
        onPostsUpdated: (List<CommunityTransitPost>) -> Unit,
        onStatusMessage: (String) -> Unit
    ) {
        stopObserving()
        if (!isConfigured) {
            onStatusMessage("Cloud ready — add app/google-services.json & enable Firestore + Anonymous Auth to sync live.")
            return
        }

        ensureAuthenticated(
            onReady = {
                stopObserving()
                val db = FirebaseFirestore.getInstance()
                activeListener = db.collection(COLLECTION_COMMUNITY_POSTS)
                    .orderBy("createdAtMs", Query.Direction.DESCENDING)
                    .limit(25)
                    .addSnapshotListener { snapshots, error ->
                        if (error != null) {
                            onStatusMessage("Firestore listen error: ${error.localizedMessage}")
                            return@addSnapshotListener
                        }
                        val posts = snapshots?.documents?.map { doc ->
                            CommunityTransitPost(
                                documentId = doc.id,
                                uid = doc.getString("uid").orEmpty(),
                                ticketId = doc.getString("ticketId") ?: doc.id,
                                passengerName = doc.getString("passengerName") ?: "UKM Commuter",
                                origin = doc.getString("origin").orEmpty(),
                                destination = doc.getString("destination").orEmpty(),
                                transportType = doc.getString("transportType").orEmpty(),
                                distanceKm = doc.getDouble("distanceKm") ?: 0.0,
                                totalFare = doc.getDouble("totalFare") ?: 0.0,
                                co2SavedKg = doc.getDouble("co2SavedKg") ?: 0.0,
                                crowdStatus = doc.getString("crowdStatus") ?: "Moderate",
                                bookingTimestamp = doc.getString("bookingTimestamp").orEmpty(),
                                createdAtMs = doc.getLong("createdAtMs") ?: 0L
                            )
                        }.orEmpty()
                        onPostsUpdated(posts)
                        onStatusMessage("Connected to Firebase Firestore (${posts.size} community eco-trips live)")
                    }
            },
            onError = { msg -> onStatusMessage(msg) }
        )
    }

    fun stopObserving() {
        activeListener?.remove()
        activeListener = null
    }

    /**
     * Uploads a local Room transit pass to the shared Cloud Firestore community feed.
     */
    fun uploadPassToFirestore(
        ticket: TicketEntity,
        crowdStatus: String,
        onResult: (success: Boolean, message: String, uploadedPost: CommunityTransitPost?) -> Unit
    ) {
        val nowMs = System.currentTimeMillis()
        ensureAuthenticated(
            onReady = { uid ->
                val safeCrowd = if (crowdStatus in ALLOWED_CROWD_STATUSES) crowdStatus else "Moderate"
                val docId = "${ticket.ticketId.take(24)}-$nowMs"
                val passData = hashMapOf(
                    "uid" to uid,
                    "ticketId" to ticket.ticketId.take(40),
                    "passengerName" to ticket.passengerName.ifBlank { "UKM Commuter" }.take(60),
                    "origin" to ticket.origin.ifBlank { "UKM Bangi" }.take(80),
                    "destination" to ticket.destination.ifBlank { "Campus Stop" }.take(80),
                    "transportType" to ticket.transportType.ifBlank { "Bas UKM" }.take(60),
                    "distanceKm" to ticket.distanceKm.coerceIn(0.0, 500.0),
                    "totalFare" to ticket.totalFare.coerceIn(0.0, 500.0),
                    "co2SavedKg" to ticket.co2SavedKg.coerceIn(0.0, 500.0),
                    "crowdStatus" to safeCrowd,
                    "bookingTimestamp" to ticket.bookingTimestamp.ifBlank { "Just now" }.take(40),
                    "createdAtMs" to nowMs
                )

                val post = CommunityTransitPost(
                    documentId = docId,
                    uid = uid,
                    ticketId = ticket.ticketId,
                    passengerName = ticket.passengerName,
                    origin = ticket.origin,
                    destination = ticket.destination,
                    transportType = ticket.transportType,
                    distanceKm = ticket.distanceKm,
                    totalFare = ticket.totalFare,
                    co2SavedKg = ticket.co2SavedKg,
                    crowdStatus = safeCrowd,
                    bookingTimestamp = ticket.bookingTimestamp,
                    createdAtMs = nowMs
                )

                FirebaseFirestore.getInstance()
                    .collection(COLLECTION_COMMUNITY_POSTS)
                    .document(docId)
                    .set(passData)
                    .addOnSuccessListener {
                        onResult(true, "Synced pass ${ticket.ticketId} to Cloud Firestore!", post)
                    }
                    .addOnFailureListener { e ->
                        onResult(false, "Firestore upload failed: ${e.localizedMessage}", null)
                    }
            },
            onError = { err ->
                onResult(false, err, null)
            }
        )
    }

    /**
     * Deletes a community post owned by the current authenticated user.
     */
    fun deleteCommunityPost(
        documentId: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        if (!isConfigured) {
            onResult(false, "Firebase is not configured yet.")
            return
        }
        FirebaseFirestore.getInstance()
            .collection(COLLECTION_COMMUNITY_POSTS)
            .document(documentId)
            .delete()
            .addOnSuccessListener { onResult(true, "Removed post $documentId from Firestore.") }
            .addOnFailureListener { e -> onResult(false, "Delete failed: ${e.localizedMessage}") }
    }

    companion object {
        const val COLLECTION_COMMUNITY_POSTS = "community_transit_posts"
        private val ALLOWED_CROWD_STATUSES = setOf("Low Crowd", "Moderate", "Crowded")
    }
}
