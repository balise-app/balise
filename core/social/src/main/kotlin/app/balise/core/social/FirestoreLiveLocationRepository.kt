package app.balise.core.social

import app.balise.core.model.LatLon
import app.balise.core.repo.FriendPosition
import app.balise.core.repo.FriendsRepository
import app.balise.core.repo.LiveLocationRepository
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * `live/{uid}`: my last position, readable only by the uids in `allowed`.
 * expiresAt drives a Firestore TTL policy (deletes within ~24 h of expiry); readers also skip expired docs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreLiveLocationRepository(
    private val friendsRepo: FriendsRepository,
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = Firebase.firestore,
    private val now: () -> Long = System::currentTimeMillis,
) : LiveLocationRepository {

    private val live = db.collection("live")
    private val throttle = Throttle(SocialLimits.LIVE_INTERVAL_MS, now)
    @Volatile private var sharing = false

    /** Only friends: a stranger who adds me to `allowed` of their doc does not show up. */
    override fun friendsPositions(): Flow<List<FriendPosition>> = auth.uidFlow().flatMapLatest { me ->
        if (me == null) flowOf(emptyList())
        else combine(friendsRepo.friends(), live.whereArrayContains("allowed", me).snapshots()) { friends, snap ->
            val byUid = friends.associateBy { it.uid }
            val t = now()
            snap.documents.mapNotNull { d ->
                val friend = byUid[d.id] ?: return@mapNotNull null
                val expires = d.getTimestamp("expiresAt")?.toDate()?.time ?: return@mapNotNull null
                if (expires <= t) return@mapNotNull null
                val lat = d.getDouble("lat") ?: return@mapNotNull null
                val lon = d.getDouble("lon") ?: return@mapNotNull null
                // updatedAt is null for a moment while the server timestamp is pending.
                val updated = d.getTimestamp("updatedAt")?.toDate()?.time ?: t
                FriendPosition(friend, LatLon(lat, lon), d.getString("where") ?: "", updated)
            }
        }
    }

    override suspend fun share(position: LatLon, where: String, toUids: Set<String>) {
        val me = auth.currentUser?.uid ?: return
        val allowed = toUids.filter { it != me }.sorted().take(SocialLimits.MAX_ALLOWED)
        // Empty list: delete once, not on every GPS fix.
        if (allowed.isEmpty()) return if (sharing) stopSharing() else Unit
        if (!throttle.tryAcquire(allowed)) return
        live.document(me).set(
            mapOf(
                "lat" to position.lat,
                "lon" to position.lon,
                "where" to where.take(SocialLimits.MAX_WHERE),
                "allowed" to allowed,
                "updatedAt" to FieldValue.serverTimestamp(),
                "expiresAt" to Timestamp(Date(now() + SocialLimits.LIVE_TTL_MS)),
            ),
        ).await()
        sharing = true
    }

    override suspend fun stopSharing() {
        throttle.reset()
        sharing = false
        val me = auth.currentUser?.uid ?: return
        live.document(me).delete().await()
    }
}
