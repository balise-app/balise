package app.balise.core.social

import app.balise.core.model.DaySummary
import app.balise.core.repo.BoardMetric
import app.balise.core.repo.BoardRow
import app.balise.core.repo.BoardScope
import app.balise.core.repo.FriendsRepository
import app.balise.core.repo.LeaderboardRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** `days/{uid}_{epochDay}`: day totals only. Raw tracks never leave the phone. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreLeaderboardRepository(
    private val friendsRepo: FriendsRepository,
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = Firebase.firestore,
) : LeaderboardRepository {

    private val days = db.collection("days")

    /**
     * Flagged days still go up for the friends board, with clean = false, so they never reach a resort board.
     * Out-of-range values would be rejected by the rules, so they are not sent at all.
     */
    override suspend fun publishDay(summary: DaySummary, resortId: String?, flags: Set<String>) {
        val me = auth.currentUser?.uid ?: return
        val vertical = summary.verticalM
        val topSpeed = summary.topSpeedKmh
        val bestAir = summary.bestAirS
        if (dayProblems(vertical, topSpeed, bestAir, resortId, flags).isNotEmpty()) return
        val name = db.collection("users").document(me).get().await().getString("displayName") ?: return
        days.document(dayDocId(me, summary.dateEpochDay)).set(
            mapOf(
                "uid" to me,
                "name" to name,
                "epochDay" to summary.dateEpochDay,
                "resortId" to resortId,
                "vertical" to vertical,
                "topSpeed" to topSpeed,
                "bestAir" to bestAir,
                "flags" to flags.sorted(),
                "clean" to flags.isEmpty(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override fun board(scope: BoardScope, metric: BoardMetric, resortId: String?, dateEpochDay: Long): Flow<List<BoardRow>> =
        auth.uidFlow().flatMapLatest { me ->
            when {
                me == null -> flowOf(emptyList())
                scope == BoardScope.Resort -> {
                    if (resortId == null) flowOf(emptyList())
                    else days.whereEqualTo("resortId", resortId)
                        .whereEqualTo("epochDay", dateEpochDay)
                        .whereEqualTo("clean", true)
                        .orderBy(metric.field(), Query.Direction.DESCENDING)
                        .limit(SocialLimits.RESORT_BOARD_LIMIT)
                        .snapshots()
                        .map { snap -> boardRows(snap.documents.mapNotNull { DayDoc.from(it.data.orEmpty()) }, metric, me) }
                }
                else -> friendsRepo.friends().flatMapLatest { friends ->
                    val flows = boardChunks(me, friends.map { it.uid }).map { chunk ->
                        days.whereIn(FieldPath.of("uid"), chunk).whereEqualTo("epochDay", dateEpochDay).snapshots()
                            .map { snap -> snap.documents.mapNotNull { DayDoc.from(it.data.orEmpty()) } }
                    }
                    combine(flows) { parts -> boardRows(parts.flatMap { it }, metric, me) }
                }
            }
        }
}
