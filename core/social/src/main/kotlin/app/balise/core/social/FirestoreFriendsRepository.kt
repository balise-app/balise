package app.balise.core.social

import app.balise.core.repo.Friend
import app.balise.core.repo.FriendRequest
import app.balise.core.repo.FriendsRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Handshake, so each side writes only its own friends list:
 * 1. A creates friendRequests/{A}_{B} (pending).
 * 2. B accepts: one batch writes users/B/friends/A and sets the request to accepted.
 * 3. A's [friends] flow sees the accepted request, writes users/A/friends/B and deletes the request.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreFriendsRepository(
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = Firebase.firestore,
) : FriendsRepository {

    private val requests = db.collection("friendRequests")
    private fun friendsOf(uid: String) = db.collection("users").document(uid).collection("friends")

    override fun friends(): Flow<List<Friend>> = auth.uidFlow().flatMapLatest { me ->
        if (me == null) flowOf(emptyList()) else channelFlow {
            launch {
                requests.whereEqualTo("from", me).whereEqualTo("status", "accepted").snapshots().collect { snap ->
                    snap.documents.forEach { doc ->
                        val to = doc.getString("to") ?: return@forEach
                        runCatching {
                            friendsOf(me).document(to).set(
                                mapOf("name" to doc.getString("toName"), "colour" to doc.getLong("toColour"), "since" to FieldValue.serverTimestamp()),
                            ).await()
                            doc.reference.delete().await()
                        }
                    }
                }
            }
            friendsOf(me).snapshots().map { snap ->
                snap.documents.map { Friend(it.id, it.getString("name") ?: "", it.getLong("colour") ?: colourFor(it.id)) }
                    .sortedBy { it.name.lowercase() }
            }.collect { send(it) }
        }
    }

    override fun requests(): Flow<List<FriendRequest>> = auth.uidFlow().flatMapLatest { me ->
        if (me == null) flowOf(emptyList())
        else requests.whereEqualTo("to", me).whereEqualTo("status", "pending").snapshots().map { snap ->
            snap.documents.mapNotNull { d -> d.getString("from")?.let { FriendRequest(it, d.getString("fromName") ?: "") } }
        }
    }

    override suspend fun sendRequest(email: String): Result<Unit> = runCatching {
        val me = auth.currentUser?.uid ?: error("Not signed in")
        val to = db.collection("emailIndex").document(email.trim().lowercase()).get().await().getString("uid")
            ?: error("No Balise account with that email")
        require(to != me) { "That is your own email" }
        val profile = db.collection("users").document(me).get().await()
        requests.document(requestDocId(me, to)).set(
            mapOf(
                "from" to me,
                "to" to to,
                "fromName" to profile.getString("displayName"),
                "fromColour" to profile.getLong("colour"),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }

    override suspend fun answer(fromUid: String, accept: Boolean) {
        val me = auth.currentUser?.uid ?: return
        val ref = requests.document(requestDocId(fromUid, me))
        if (!accept) {
            ref.delete().await()
            return
        }
        val req = ref.get().await()
        val profile = db.collection("users").document(me).get().await()
        db.batch()
            .set(
                friendsOf(me).document(fromUid),
                mapOf("name" to req.getString("fromName"), "colour" to req.getLong("fromColour"), "since" to FieldValue.serverTimestamp()),
            )
            .update(ref, mapOf("status" to "accepted", "toName" to profile.getString("displayName"), "toColour" to profile.getLong("colour")))
            .commit().await()
    }
}
