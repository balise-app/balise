package app.balise.core.repo

import app.balise.core.model.DaySummary
import app.balise.core.model.LatLon
import kotlinx.coroutines.flow.Flow

data class Account(val uid: String, val displayName: String, val email: String?, val provider: String)

data class Friend(val uid: String, val name: String, val colorArgb: Long)

data class FriendRequest(val fromUid: String, val fromName: String)

enum class BoardScope { Friends, Resort }
enum class BoardMetric { Vertical, Speed, Air }

data class BoardRow(val uid: String, val name: String, val value: Double, val isMe: Boolean)

data class FriendPosition(val friend: Friend, val position: LatLon, val where: String, val updatedMs: Long)

interface AuthRepository {
    val account: Flow<Account?>
    /** [activity] is an Activity context, needed by Credential Manager. */
    suspend fun signInWithGoogle(activity: Any): Result<Account>
    suspend fun signInWithEmail(email: String, password: String, create: Boolean): Result<Account>
    suspend fun signOut()
    suspend fun deleteAccount(): Result<Unit>
}

interface FriendsRepository {
    fun friends(): Flow<List<Friend>>
    fun requests(): Flow<List<FriendRequest>>
    suspend fun sendRequest(email: String): Result<Unit>
    suspend fun answer(fromUid: String, accept: Boolean)
}

interface LeaderboardRepository {
    /** Uploads only day totals, after the client anti-cheat checks passed. */
    suspend fun publishDay(summary: DaySummary, resortId: String?, flags: Set<String>)
    fun board(scope: BoardScope, metric: BoardMetric, resortId: String?, dateEpochDay: Long): Flow<List<BoardRow>>
}

/** Opt-in per day, only for chosen friends, off at Stop, deleted after 24 h. */
interface LiveLocationRepository {
    fun friendsPositions(): Flow<List<FriendPosition>>
    suspend fun share(position: LatLon, where: String, toUids: Set<String>)
    suspend fun stopSharing()
}
