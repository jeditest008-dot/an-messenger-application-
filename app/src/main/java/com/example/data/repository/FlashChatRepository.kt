package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.audio.FlashSong
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.Follow
import com.example.data.model.Friendship
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SnapFilter
import com.example.data.model.SnapMessage
import com.example.data.model.Story
import com.example.data.model.UserLocation
import com.example.data.model.UserProfile
import com.example.data.model.UsernameLookup
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.EncodedReelMedia
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class FlashChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.handleListenerErrors(
        uid: String,
        operationType: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleListenerErrors(uid, OperationType.GET, path)
        )
    }

    fun observeFriendships(userId: String): Flow<List<Friendship>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "friendships"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Friendship::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<SnapMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SnapMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeStories(userId: String): Flow<List<Story>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "stories"
        emitAll(
            db.collection(path)
                .whereArrayContains("viewerUids", uid)
                .snapshots()
                .map { snapshot ->
                    val cutoffMillis = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
                    snapshot.toObjects(
                        Story::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { story ->
                        val tsMillis = (story.createdAt ?: Timestamp.now()).toDate().time
                        tsMillis >= cutoffMillis
                    }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeReels(userId: String): Flow<List<Reel>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "reels"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Reel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeReelComments(userId: String, reelId: String): Flow<List<ReelComment>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        require(reelId.isNotBlank()) { "Reel ID cannot be blank" }
        val path = "reels/$reelId/comments"
        emitAll(
            db.collection("reels").document(reelId).collection("comments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReelComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "follows"
        emitAll(
            db.collection(path)
                .whereEqualTo("followerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Follow::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.followedId }.toSet()
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeCalls(userId: String): Flow<List<CallSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "calls"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CallSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeLocations(userId: String): Flow<List<UserLocation>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "locations"
        emitAll(
            db.collection(path)
                .whereArrayContains("viewerUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserLocation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun ensureUserInitialized(): Result<UserProfile> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val resolvedUid = requireUserId()
            val firebaseUser = auth.currentUser!!
            val userRef = db.collection("users").document(resolvedUid)
            val existingSnap = userRef.get().await()
            if (existingSnap.exists()) {
                val existingProfile = existingSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: error("Failed to parse existing profile")
                ensureSelfConversation(existingProfile)
                return Result.success(existingProfile)
            }

            val rawDisplayName = firebaseUser.displayName?.trim()?.take(50)?.ifBlank { null }
                ?: firebaseUser.email?.substringBefore("@")?.trim()?.take(50)?.ifBlank { null }
                ?: "FlashUser"
            val username = buildUniqueUsername(rawDisplayName, resolvedUid)
            val avatarColor = (abs(resolvedUid.hashCode()) % 6).toLong()
            val email = firebaseUser.email?.trim()?.takeIf { it.isNotBlank() && it.length <= 200 }

            val rawRealName = firebaseUser.displayName?.trim()?.take(60)?.ifBlank { null } ?: ""
            val userPayload = mapOf(
                "userId" to resolvedUid,
                "username" to username,
                "displayName" to rawDisplayName,
                "realName" to rawRealName,
                "email" to email,
                "avatarColor" to avatarColor,
                "snapScore" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            userRef.set(userPayload).await()

            val lookupPayload = mapOf(
                "userId" to resolvedUid,
                "username" to username,
                "displayName" to rawDisplayName,
                "avatarColor" to avatarColor,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("usernames").document(username).set(lookupPayload).await()

            val createdProfile = UserProfile(
                id = resolvedUid,
                userId = resolvedUid,
                username = username,
                displayName = rawDisplayName,
                realName = rawRealName,
                email = email,
                avatarColor = avatarColor,
                avatarBase64 = null,
                snapScore = 0L,
            )
            ensureSelfConversation(createdProfile)
            Result.success(createdProfile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun ensureSelfConversation(profile: UserProfile) {
        val convId = "self_${profile.userId}"
        val convRef = db.collection("conversations").document(convId)
        val snap = convRef.get().await()
        if (!snap.exists()) {
            val payload = mapOf(
                "memberUids" to listOf(profile.userId),
                "creatorId" to profile.userId,
                "peerId" to profile.userId,
                "creatorName" to profile.displayName,
                "peerName" to profile.displayName,
                "creatorAvatarColor" to profile.avatarColor,
                "peerAvatarColor" to profile.avatarColor,
                "creatorAvatarBase64" to profile.avatarBase64,
                "peerAvatarBase64" to profile.avatarBase64,
                "lastMessageText" to "Tap to send yourself a disappearing snap",
                "lastMessageType" to "text",
                "lastSenderId" to profile.userId,
                "hasUnreadSnapFor" to "",
                "hasUnreadChatFor" to "",
                "streakCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            convRef.set(payload).await()
        }
    }

    suspend fun updateProfile(
        currentProfile: UserProfile,
        newUsername: String,
        newDisplayName: String,
        newRealName: String,
        newAvatarColor: Long,
        newAvatarBase64: String?,
        newBannerKey: String = currentProfile.bannerKey,
        newBannerBase64: String? = currentProfile.bannerBase64,
    ): Result<Unit> {
        val normalizedUsername = newUsername.trim().removePrefix("@").lowercase()
        if (!normalizedUsername.matches(Regex("^[a-z0-9_]{3,30}$"))) {
            return Result.failure(IllegalArgumentException("Username must be 3–30 lowercase letters, numbers, or _"))
        }
        val trimmedName = newDisplayName.trim()
        val trimmedRealName = newRealName.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 50) {
            return Result.failure(IllegalArgumentException("Display name must be 1–50 characters"))
        }
        if (trimmedRealName.length > 60) {
            return Result.failure(IllegalArgumentException("Real name must be 60 characters or less"))
        }
        val safeAvatarBase64 = newAvatarBase64?.takeIf { it.isNotBlank() } ?: ""
        if (safeAvatarBase64.length > 150_000) {
            return Result.failure(IllegalArgumentException("Profile photo is too large"))
        }
        val allowedBanners = setOf(
            "midnight_flash", "neon_sunset", "cyber_aurora",
            "emerald_wave", "golden_grid", "obsidian_carbon", "custom"
        )
        val safeBannerKey = if (newBannerKey in allowedBanners) newBannerKey else "midnight_flash"
        val safeBannerBase64 = if (safeBannerKey == "custom") {
            newBannerBase64?.takeIf { it.isNotBlank() } ?: ""
        } else {
            ""
        }
        if (safeBannerBase64.length > 350_000) {
            return Result.failure(IllegalArgumentException("Banner picture is too large"))
        }

        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val resolvedUid = requireUserId()
            check(resolvedUid == currentProfile.userId) { "Signed-in user mismatch" }
            val userRef = db.collection("users").document(resolvedUid)
            val newLookupRef = db.collection("usernames").document(normalizedUsername)
            val oldUsername = currentProfile.username.trim().lowercase()
            val usernameChanged = oldUsername.isNotBlank() && oldUsername != normalizedUsername
            val oldLookupRef = if (usernameChanged) db.collection("usernames").document(oldUsername) else null
            val selfConvRef = db.collection("conversations").document("self_$resolvedUid")

            db.runTransaction { tx ->
                val newLookupSnap = tx.get(newLookupRef)
                val oldLookupSnap = oldLookupRef?.let { tx.get(it) }
                val selfConvSnap = tx.get(selfConvRef)

                if (newLookupSnap.exists()) {
                    val ownerUid = newLookupSnap.getString("userId")
                    if (!ownerUid.isNullOrBlank() && ownerUid != resolvedUid) {
                        throw IllegalStateException("@$normalizedUsername is already taken")
                    }
                }

                tx.update(
                    userRef,
                    mapOf(
                        "username" to normalizedUsername,
                        "displayName" to trimmedName,
                        "realName" to trimmedRealName,
                        "avatarColor" to newAvatarColor,
                        "avatarBase64" to safeAvatarBase64,
                        "bannerKey" to safeBannerKey,
                        "bannerBase64" to safeBannerBase64,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                if (newLookupSnap.exists()) {
                    tx.update(
                        newLookupRef,
                        mapOf(
                            "displayName" to trimmedName,
                            "avatarColor" to newAvatarColor,
                            "avatarBase64" to safeAvatarBase64,
                            "bannerKey" to safeBannerKey,
                            "bannerBase64" to safeBannerBase64,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    tx.set(
                        newLookupRef,
                        mapOf(
                            "userId" to resolvedUid,
                            "username" to normalizedUsername,
                            "displayName" to trimmedName,
                            "avatarColor" to newAvatarColor,
                            "avatarBase64" to safeAvatarBase64,
                            "bannerKey" to safeBannerKey,
                            "bannerBase64" to safeBannerBase64,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                if (oldLookupRef != null && oldLookupSnap != null && oldLookupSnap.exists()) {
                    if (oldLookupSnap.getString("userId") == resolvedUid) {
                        tx.delete(oldLookupRef)
                    }
                }

                if (selfConvSnap.exists()) {
                    tx.update(
                        selfConvRef,
                        mapOf(
                            "creatorName" to trimmedName,
                            "peerName" to trimmedName,
                            "creatorAvatarColor" to newAvatarColor,
                            "peerAvatarColor" to newAvatarColor,
                            "creatorAvatarBase64" to safeAvatarBase64,
                            "peerAvatarBase64" to safeAvatarBase64,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavoriteFriend(
        me: UserProfile,
        targetUserId: String,
    ): Result<Boolean> {
        if (targetUserId == me.userId) {
            return Result.failure(IllegalArgumentException("You cannot favorite yourself"))
        }
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val resolvedUid = requireUserId()
            check(resolvedUid == me.userId) { "Signed-in user mismatch" }
            val currentlyFavorite = targetUserId in me.favoriteFriendUids
            val nextFavorites = if (currentlyFavorite) {
                me.favoriteFriendUids.filter { it != targetUserId }
            } else {
                (me.favoriteFriendUids + targetUserId).distinct().take(200)
            }
            db.collection("users").document(resolvedUid).update(
                mapOf(
                    "favoriteFriendUids" to nextFavorites,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(!currentlyFavorite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupUsername(rawUsername: String): Result<UsernameLookup?> {
        val normalized = rawUsername.trim().removePrefix("@").lowercase()
        if (!normalized.matches(Regex("^[a-z0-9_]{3,30}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid handle (3–30 letters, numbers, or _)"))
        }
        val path = "usernames/$normalized"
        return try {
            requireUserId()
            val snap = db.collection("usernames").document(normalized).get().await()
            val found = snap.toObject(
                UsernameLookup::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(found)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequest(
        me: UserProfile,
        target: UsernameLookup,
    ): Result<Unit> {
        if (target.userId == me.userId) {
            return Result.failure(IllegalArgumentException("You cannot add yourself as a friend"))
        }
        val sortedUids = listOf(me.userId, target.userId).sorted()
        val friendshipId = "${sortedUids[0]}_${sortedUids[1]}"
        val path = "friendships/$friendshipId"
        return try {
            val uid = requireUserId()
            check(uid == me.userId) { "Signed-in user mismatch" }
            val docRef = db.collection("friendships").document(friendshipId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("Friend request already exists or already connected"))
            }
            val payload = mapOf(
                "memberUids" to sortedUids,
                "requesterId" to me.userId,
                "recipientId" to target.userId,
                "requesterUsername" to me.username,
                "requesterDisplayName" to me.displayName,
                "requesterAvatarColor" to me.avatarColor,
                "requesterAvatarBase64" to me.avatarBase64,
                "recipientUsername" to target.username,
                "recipientDisplayName" to target.displayName,
                "recipientAvatarColor" to target.avatarColor,
                "recipientAvatarBase64" to target.avatarBase64,
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(friendship: Friendship, me: UserProfile): Result<String> {
        val path = "friendships/${friendship.id}"
        return try {
            val uid = requireUserId()
            check(uid == me.userId && uid == friendship.recipientId) { "Only recipient can accept" }
            if (friendship.status != "accepted") {
                db.collection("friendships").document(friendship.id).update(
                    mapOf(
                        "status" to "accepted",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            val conversationId = ensureConversationWithFriend(
                me = me,
                friendUid = friendship.requesterId,
                friendName = friendship.requesterDisplayName,
                friendAvatarColor = friendship.requesterAvatarColor,
                friendAvatarBase64 = friendship.requesterAvatarBase64,
            )
            Result.success(conversationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriendship(friendshipId: String): Result<Unit> {
        val path = "friendships/$friendshipId"
        return try {
            requireUserId()
            db.collection("friendships").document(friendshipId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureConversationWithFriend(
        me: UserProfile,
        friendUid: String,
        friendName: String,
        friendAvatarColor: Long,
        friendAvatarBase64: String? = null,
    ): String {
        if (friendUid == me.userId) {
            ensureSelfConversation(me)
            return "self_${me.userId}"
        }
        val sortedUids = listOf(me.userId, friendUid).sorted()
        val convId = "chat_${sortedUids[0]}_${sortedUids[1]}"
        val convRef = db.collection("conversations").document(convId)
        val snap = convRef.get().await()
        if (!snap.exists()) {
            val payload = mapOf(
                "memberUids" to sortedUids,
                "creatorId" to me.userId,
                "peerId" to friendUid,
                "creatorName" to me.displayName,
                "peerName" to friendName.take(50).ifBlank { "Friend" },
                "creatorAvatarColor" to me.avatarColor,
                "peerAvatarColor" to friendAvatarColor,
                "creatorAvatarBase64" to me.avatarBase64,
                "peerAvatarBase64" to friendAvatarBase64,
                "lastMessageText" to "Say hi with a Snap!",
                "lastMessageType" to "text",
                "lastSenderId" to me.userId,
                "hasUnreadSnapFor" to "",
                "hasUnreadChatFor" to "",
                "streakCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            convRef.set(payload).await()
        }
        return convId
    }

    private fun buildMessageReplyPreview(replyTo: SnapMessage?): String? {
        if (replyTo == null) return null
        val raw = when (replyTo.messageType) {
            "snap" -> replyTo.text.trim().ifBlank { "Photo Snap (${replyTo.durationSeconds.coerceAtLeast(1L)}s)" }
            "video" -> replyTo.text.trim().ifBlank { "Video (${replyTo.durationSeconds.coerceAtLeast(1L)}s)" }
            else -> replyTo.text.trim().ifBlank { "Message" }
        }
        return raw.take(200)
    }

    suspend fun sendTextMessage(
        conversation: Conversation,
        sender: UserProfile,
        text: String,
        replyTo: SnapMessage? = null,
    ): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 1000) {
            return Result.failure(IllegalArgumentException("Message must be 1–1000 characters"))
        }
        val path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            check(uid == sender.userId) { "Signed-in user mismatch" }
            val msgRef = db.collection("conversations").document(conversation.id)
                .collection("messages").document()
            val payload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to sender.displayName,
                "memberUids" to conversation.memberUids,
                "messageType" to "text",
                "text" to trimmed,
                "durationSeconds" to 0L,
                "savedInChat" to false,
                "viewedByUids" to emptyList<String>(),
                "expired" to false,
                "replyToMessageId" to replyTo?.id?.takeIf { it.isNotBlank() }?.take(128),
                "replyToSenderName" to replyTo?.let { it.senderName.trim().take(50).ifBlank { "Friend" } },
                "replyToPreviewText" to buildMessageReplyPreview(replyTo),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            msgRef.set(payload).await()

            val peerId = if (conversation.isSelfChat()) "" else conversation.peerUidFor(uid)
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "lastMessageText" to trimmed.take(300),
                    "lastMessageType" to "text",
                    "lastSenderId" to uid,
                    "hasUnreadChatFor" to peerId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            incrementSnapScore(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendPhotoSnap(
        conversation: Conversation,
        sender: UserProfile,
        imageBase64: String,
        caption: String,
        filter: SnapFilter,
        durationSeconds: Long,
    ): Result<Unit> {
        if (imageBase64.isBlank() || imageBase64.length > 500_000) {
            return Result.failure(IllegalArgumentException("Photo payload exceeds size limit"))
        }
        val clampedDuration = durationSeconds.coerceIn(1L, 15L)
        val cleanCaption = caption.trim().take(1000)
        val path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            check(uid == sender.userId) { "Signed-in user mismatch" }
            val msgRef = db.collection("conversations").document(conversation.id)
                .collection("messages").document()
            val payload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to sender.displayName,
                "memberUids" to conversation.memberUids,
                "messageType" to "snap",
                "text" to cleanCaption,
                "imageBase64" to imageBase64,
                "filterName" to filter.key,
                "durationSeconds" to clampedDuration,
                "savedInChat" to false,
                "viewedByUids" to emptyList<String>(),
                "expired" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            msgRef.set(payload).await()

            val targetUnreadUid = if (conversation.isSelfChat()) uid else conversation.peerUidFor(uid)
            val nextStreak = if (conversation.lastSenderId.isNotBlank() && conversation.lastSenderId != uid) {
                conversation.streakCount + 1L
            } else {
                maxOf(conversation.streakCount, 1L)
            }
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "lastMessageText" to (cleanCaption.ifBlank { "New Snap" }).take(300),
                    "lastMessageType" to "snap",
                    "lastSenderId" to uid,
                    "hasUnreadSnapFor" to targetUnreadUid,
                    "streakCount" to nextStreak,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            incrementSnapScore(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendVideoMessage(
        conversation: Conversation,
        sender: UserProfile,
        media: EncodedReelMedia,
        caption: String = "",
        replyTo: SnapMessage? = null,
    ): Result<Unit> {
        if (media.coverBase64.isBlank() || media.coverBase64.length > 500_000) {
            return Result.failure(IllegalArgumentException("Video payload exceeds size limit"))
        }
        val clampedDuration = media.durationSeconds.coerceIn(1L, 15L)
        val cleanFrames = media.framesBase64.take(8)
        val cleanCaption = caption.trim().take(1000)
        val path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            check(uid == sender.userId) { "Signed-in user mismatch" }
            val msgRef = db.collection("conversations").document(conversation.id)
                .collection("messages").document()
            val payload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to sender.displayName,
                "memberUids" to conversation.memberUids,
                "messageType" to "video",
                "text" to cleanCaption,
                "imageBase64" to media.coverBase64,
                "framesBase64" to cleanFrames,
                "filterName" to "normal",
                "durationSeconds" to clampedDuration,
                "savedInChat" to false,
                "viewedByUids" to emptyList<String>(),
                "expired" to false,
                "replyToMessageId" to replyTo?.id?.takeIf { it.isNotBlank() }?.take(128),
                "replyToSenderName" to replyTo?.let { it.senderName.trim().take(50).ifBlank { "Friend" } },
                "replyToPreviewText" to buildMessageReplyPreview(replyTo),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            msgRef.set(payload).await()

            val peerId = if (conversation.isSelfChat()) "" else conversation.peerUidFor(uid)
            val previewText = if (cleanCaption.isNotBlank()) cleanCaption.take(300) else "Video (${clampedDuration}s)"
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to "video",
                    "lastSenderId" to uid,
                    "hasUnreadChatFor" to peerId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            incrementSnapScore(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChatWallpaper(
        conversationId: String,
        wallpaperKey: String,
        wallpaperBase64: String? = null,
    ): Result<Unit> {
        val allowedKeys = setOf("default", "midnight", "sunset", "ocean", "aurora", "emerald", "custom")
        val safeKey = if (wallpaperKey in allowedKeys) wallpaperKey else "default"
        val safeBase64 = if (safeKey == "custom") (wallpaperBase64?.takeIf { it.isNotBlank() } ?: "") else ""
        if (safeBase64.length > 400_000) {
            return Result.failure(IllegalArgumentException("Wallpaper image is too large"))
        }
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "wallpaperKey" to safeKey,
                    "wallpaperBase64" to safeBase64,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markSnapViewedAndExpired(
        conversation: Conversation,
        message: SnapMessage,
    ): Result<Unit> {
        val path = "conversations/${conversation.id}/messages/${message.id}"
        return try {
            val uid = requireUserId()
            db.collection("conversations").document(conversation.id)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "viewedByUids" to (message.viewedByUids + uid).distinct().take(2),
                        "expired" to true,
                        "imageBase64" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            if (conversation.hasUnreadSnapFor == uid) {
                db.collection("conversations").document(conversation.id).update(
                    mapOf(
                        "hasUnreadSnapFor" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSaveChatMessage(
        conversationId: String,
        message: SnapMessage,
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "savedInChat" to !message.savedInChat,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markChatRead(conversation: Conversation): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (conversation.hasUnreadChatFor != uid) return Result.success(Unit)
        val path = "conversations/${conversation.id}"
        return try {
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "hasUnreadChatFor" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun postStory(
        author: UserProfile,
        friendUids: List<String>,
        imageBase64: String,
        caption: String,
        filter: SnapFilter,
        song: FlashSong? = null,
    ): Result<Unit> {
        if (imageBase64.isBlank() || imageBase64.length > 500_000) {
            return Result.failure(IllegalArgumentException("Story image payload exceeds size limit"))
        }
        val path = "stories"
        return try {
            val uid = requireUserId()
            check(uid == author.userId) { "Signed-in user mismatch" }
            val viewers = (listOf(uid) + friendUids).distinct().take(50)
            val storyRef = db.collection(path).document()
            val payload = mapOf(
                "authorId" to uid,
                "authorUsername" to author.username,
                "authorDisplayName" to author.displayName,
                "authorAvatarColor" to author.avatarColor,
                "authorAvatarBase64" to author.avatarBase64,
                "viewerUids" to viewers,
                "seenByUids" to emptyList<String>(),
                "caption" to caption.trim().take(300),
                "imageBase64" to imageBase64,
                "filterName" to filter.key,
                "songId" to song?.id?.take(64),
                "songTitle" to song?.title?.take(100),
                "songArtist" to song?.artist?.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            storyRef.set(payload).await()
            incrementSnapScore(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStorySeen(story: Story): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid in story.seenByUids) return Result.success(Unit)
        val path = "stories/${story.id}"
        return try {
            db.collection("stories").document(story.id).update(
                mapOf(
                    "seenByUids" to (story.seenByUids + uid).distinct().take(50),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun postReel(
        author: UserProfile,
        imageBase64: String,
        framesBase64: List<String>,
        mediaKind: String,
        caption: String,
        filter: SnapFilter,
        durationSeconds: Long,
        song: FlashSong? = null,
    ): Result<Unit> {
        if (imageBase64.isBlank() || imageBase64.length > 500_000) {
            return Result.failure(IllegalArgumentException("Reel media exceeds size limit"))
        }
        val cleanFrames = framesBase64.take(8)
        val clampedDuration = durationSeconds.coerceIn(1L, 15L)
        val safeKind = if (mediaKind == "video") "video" else "photo"
        val path = "reels"
        return try {
            val uid = requireUserId()
            check(uid == author.userId) { "Signed-in user mismatch" }
            val reelRef = db.collection(path).document()
            val payload = mapOf(
                "authorId" to uid,
                "authorUsername" to author.username,
                "authorDisplayName" to author.displayName,
                "authorAvatarColor" to author.avatarColor,
                "authorAvatarBase64" to author.avatarBase64,
                "caption" to caption.trim().take(300),
                "imageBase64" to imageBase64,
                "framesBase64" to cleanFrames,
                "mediaKind" to safeKind,
                "filterName" to filter.key,
                "durationSeconds" to clampedDuration,
                "songId" to song?.id?.take(64),
                "songTitle" to song?.title?.take(100),
                "songArtist" to song?.artist?.take(100),
                "likedByUids" to emptyList<String>(),
                "likeCount" to 0L,
                "commentCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            reelRef.set(payload).await()
            incrementSnapScore(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLikeReel(reelId: String): Result<Unit> {
        val path = "reels/$reelId"
        return try {
            val uid = requireUserId()
            val reelRef = db.collection("reels").document(reelId)
            db.runTransaction { tx ->
                val snap = tx.get(reelRef)
                val existingLikes = (snap.get("likedByUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                val nextLikes = if (uid in existingLikes) {
                    existingLikes.filter { it != uid }
                } else {
                    (existingLikes + uid).distinct().take(500)
                }
                tx.update(
                    reelRef,
                    mapOf(
                        "likedByUids" to nextLikes,
                        "likeCount" to nextLikes.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addReelComment(
        reelId: String,
        author: UserProfile,
        text: String,
        replyTo: ReelComment? = null,
    ): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 300) {
            return Result.failure(IllegalArgumentException("Comment must be 1–300 characters"))
        }
        val path = "reels/$reelId/comments"
        return try {
            val uid = requireUserId()
            check(uid == author.userId) { "Signed-in user mismatch" }
            val reelRef = db.collection("reels").document(reelId)
            val commentRef = reelRef.collection("comments").document()
            val payload = mapOf(
                "reelId" to reelId,
                "authorId" to uid,
                "authorUsername" to author.username,
                "authorDisplayName" to author.displayName,
                "authorAvatarColor" to author.avatarColor,
                "authorAvatarBase64" to author.avatarBase64,
                "text" to trimmed,
                "replyToCommentId" to replyTo?.id?.takeIf { it.isNotBlank() }?.take(128),
                "replyToUsername" to replyTo?.authorUsername?.trim()?.take(30)?.ifBlank { null },
                "replyToText" to replyTo?.text?.trim()?.take(200)?.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            commentRef.set(payload).await()
            reelRef.update(
                mapOf(
                    "commentCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReelComment(
        reelId: String,
        commentId: String,
    ): Result<Unit> {
        val path = "reels/$reelId/comments/$commentId"
        return try {
            requireUserId()
            val reelRef = db.collection("reels").document(reelId)
            reelRef.collection("comments").document(commentId).delete().await()
            db.runTransaction { tx ->
                val snap = tx.get(reelRef)
                val current = (snap.get("commentCount") as? Number)?.toLong() ?: 0L
                val next = (current - 1L).coerceAtLeast(0L)
                tx.update(
                    reelRef,
                    mapOf(
                        "commentCount" to next,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        me: UserProfile,
        targetUserId: String,
        targetUsername: String,
        targetDisplayName: String,
    ): Result<Boolean> {
        if (targetUserId == me.userId) {
            return Result.failure(IllegalArgumentException("You cannot follow yourself"))
        }
        val followId = "${me.userId}_$targetUserId"
        val path = "follows/$followId"
        return try {
            val uid = requireUserId()
            check(uid == me.userId) { "Signed-in user mismatch" }
            val followRef = db.collection("follows").document(followId)
            val snap = followRef.get().await()
            if (snap.exists()) {
                followRef.delete().await()
                Result.success(false)
            } else {
                val payload = mapOf(
                    "followerId" to uid,
                    "followedId" to targetUserId,
                    "followerUsername" to me.username,
                    "followedUsername" to targetUsername.take(30).ifBlank { "flashuser" },
                    "followedDisplayName" to targetDisplayName.take(50).ifBlank { "FlashUser" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                followRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        val path = "reels/$reelId"
        return try {
            requireUserId()
            db.collection("reels").document(reelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun startCall(
        caller: UserProfile,
        calleeUid: String,
        calleeName: String,
        calleeAvatarColor: Long,
        calleeAvatarBase64: String?,
        callType: String,
    ): Result<String> {
        if (calleeUid == caller.userId) {
            return Result.failure(IllegalArgumentException("You cannot call yourself"))
        }
        val path = "calls"
        return try {
            val uid = requireUserId()
            check(uid == caller.userId) { "Signed-in user mismatch" }
            val safeType = if (callType == "video") "video" else "audio"
            val isVideo = safeType == "video"
            val callRef = db.collection(path).document()
            val payload = mapOf(
                "memberUids" to listOf(uid, calleeUid).sorted(),
                "callerId" to uid,
                "callerName" to caller.displayName.take(50).ifBlank { "FlashUser" },
                "callerAvatarColor" to caller.avatarColor,
                "callerAvatarBase64" to caller.avatarBase64?.takeIf { it.isNotBlank() && it.length <= 150_000 },
                "calleeId" to calleeUid,
                "calleeName" to calleeName.take(50).ifBlank { "Friend" },
                "calleeAvatarColor" to calleeAvatarColor,
                "calleeAvatarBase64" to calleeAvatarBase64?.takeIf { it.isNotBlank() && it.length <= 150_000 },
                "callType" to safeType,
                "status" to "ringing",
                "callerMicEnabled" to true,
                "callerCameraEnabled" to isVideo,
                "calleeMicEnabled" to true,
                "calleeCameraEnabled" to isVideo,
                "callerAudioSeq" to 0L,
                "calleeAudioSeq" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            callRef.set(payload).await()
            Result.success(callRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun answerCall(
        call: CallSession,
        acceptVideo: Boolean,
    ): Result<Unit> {
        val path = "calls/${call.id}"
        return try {
            val uid = requireUserId()
            check(uid == call.calleeId) { "Only callee can answer call" }
            val updates = mapOf(
                "status" to "active",
                "callType" to (if (acceptVideo) "video" else call.callType),
                "calleeMicEnabled" to true,
                "calleeCameraEnabled" to acceptVideo,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("calls").document(call.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endOrDeclineCall(call: CallSession): Result<Unit> {
        val path = "calls/${call.id}"
        return try {
            val uid = requireUserId()
            val isCaller = call.callerId == uid
            val nextStatus = if (call.status == "ringing" && !isCaller) "declined" else "ended"
            db.collection("calls").document(call.id).update(
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallControls(
        call: CallSession,
        micEnabled: Boolean,
        cameraEnabled: Boolean,
    ): Result<Unit> {
        val path = "calls/${call.id}"
        return try {
            val uid = requireUserId()
            val isCaller = call.callerId == uid
            val updates = mutableMapOf<String, Any>(
                (if (isCaller) "callerMicEnabled" else "calleeMicEnabled") to micEnabled,
                (if (isCaller) "callerCameraEnabled" else "calleeCameraEnabled") to cameraEnabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cameraEnabled && call.callType != "video") {
                updates["callType"] = "video"
            }
            if (!cameraEnabled) {
                updates[if (isCaller) "callerFrameBase64" else "calleeFrameBase64"] = ""
            }
            db.collection("calls").document(call.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushCallFrame(
        call: CallSession,
        frameBase64: String,
    ) {
        if (frameBase64.isBlank() || frameBase64.length > 150_000) return
        val uid = auth.currentUser?.uid ?: return
        val isCaller = call.callerId == uid
        runCatching {
            db.collection("calls").document(call.id).update(
                mapOf(
                    (if (isCaller) "callerFrameBase64" else "calleeFrameBase64") to frameBase64,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun pushCallAudio(
        call: CallSession,
        audioBase64: String,
        seq: Long,
    ) {
        if (audioBase64.isBlank() || audioBase64.length > 100_000) return
        val uid = auth.currentUser?.uid ?: return
        val isCaller = call.callerId == uid
        runCatching {
            db.collection("calls").document(call.id).update(
                mapOf(
                    (if (isCaller) "callerAudioBase64" else "calleeAudioBase64") to audioBase64,
                    (if (isCaller) "callerAudioSeq" else "calleeAudioSeq") to seq,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun revealLocation(
        me: UserProfile,
        friendUids: List<String>,
        latitude: Double,
        longitude: Double,
        cityLabel: String,
        moodStatus: String,
    ): Result<Unit> {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            return Result.failure(IllegalArgumentException("Invalid GPS coordinates"))
        }
        val uid = auth.currentUser?.uid
        val path = "locations/${uid ?: "unauthenticated"}"
        return try {
            val resolvedUid = requireUserId()
            check(resolvedUid == me.userId) { "Signed-in user mismatch" }
            val viewers = (listOf(resolvedUid) + friendUids).distinct().take(50)
            val safeCity = cityLabel.trim().take(80).ifBlank { "Live Location" }
            val safeMood = moodStatus.trim().take(40).ifBlank { "Chilling" }
            val safeAvatar = me.avatarBase64?.takeIf { it.isNotBlank() && it.length <= 150_000 } ?: ""
            val locRef = db.collection("locations").document(resolvedUid)
            val snap = locRef.get().await()
            if (snap.exists()) {
                locRef.update(
                    mapOf(
                        "username" to me.username,
                        "displayName" to me.displayName.take(50).ifBlank { "FlashUser" },
                        "avatarColor" to me.avatarColor,
                        "avatarBase64" to safeAvatar,
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "cityLabel" to safeCity,
                        "moodStatus" to safeMood,
                        "viewerUids" to viewers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                locRef.set(
                    mapOf(
                        "userId" to resolvedUid,
                        "username" to me.username,
                        "displayName" to me.displayName.take(50).ifBlank { "FlashUser" },
                        "avatarColor" to me.avatarColor,
                        "avatarBase64" to safeAvatar,
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "cityLabel" to safeCity,
                        "moodStatus" to safeMood,
                        "viewerUids" to viewers,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun hideLocation(userId: String): Result<Unit> {
        val path = "locations/$userId"
        return try {
            val resolvedUid = requireUserId()
            check(resolvedUid == userId) { "Signed-in user mismatch" }
            db.collection("locations").document(resolvedUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun refreshLocationViewersIfActive(
        me: UserProfile,
        friendUids: List<String>,
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (uid != me.userId) return
        runCatching {
            val locRef = db.collection("locations").document(uid)
            val snap = locRef.get().await()
            if (snap.exists()) {
                val viewers = (listOf(uid) + friendUids).distinct().take(50)
                locRef.update(
                    mapOf(
                        "viewerUids" to viewers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }

    private suspend fun incrementSnapScore(uid: String) {
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "snapScore" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {
            // Non-fatal score update
        }
    }

    private fun buildUniqueUsername(displayName: String, uid: String): String {
        val base = displayName.lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(18)
            .ifBlank { "flash" }
        val suffix = uid.lowercase().replace(Regex("[^a-z0-9]"), "").takeLast(4).ifBlank { "01" }
        val combined = "${base}_$suffix"
        return if (combined.length < 3) "${combined}usr".take(30) else combined.take(30)
    }
}
