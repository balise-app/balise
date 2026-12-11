package app.balise.core.social

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import app.balise.core.repo.Account
import app.balise.core.repo.AuthRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Google (Credential Manager) and email sign-in. [serverClientId] is the `default_web_client_id`
 * string resource that the google-services plugin generates.
 */
class FirebaseAuthRepository(
    private val appContext: Context,
    private val serverClientId: String,
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = Firebase.firestore,
) : AuthRepository {

    override val account: Flow<Account?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.toAccount()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun signInWithGoogle(activity: Any): Result<Account> = runCatching {
        val context = activity as Context
        val manager = CredentialManager.create(context)
        val response = try {
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(true)
                .build()
            manager.getCredential(context, GetCredentialRequest.Builder().addCredentialOption(option).build())
        } catch (_: NoCredentialException) {
            // No Google account on the bottom sheet: show the full "Sign in with Google" flow instead.
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            manager.getCredential(context, GetCredentialRequest.Builder().addCredentialOption(option).build())
        }
        val idToken = GoogleIdTokenCredential.createFrom(response.credential.data).idToken
        val user = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await().user!!
        ensureProfile(user)
        user.toAccount()
    }

    override suspend fun signInWithEmail(email: String, password: String, create: Boolean): Result<Account> = runCatching {
        val e = email.trim()
        val result = if (create) auth.createUserWithEmailAndPassword(e, password).await()
        else auth.signInWithEmailAndPassword(e, password).await()
        val user = result.user!!
        ensureProfile(user)
        user.toAccount()
    }

    override suspend fun signOut() {
        auth.signOut()
        runCatching { CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest()) }
    }

    /**
     * Deletes every doc this user owns, then the auth user. Firebase may answer
     * FirebaseAuthRecentLoginRequiredException: the UI should sign in again and retry.
     * The profile is recreated on next sign-in, so a half-done delete heals itself.
     */
    override suspend fun deleteAccount(): Result<Unit> = runCatching {
        val user = auth.currentUser ?: error("Not signed in")
        val uid = user.uid
        db.collection("live").document(uid).delete().await()
        db.collection("days").whereEqualTo("uid", uid).get().await().documents.forEach { it.reference.delete().await() }
        val friends = db.collection("users").document(uid).collection("friends").get().await().documents
        friends.forEach { f ->
            // Remove me from their list too; rules let the friend named in the doc id delete it.
            runCatching { db.collection("users").document(f.id).collection("friends").document(uid).delete().await() }
            f.reference.delete().await()
        }
        for (field in listOf("from", "to")) {
            db.collection("friendRequests").whereEqualTo(field, uid).get().await().documents.forEach { it.reference.delete().await() }
        }
        user.email?.lowercase()?.let { db.collection("emailIndex").document(it).delete().await() }
        db.collection("users").document(uid).delete().await()
        user.delete().await()
        Unit
    }

    /** Creates users/{uid} and emailIndex/{email} when missing. Checked on every sign-in, not only the first. */
    private suspend fun ensureProfile(user: FirebaseUser) {
        val ref = db.collection("users").document(user.uid)
        if (ref.get().await().exists()) return
        val name = profileName(user.displayName, user.email)
        val email = user.email?.lowercase()
        val batch = db.batch()
        batch.set(
            ref,
            mapOf(
                "displayName" to name,
                "nameLower" to name.lowercase(),
                "emailLower" to email,
                "colour" to colourFor(user.uid),
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        )
        if (email != null) batch.set(db.collection("emailIndex").document(email), mapOf("uid" to user.uid))
        batch.commit().await()
    }

    private fun FirebaseUser.toAccount(): Account {
        val provider = providerData.map { it.providerId }.firstOrNull { it != "firebase" } ?: "password"
        return Account(uid, profileName(displayName, email), email, provider)
    }
}

/** Display name for a new profile: the account name, else the part of the email before @. Fits the rules' 40 chars. */
internal fun profileName(displayName: String?, email: String?): String =
    (displayName?.trim()?.takeIf { it.isNotEmpty() } ?: email?.substringBefore('@')?.takeIf { it.isNotEmpty() } ?: "Rider")
        .take(SocialLimits.MAX_NAME)
