package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import java.security.MessageDigest
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.PostType
import com.example.data.model.ReactionType
import com.example.data.model.User
import com.example.util.FirestoreErrorHandler
import com.example.util.OperationType
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class OrbynCloudRepository(
    private val context: Context,
    val auth: FirebaseAuth = Firebase.auth,
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )
) {
    companion object {
        private const val TAG = "OrbynAuth"
        private const val DEFAULT_AVATAR_URL =
            "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400&auto=format&fit=crop&q=80"
        val HANDLE_REGEX = Regex("^[a-z0-9_.-]{2,32}$")

        fun sanitizeHandleInput(raw: String): String =
            raw.lowercase()
                .removePrefix("@")
                .filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '.' || ch == '-' }
                .take(32)

        fun isValidHandle(handle: String): Boolean =
            HANDLE_REGEX.matches(handle.trim().removePrefix("@").lowercase())
    }

    private val bootstrapMutex = Mutex()

    // Preserved across AuthStateListener transitions when AuthScreen unmounts right after signInWithCredential
    @Volatile
    private var pendingPreferredHandle: String? = null

    @Volatile
    private var pendingDisplayName: String? = null

    private val _lastBootstrapNotice = MutableStateFlow<String?>(null)
    val lastBootstrapNotice: StateFlow<String?> = _lastBootstrapNotice.asStateFlow()

    private val _pendingWelcomeProfile = MutableStateFlow<UserProfileDoc?>(null)
    val pendingWelcomeProfile: StateFlow<UserProfileDoc?> = _pendingWelcomeProfile.asStateFlow()

    private val _lastAuthErrorDetail = MutableStateFlow<String?>(null)
    val lastAuthErrorDetail: StateFlow<String?> = _lastAuthErrorDetail.asStateFlow()

    fun clearBootstrapNotice() {
        _lastBootstrapNotice.value = null
    }

    fun dismissWelcomeProfile() {
        _pendingWelcomeProfile.value = null
    }

    fun showBootstrapNotice(message: String) {
        _lastBootstrapNotice.value = message
    }

    fun clearAuthErrorDetail() {
        _lastAuthErrorDetail.value = null
    }

    fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Not authenticated")

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun readWebClientId(ctx: Context): String? {
        return try {
            ctx.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Log.e(TAG, "Missing default_web_client_id resource", e)
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledSha1(ctx: Context): String? {
        return try {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = ctx.packageManager.getPackageInfo(
                    ctx.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                info.signingInfo?.let { signingInfo ->
                    if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
                    else signingInfo.signingCertificateHistory
                }
            } else {
                val info = ctx.packageManager.getPackageInfo(
                    ctx.packageName,
                    PackageManager.GET_SIGNATURES
                )
                info.signatures
            }
            val cert = signatures?.firstOrNull()?.toByteArray() ?: return null
            val digest = MessageDigest.getInstance("SHA-1").digest(cert)
            digest.joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildErrorDetail(ctx: Context, e: Exception): String {
        val codePart = when (e) {
            is FirebaseAuthException -> " [${e.errorCode}]"
            is GetCredentialCustomException -> " [${e.type}]"
            is GetCredentialException -> " [${e.type}]"
            else -> ""
        }
        val msg = when (e) {
            is GetCredentialException -> e.errorMessage?.toString() ?: e.message
            else -> e.message
        }.orEmpty().trim().take(180)
        val sha1 = getInstalledSha1(ctx)
        return buildString {
            append(e.javaClass.simpleName)
            append(codePart)
            if (msg.isNotBlank()) append(": ").append(msg)
            if (sha1 != null) append("\nApp SHA-1: ").append(sha1)
            append("\nPackage: ").append(ctx.packageName)
        }
    }

    private fun mapCredentialError(e: Exception): String {
        val raw = buildString {
            append(e.message.orEmpty())
            if (e is GetCredentialException) {
                append(' ')
                append(e.type)
                append(' ')
                append(e.errorMessage?.toString().orEmpty())
            }
        }
        val isConfigError = raw.contains("DEVELOPER_ERROR", ignoreCase = true) ||
            raw.contains("10:", ignoreCase = false) ||
            raw.contains("reauth", ignoreCase = true) ||
            raw.contains("SHA-1", ignoreCase = true) ||
            raw.contains("configuration", ignoreCase = true) ||
            raw.contains("28444", ignoreCase = false) ||
            raw.contains("Cannot find a matching credential", ignoreCase = true)

        return when {
            e is GetCredentialCancellationException ->
                if (isConfigError) {
                    "We couldn't verify this app with Google. Check that the App SHA-1 below is added to Firebase Console and that the OAuth consent screen allows your account."
                } else {
                    "Sign-in was closed. Tap Continue with Google whenever you're ready."
                }
            e is NoCredentialException ->
                "No Google account was found on this phone. Please add one in your device Settings, then try again."
            e is GetCredentialUnsupportedException ->
                "Google Sign-In isn't available on this device right now. Please make sure Google Play Services is up to date."
            e is FirebaseNetworkException ->
                "No internet connection. Please check your Wi-Fi or mobile data and try again."
            e is FirebaseAuthException ->
                "We couldn't sign you in right now (${e.errorCode}). Please try again in a moment."
            isConfigError ->
                "We couldn't verify this app with Google. Check that the App SHA-1 below is added to Firebase Console and that the OAuth consent screen allows your account."
            e is GetCredentialCustomException ->
                "Something went wrong with Google Sign-In. Please try again."
            e is GetCredentialException ->
                e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: "We couldn't finish signing you in. Please try again."
            else ->
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "We couldn't finish signing you in. Please try again."
        }
    }

    suspend fun attemptAutoSignIn(context: Context): Result<FirebaseUser> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to access the active screen for Google Sign-In."))
        val webClientId = readWebClientId(activity)
            ?: return Result.failure(IllegalStateException("Google Sign-In is not configured (missing default_web_client_id)."))

        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .setServerClientId(webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).awaitResult()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Google sign-in returned no user."))
                ensureUserBootstrap(user)
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unsupported credential type."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(TAG, "Auto sign-in found no previously authorized Google account")
            Result.failure(e)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Auto sign-in cancelled or dismissed: ${e.message}")
            Result.failure(e)
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in failed: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogle(
        context: Context,
        preferredHandle: String? = null,
        preferredDisplayName: String? = null
    ): Result<FirebaseUser> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Could not open Google Sign-In window. Please restart the app and try again."))
        val webClientId = readWebClientId(activity)
            ?: return Result.failure(IllegalStateException("Google Sign-In is not configured (missing default_web_client_id)."))

        val cleanHandle = preferredHandle?.let { sanitizeHandleInput(it) }?.takeIf { it.isNotBlank() }
        if (cleanHandle != null && !HANDLE_REGEX.matches(cleanHandle)) {
            return Result.failure(
                IllegalArgumentException("User ID (@handle) must be 2–32 characters using letters, numbers, '.', '_' or '-'.")
            )
        }
        val cleanDisplayName = preferredDisplayName?.trim()?.take(60)?.ifBlank { null }

        // Save before launching Credential Manager / signInWithCredential so MainActivity bootstrap receives them
        // even if AuthStateListener immediately unmounts AuthScreen.
        pendingPreferredHandle = cleanHandle
        pendingDisplayName = cleanDisplayName
        _lastAuthErrorDetail.value = null

        return try {
            val credentialManager = CredentialManager.create(activity)
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).awaitResult()
                val user = authResult.user
                    ?: run {
                        pendingPreferredHandle = null
                        pendingDisplayName = null
                        return Result.failure(IllegalStateException("Google sign-in returned no user."))
                    }
                ensureUserBootstrap(
                    firebaseUser = user,
                    preferredHandle = cleanHandle,
                    preferredDisplayName = cleanDisplayName
                )
                Result.success(user)
            } else {
                pendingPreferredHandle = null
                pendingDisplayName = null
                _lastAuthErrorDetail.value = "Unsupported credential type: ${credential.type}"
                Result.failure(IllegalStateException("Unsupported Google credential type."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            pendingPreferredHandle = null
            pendingDisplayName = null
            _lastAuthErrorDetail.value = buildErrorDetail(activity, e)
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${_lastAuthErrorDetail.value}", e)
            Result.failure(IllegalStateException(mapCredentialError(e), e))
        } catch (e: Exception) {
            pendingPreferredHandle = null
            pendingDisplayName = null
            _lastAuthErrorDetail.value = buildErrorDetail(activity, e)
            Log.e(TAG, "Google Sign-In failed: ${_lastAuthErrorDetail.value}", e)
            Result.failure(IllegalStateException(mapCredentialError(e), e))
        }
    }

    suspend fun signOut(context: Context) = withContext(NonCancellable) {
        pendingPreferredHandle = null
        pendingDisplayName = null
        _lastBootstrapNotice.value = null
        _pendingWelcomeProfile.value = null
        _lastAuthErrorDetail.value = null
        auth.signOut()
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Credential state may already be empty
        }
    }

    suspend fun ensureUserBootstrap(
        firebaseUser: FirebaseUser,
        preferredHandle: String? = null,
        preferredDisplayName: String? = null
    ): Result<UserProfileDoc> = bootstrapMutex.withLock {
        val uid = firebaseUser.uid
        val userPath = "users/$uid"
        val effectiveHandle = preferredHandle?.let { sanitizeHandleInput(it) }?.ifBlank { null }
            ?: pendingPreferredHandle
        val effectiveDisplayName = preferredDisplayName?.trim()?.take(60)?.ifBlank { null }
            ?: pendingDisplayName

        return try {
            val userSnap = firestore.collection("users").document(uid).get().awaitResult()
            if (userSnap.exists()) {
                val existing = userSnap.toObject(UserProfileDoc::class.java)
                if (existing != null) {
                    val handleSnap = firestore.collection("handles").document(existing.username).get().awaitResult()
                    if (!handleSnap.exists() && existing.username.isNotBlank()) {
                        val handleMap = hashMapOf(
                            "uid" to uid,
                            "name" to existing.name,
                            "username" to existing.username,
                            "avatarUrl" to existing.avatarUrl,
                            "bio" to existing.bio,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        firestore.collection("handles").document(existing.username).set(handleMap).awaitResult()
                    }
                    pendingPreferredHandle = null
                    pendingDisplayName = null
                    return Result.success(existing)
                }
            }

            val displayName = effectiveDisplayName
                ?: firebaseUser.displayName?.trim()?.take(60)?.ifBlank { null }
                ?: "Orbyn Member"
            val avatarUrl = firebaseUser.photoUrl?.toString()?.take(600) ?: DEFAULT_AVATAR_URL
            val rawBase = (effectiveHandle
                ?: firebaseUser.email?.substringBefore("@")
                ?: displayName)
                .lowercase()
                .replace(Regex("[^a-z0-9_.-]"), "")
                .take(24)
                .let { if (it.length < 2) "orbyn_${uid.take(6).lowercase()}" else it }

            var chosenHandle = rawBase
            var wasHandleTaken = false
            val existingHandleSnap = firestore.collection("handles").document(chosenHandle).get().awaitResult()
            if (existingHandleSnap.exists() && existingHandleSnap.getString("uid") != uid) {
                chosenHandle = "${rawBase.take(22)}_${uid.take(5).lowercase()}"
                wasHandleTaken = true
            }

            val handleData = hashMapOf(
                "uid" to uid,
                "name" to displayName,
                "username" to chosenHandle,
                "avatarUrl" to avatarUrl,
                "bio" to "Your inner orbit on ORBYN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("handles").document(chosenHandle).set(handleData).awaitResult()

            val userData = hashMapOf(
                "uid" to uid,
                "name" to displayName,
                "username" to chosenHandle,
                "avatarUrl" to avatarUrl,
                "bio" to "Your inner orbit on ORBYN",
                "statusText" to "✨ In my close circle",
                "circleMemberUids" to emptyList<String>(),
                "streakCount" to 1,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("users").document(uid).set(userData).awaitResult()

            val created = firestore.collection("users").document(uid).get().awaitResult()
                .toObject(UserProfileDoc::class.java)
                ?: UserProfileDoc(
                    id = uid,
                    uid = uid,
                    name = displayName,
                    username = chosenHandle,
                    avatarUrl = avatarUrl,
                    bio = "Your inner orbit on ORBYN",
                    statusText = "✨ In my close circle"
                )

            pendingPreferredHandle = null
            pendingDisplayName = null
            if (effectiveHandle.isNullOrBlank() || wasHandleTaken) {
                _pendingWelcomeProfile.value = created
                if (wasHandleTaken) {
                    _lastBootstrapNotice.value = "@$rawBase is taken — you can pick a different username anytime!"
                }
            } else {
                _lastBootstrapNotice.value = "Welcome to ORBYN, $displayName! You're @$chosenHandle."
            }
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.WRITE, userPath)
            _lastBootstrapNotice.value = "Couldn't finish setting up your profile. Please try again."
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfileDoc?> {
        val path = "users/$uid"
        return firestore.collection("users")
            .document(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.toObject(UserProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            .catch { cause ->
                if (cause is Exception) FirestoreErrorHandler.logError(cause, OperationType.GET, path)
                throw cause
            }
    }

    fun observeCircleMemberProfiles(uid: String): Flow<List<UserProfileDoc>> {
        val path = "users"
        return firestore.collection("users")
            .whereArrayContains("circleMemberUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(UserProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }
            }
            .catch { cause ->
                if (cause is Exception) FirestoreErrorHandler.logError(cause, OperationType.LIST, path)
                throw cause
            }
    }

    fun observeCircleRequests(uid: String): Flow<List<CircleRequestDoc>> {
        val path = "circle_requests"
        return firestore.collection("circle_requests")
            .whereArrayContains("participantUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toObject(CircleRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { cause ->
                if (cause is Exception) FirestoreErrorHandler.logError(cause, OperationType.LIST, path)
                throw cause
            }
    }

    fun observeConversations(uid: String): Flow<List<ConversationDoc>> {
        val path = "conversations"
        return firestore.collection("conversations")
            .whereArrayContains("memberUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toObject(ConversationDoc::class.java, ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { cause ->
                if (cause is Exception) FirestoreErrorHandler.logError(cause, OperationType.LIST, path)
                throw cause
            }
    }

    fun observeMessages(conversationId: String, uid: String): Flow<List<ChatMessageDoc>> {
        val path = "conversations/$conversationId/messages"
        return firestore.collection("conversations")
            .document(conversationId)
            .collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toObject(ChatMessageDoc::class.java, ServerTimestampBehavior.ESTIMATE) }
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { cause ->
                if (cause is Exception) FirestoreErrorHandler.logError(cause, OperationType.LIST, path)
                throw cause
            }
    }

    fun observePosts(uid: String): Flow<List<PostDoc>> {
        val path = "posts"
        return firestore.collection("posts")
            .whereArrayContains("visibleToUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toObject(PostDoc::class.java, ServerTimestampBehavior.ESTIMATE) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { cause ->
                if (cause is Exception) FirestoreErrorHandler.logError(cause, OperationType.LIST, path)
                throw cause
            }
    }

    fun observeComments(postId: String, uid: String): Flow<List<CommentDoc>> {
        val path = "posts/$postId/comments"
        return firestore.collection("posts")
            .document(postId)
            .collection("comments")
            .whereArrayContains("visibleToUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toObject(CommentDoc::class.java, ServerTimestampBehavior.ESTIMATE) }
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .catch { cause ->
                if (cause is Exception) FirestoreErrorHandler.logError(cause, OperationType.LIST, path)
                throw cause
            }
    }

    suspend fun sendCircleRequestByHandle(
        rawHandle: String,
        note: String = ""
    ): Result<String> {
        val cleanHandle = rawHandle.trim().removePrefix("@").lowercase()
        if (!HANDLE_REGEX.matches(cleanHandle)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid @handle (2-32 letters, numbers, '.', '_' or '-').")
            )
        }
        return try {
            val uid = requireUserId()
            val handleDoc = firestore.collection("handles").document(cleanHandle).get().awaitResult()
            if (!handleDoc.exists()) {
                return Result.failure(
                    IllegalArgumentException(
                        "No ORBYN member found with @$cleanHandle yet. Ask them to sign in once so their @handle is registered."
                    )
                )
            }

            val target = handleDoc.toObject(HandleDirectoryDoc::class.java)
                ?: return Result.failure(IllegalArgumentException("Could not read @$cleanHandle profile."))
            if (target.uid == uid) {
                return Result.failure(IllegalArgumentException("You cannot send a Circle Request to yourself."))
            }

            val mySnap = firestore.collection("users").document(uid).get().awaitResult()
            val myProfile = mySnap.toObject(UserProfileDoc::class.java)
                ?: return Result.failure(IllegalStateException("Your profile is not initialized yet."))
            if (myProfile.circleMemberUids.size >= 12) {
                return Result.failure(IllegalStateException("Your Close Circle is already full (12/12)."))
            }
            if (target.uid in myProfile.circleMemberUids) {
                return Result.failure(IllegalStateException("@$cleanHandle is already in your Close Circle."))
            }

            val reqId = "${uid}__${target.uid}"
            val data = hashMapOf(
                "fromUid" to uid,
                "fromName" to myProfile.name.ifBlank { "Orbyn Member" },
                "fromUsername" to myProfile.username,
                "fromAvatarUrl" to myProfile.avatarUrl,
                "toUid" to target.uid,
                "toName" to target.name.ifBlank { cleanHandle },
                "toUsername" to target.username,
                "toAvatarUrl" to target.avatarUrl,
                "status" to "PENDING",
                "note" to note.trim().take(200),
                "participantUids" to listOf(uid, target.uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("circle_requests").document(reqId).set(data).awaitResult()
            Result.success("Circle request sent to @${target.username}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.WRITE, "circle_requests")
            Result.failure(e)
        }
    }

    suspend fun acceptCircleRequest(req: CircleRequestDoc): Result<Unit> {
        return try {
            val uid = requireUserId()
            val myRef = firestore.collection("users").document(uid)
            val mySnap = myRef.get().awaitResult()
            val myProfile = mySnap.toObject(UserProfileDoc::class.java)
                ?: return Result.failure(IllegalStateException("Profile not found"))

            val otherUid = if (req.fromUid == uid) req.toUid else req.fromUid
            if (otherUid !in myProfile.circleMemberUids && myProfile.circleMemberUids.size >= 12) {
                return Result.failure(IllegalStateException("Circle full (12/12). Remove a member first."))
            }

            firestore.collection("circle_requests").document(req.id).update(
                mapOf(
                    "status" to "ACCEPTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()

            if (otherUid !in myProfile.circleMemberUids) {
                myRef.update(
                    mapOf(
                        "circleMemberUids" to FieldValue.arrayUnion(otherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            }

            val sortedUids = listOf(uid, otherUid).sorted()
            val convId = "${sortedUids[0]}__${sortedUids[1]}"
            val convRef = firestore.collection("conversations").document(convId)
            val existingConv = try {
                convRef.get().awaitResult().exists()
            } catch (_: Exception) {
                false
            }
            if (!existingConv) {
                val otherName = if (req.fromUid == uid) req.toName else req.fromName
                val otherUsername = if (req.fromUid == uid) req.toUsername else req.fromUsername
                val otherAvatar = if (req.fromUid == uid) req.toAvatarUrl else req.fromAvatarUrl
                val convData = hashMapOf(
                    "groupChat" to false,
                    "groupName" to "",
                    "groupEmoji" to "🟣",
                    "creatorUid" to uid,
                    "memberUids" to sortedUids,
                    "memberNames" to mapOf(uid to myProfile.name, otherUid to otherName),
                    "memberUsernames" to mapOf(uid to myProfile.username, otherUid to otherUsername),
                    "memberAvatars" to mapOf(uid to myProfile.avatarUrl, otherUid to otherAvatar),
                    "lastMessage" to "Connected in your Close Circle",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                convRef.set(convData).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.UPDATE, "circle_requests/${req.id}")
            Result.failure(e)
        }
    }

    suspend fun syncAcceptedOutgoingRequests(
        uid: String,
        myProfile: UserProfileDoc,
        requests: List<CircleRequestDoc>
    ) {
        val acceptedNewMembers = requests
            .filter { it.fromUid == uid && it.status == "ACCEPTED" && it.toUid !in myProfile.circleMemberUids }
            .map { it.toUid }
            .distinct()
        if (acceptedNewMembers.isEmpty()) return

        val remainingSlots = (12 - myProfile.circleMemberUids.size).coerceAtLeast(0)
        val toAdd = acceptedNewMembers.take(remainingSlots)
        if (toAdd.isEmpty()) return

        try {
            val updatedList = (myProfile.circleMemberUids + toAdd).distinct().take(12)
            firestore.collection("users").document(uid).update(
                mapOf(
                    "circleMemberUids" to updatedList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    suspend fun declineOrCancelCircleRequest(requestId: String): Result<Unit> {
        return try {
            requireUserId()
            firestore.collection("circle_requests").document(requestId).delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.DELETE, "circle_requests/$requestId")
            Result.failure(e)
        }
    }

    suspend fun removeCircleMember(memberUid: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            firestore.collection("users").document(uid).update(
                mapOf(
                    "circleMemberUids" to FieldValue.arrayRemove(memberUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.UPDATE, "users")
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        groupName: String,
        groupEmoji: String,
        me: User,
        members: List<User>
    ): Result<String> {
        val cleanName = groupName.trim().take(60)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Group name cannot be blank."))
        }
        return try {
            val uid = requireUserId()
            val distinctMembers = members.filter { it.id != uid }.distinctBy { it.id }.take(12)
            if (distinctMembers.isEmpty()) {
                return Result.failure(IllegalArgumentException("Select at least one circle member."))
            }

            val allParticipants = listOf(me.copy(id = uid)) + distinctMembers
            val memberUids = allParticipants.map { it.id }
            val memberNames = allParticipants.associate { it.id to it.name.take(60).ifBlank { "Friend" } }
            val memberUsernames = allParticipants.associate { it.id to it.username.take(32) }
            val memberAvatars = allParticipants.associate { it.id to it.avatarUrl.take(600) }
            val introText = "Created group \"$cleanName\" with ${distinctMembers.size} circle friends"

            val convRef = firestore.collection("conversations").document()
            val convData = hashMapOf(
                "groupChat" to true,
                "groupName" to cleanName,
                "groupEmoji" to groupEmoji.ifBlank { "🟣" }.take(12),
                "creatorUid" to uid,
                "memberUids" to memberUids,
                "memberNames" to memberNames,
                "memberUsernames" to memberUsernames,
                "memberAvatars" to memberAvatars,
                "lastMessage" to introText,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            convRef.set(convData).awaitResult()

            val msgRef = convRef.collection("messages").document()
            val introMsgData = hashMapOf(
                "senderUid" to uid,
                "senderName" to me.name.take(60).ifBlank { "Orbyn Member" },
                "text" to introText,
                "mediaUrl" to "",
                "voiceNote" to false,
                "voiceDurationSec" to 0,
                "memberUids" to memberUids,
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(introMsgData).awaitResult()
            Result.success(convRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        me: User,
        text: String?,
        isVoiceNote: Boolean,
        voiceDurationSec: Int,
        mediaUrl: String?
    ): Result<Unit> {
        if (text.isNullOrBlank() && !isVoiceNote && mediaUrl == null) {
            return Result.success(Unit)
        }
        return try {
            val uid = requireUserId()
            val memberUids = (conversation.participants.map { it.id } + uid).distinct().take(13)
            if (memberUids.size < 2) {
                return Result.failure(IllegalStateException("Conversation needs at least 2 participants."))
            }

            val summary = when {
                isVoiceNote -> "Sent a voice note (${voiceDurationSec}s)"
                mediaUrl != null -> "Sent a sticker"
                conversation.isGroup -> "${me.name.split(" ").firstOrNull() ?: "Friend"}: ${text.orEmpty().trim()}"
                else -> text.orEmpty().trim()
            }.take(300)

            val convRef = firestore.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            val msgData = hashMapOf(
                "senderUid" to uid,
                "senderName" to me.name.take(60).ifBlank { "Orbyn Member" },
                "text" to (text?.trim()?.take(1000) ?: ""),
                "mediaUrl" to (mediaUrl?.take(600) ?: ""),
                "voiceNote" to isVoiceNote,
                "voiceDurationSec" to voiceDurationSec.coerceIn(0, 600),
                "memberUids" to memberUids,
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(msgData).awaitResult()
            convRef.update(
                mapOf(
                    "lastMessage" to summary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.CREATE, "conversations/${conversation.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun addMemberToGroup(conversationId: String, user: User): Result<Unit> {
        return try {
            requireUserId()
            val convRef = firestore.collection("conversations").document(conversationId)
            val snap = convRef.get().awaitResult()
            val doc = snap.toObject(ConversationDoc::class.java)
                ?: return Result.failure(IllegalStateException("Group not found"))
            if (user.id in doc.memberUids) return Result.success(Unit)
            if (doc.memberUids.size >= 13) {
                return Result.failure(IllegalStateException("Group has reached maximum size (13)."))
            }

            val updatedUids = doc.memberUids + user.id
            val updatedNames = doc.memberNames + (user.id to user.name.take(60))
            val updatedUsernames = doc.memberUsernames + (user.id to user.username.take(32))
            val updatedAvatars = doc.memberAvatars + (user.id to user.avatarUrl.take(600))
            convRef.update(
                mapOf(
                    "memberUids" to updatedUids,
                    "memberNames" to updatedNames,
                    "memberUsernames" to updatedUsernames,
                    "memberAvatars" to updatedAvatars,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun removeMemberFromGroup(conversationId: String, memberUid: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (memberUid == uid) {
                return Result.failure(IllegalArgumentException("You cannot remove yourself from this view."))
            }
            val convRef = firestore.collection("conversations").document(conversationId)
            val snap = convRef.get().awaitResult()
            val doc = snap.toObject(ConversationDoc::class.java)
                ?: return Result.failure(IllegalStateException("Group not found"))
            val updatedUids = doc.memberUids.filterNot { it == memberUid }
            if (updatedUids.size < 2) {
                return Result.failure(IllegalStateException("Group must keep at least 2 members."))
            }
            convRef.update(
                mapOf(
                    "memberUids" to updatedUids,
                    "memberNames" to (doc.memberNames - memberUid),
                    "memberUsernames" to (doc.memberUsernames - memberUid),
                    "memberAvatars" to (doc.memberAvatars - memberUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun createPost(
        author: User,
        circleMemberUids: List<String>,
        type: PostType,
        mediaUrl: String?,
        thoughtText: String?,
        filterName: String,
        caption: String,
        location: String?,
        isCloseFriendsOnly: Boolean
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val visibleTo = (listOf(uid) + circleMemberUids).distinct().take(13)
            val postRef = firestore.collection("posts").document()
            val data = hashMapOf(
                "authorUid" to uid,
                "authorName" to author.name.take(60).ifBlank { "Orbyn Member" },
                "authorUsername" to author.username.take(32),
                "authorAvatarUrl" to author.avatarUrl.take(600),
                "type" to type.name,
                "mediaUrl" to (mediaUrl?.take(600) ?: ""),
                "thoughtText" to (thoughtText?.take(500) ?: ""),
                "thoughtGradientIndex" to (0..3).random(),
                "filterName" to filterName.take(40),
                "caption" to caption.take(500),
                "location" to (location?.trim()?.take(80) ?: ""),
                "closeFriendsOnly" to isCloseFriendsOnly,
                "visibleToUids" to visibleTo,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            postRef.set(data).awaitResult()
            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.CREATE, "posts")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(postId: String, currentReactions: Map<String, String>, reaction: ReactionType): Result<Unit> {
        return try {
            val uid = requireUserId()
            val updated = currentReactions.toMutableMap()
            if (updated[uid] == reaction.name) {
                updated.remove(uid)
            } else {
                updated[uid] = reaction.name
            }
            firestore.collection("posts").document(postId).update(
                mapOf(
                    "reactions" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.UPDATE, "posts/$postId")
            Result.failure(e)
        }
    }

    suspend fun addComment(
        postId: String,
        author: User,
        visibleToUids: List<String>,
        text: String
    ): Result<Unit> {
        val cleanText = text.trim().take(500)
        if (cleanText.isBlank()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            val audience = (visibleToUids + uid).distinct().take(13)
            val commentRef = firestore.collection("posts")
                .document(postId)
                .collection("comments")
                .document()
            val data = hashMapOf(
                "authorUid" to uid,
                "authorName" to author.name.take(60).ifBlank { "Orbyn Member" },
                "authorUsername" to author.username.take(32),
                "authorAvatarUrl" to author.avatarUrl.take(600),
                "text" to cleanText,
                "visibleToUids" to audience,
                "createdAt" to FieldValue.serverTimestamp()
            )
            commentRef.set(data).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.CREATE, "posts/$postId/comments")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        name: String,
        username: String,
        bio: String,
        avatarUrl: String,
        statusText: String
    ): Result<Unit> {
        val cleanHandle = username.trim().removePrefix("@").lowercase()
        if (!HANDLE_REGEX.matches(cleanHandle)) {
            return Result.failure(
                IllegalArgumentException("Handle must be 2-32 chars (a-z, 0-9, '.', '_', '-').")
            )
        }
        val cleanName = name.trim().take(60).ifBlank { "Orbyn Member" }
        val cleanBio = bio.trim().take(240)
        val cleanAvatar = avatarUrl.trim().take(600)
        val cleanStatus = statusText.trim().take(120)

        return try {
            val uid = requireUserId()
            val userRef = firestore.collection("users").document(uid)
            val currentSnap = userRef.get().awaitResult()
            val currentDoc = currentSnap.toObject(UserProfileDoc::class.java)
                ?: return Result.failure(IllegalStateException("Profile not found"))

            val handleRef = firestore.collection("handles").document(cleanHandle)
            val handleSnap = handleRef.get().awaitResult()
            if (handleSnap.exists() && handleSnap.getString("uid") != uid) {
                return Result.failure(IllegalArgumentException("@$cleanHandle is already taken by someone else."))
            }

            if (handleSnap.exists()) {
                handleRef.update(
                    mapOf(
                        "name" to cleanName,
                        "avatarUrl" to cleanAvatar,
                        "bio" to cleanBio,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            } else {
                handleRef.set(
                    hashMapOf(
                        "uid" to uid,
                        "name" to cleanName,
                        "username" to cleanHandle,
                        "avatarUrl" to cleanAvatar,
                        "bio" to cleanBio,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            }

            if (currentDoc.username.isNotBlank() && currentDoc.username != cleanHandle) {
                try {
                    firestore.collection("handles").document(currentDoc.username).delete().awaitResult()
                } catch (_: Exception) {
                    // Best-effort cleanup of old handle
                }
            }

            userRef.update(
                mapOf(
                    "name" to cleanName,
                    "username" to cleanHandle,
                    "bio" to cleanBio,
                    "avatarUrl" to cleanAvatar,
                    "statusText" to cleanStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.UPDATE, "users")
            Result.failure(e)
        }
    }

    suspend fun incrementStreak(nextStreak: Int) {
        try {
            val uid = requireUserId()
            firestore.collection("users").document(uid).update(
                mapOf(
                    "streakCount" to nextStreak.coerceAtLeast(0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.logError(e, OperationType.UPDATE, "users")
        }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exc ->
        if (cont.isActive) cont.resumeWithException(exc)
    }
    addOnCanceledListener {
        cont.cancel()
    }
}
