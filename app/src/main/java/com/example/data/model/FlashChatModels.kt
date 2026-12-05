package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SnapFilter(val key: String, val label: String) {
    NORMAL("normal", "Original"),
    SUNSET("sunset", "Warm Glow"),
    CYAN("cyan", "Electric"),
    NOIR("noir", "Noir");

    companion object {
        fun fromRaw(raw: String?): SnapFilter {
            return entries.firstOrNull { it.key == raw } ?: NORMAL
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val realName: String = "",
    val email: String? = null,
    val avatarColor: Long = 0L,
    val avatarBase64: String? = null,
    val bannerKey: String = "midnight_flash",
    val bannerBase64: String? = null,
    val snapScore: Long = 0L,
    val favoriteFriendUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UsernameLookup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarColor: Long = 0L,
    val avatarBase64: String? = null,
    val bannerKey: String = "midnight_flash",
    val bannerBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val requesterId: String = "",
    val recipientId: String = "",
    val requesterUsername: String = "",
    val requesterDisplayName: String = "",
    val requesterAvatarColor: Long = 0L,
    val requesterAvatarBase64: String? = null,
    val recipientUsername: String = "",
    val recipientDisplayName: String = "",
    val recipientAvatarColor: Long = 0L,
    val recipientAvatarBase64: String? = null,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun friendUidFor(myUid: String): String = if (requesterId == myUid) recipientId else requesterId
    fun friendDisplayNameFor(myUid: String): String = if (requesterId == myUid) recipientDisplayName else requesterDisplayName
    fun friendUsernameFor(myUid: String): String = if (requesterId == myUid) recipientUsername else requesterUsername
    fun friendAvatarColorFor(myUid: String): Long = if (requesterId == myUid) recipientAvatarColor else requesterAvatarColor
    fun friendAvatarBase64For(myUid: String): String? = if (requesterId == myUid) recipientAvatarBase64 else requesterAvatarBase64
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val creatorId: String = "",
    val peerId: String = "",
    val creatorName: String = "",
    val peerName: String = "",
    val creatorAvatarColor: Long = 0L,
    val peerAvatarColor: Long = 0L,
    val creatorAvatarBase64: String? = null,
    val peerAvatarBase64: String? = null,
    val lastMessageText: String = "",
    val lastMessageType: String = "text",
    val lastSenderId: String = "",
    val hasUnreadSnapFor: String = "",
    val hasUnreadChatFor: String = "",
    val streakCount: Long = 0L,
    val wallpaperKey: String = "default",
    val wallpaperBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isSelfChat(): Boolean = memberUids.size == 1 && creatorId == peerId
    fun peerDisplayNameFor(myUid: String): String = when {
        isSelfChat() -> "My Snaps (You)"
        creatorId == myUid -> peerName
        else -> creatorName
    }
    fun peerUidFor(myUid: String): String = if (creatorId == myUid) peerId else creatorId
    fun peerAvatarColorFor(myUid: String): Long = if (creatorId == myUid) peerAvatarColor else creatorAvatarColor
    fun peerAvatarBase64For(myUid: String): String? = if (creatorId == myUid) peerAvatarBase64 else creatorAvatarBase64
}

@Keep
@IgnoreExtraProperties
data class SnapMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "text",
    val text: String = "",
    val imageBase64: String? = null,
    val framesBase64: List<String> = emptyList(),
    val filterName: String? = null,
    val durationSeconds: Long = 0L,
    val savedInChat: Boolean = false,
    val viewedByUids: List<String> = emptyList(),
    val expired: Boolean = false,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToPreviewText: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarColor: Long = 0L,
    val authorAvatarBase64: String? = null,
    val viewerUids: List<String> = emptyList(),
    val seenByUids: List<String> = emptyList(),
    val caption: String = "",
    val imageBase64: String = "",
    val filterName: String = "normal",
    val songId: String? = null,
    val songTitle: String? = null,
    val songArtist: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Reel(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarColor: Long = 0L,
    val authorAvatarBase64: String? = null,
    val caption: String = "",
    val imageBase64: String = "",
    val framesBase64: List<String> = emptyList(),
    val mediaKind: String = "photo",
    val filterName: String = "normal",
    val durationSeconds: Long = 6L,
    val songId: String? = null,
    val songTitle: String? = null,
    val songArtist: String? = null,
    val likedByUids: List<String> = emptyList(),
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReelComment(
    @DocumentId val id: String = "",
    val reelId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarColor: Long = 0L,
    val authorAvatarBase64: String? = null,
    val text: String = "",
    val replyToCommentId: String? = null,
    val replyToUsername: String? = null,
    val replyToText: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Follow(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followedId: String = "",
    val followerUsername: String = "",
    val followedUsername: String = "",
    val followedDisplayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CreatorProfileTarget(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarColor: Long = 0L,
    val avatarBase64: String? = null,
    val bannerKey: String = "midnight_flash",
    val bannerBase64: String? = null,
)

@Keep
@IgnoreExtraProperties
data class UserLocation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarColor: Long = 0L,
    val avatarBase64: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val cityLabel: String = "",
    val moodStatus: String = "Chilling",
    val viewerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val callerId: String = "",
    val callerName: String = "",
    val callerAvatarColor: Long = 0L,
    val callerAvatarBase64: String? = null,
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeAvatarColor: Long = 0L,
    val calleeAvatarBase64: String? = null,
    val callType: String = "audio",
    val status: String = "ringing",
    val callerMicEnabled: Boolean = true,
    val callerCameraEnabled: Boolean = false,
    val calleeMicEnabled: Boolean = true,
    val calleeCameraEnabled: Boolean = false,
    val callerFrameBase64: String? = null,
    val calleeFrameBase64: String? = null,
    val callerAudioBase64: String? = null,
    val calleeAudioBase64: String? = null,
    val callerAudioSeq: Long = 0L,
    val calleeAudioSeq: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isCaller(myUid: String): Boolean = callerId == myUid
    fun peerUidFor(myUid: String): String = if (callerId == myUid) calleeId else callerId
    fun peerNameFor(myUid: String): String = if (callerId == myUid) calleeName else callerName
    fun peerAvatarColorFor(myUid: String): Long = if (callerId == myUid) calleeAvatarColor else callerAvatarColor
    fun peerAvatarBase64For(myUid: String): String? = if (callerId == myUid) calleeAvatarBase64 else callerAvatarBase64
    fun myMicEnabledFor(myUid: String): Boolean = if (callerId == myUid) callerMicEnabled else calleeMicEnabled
    fun myCameraEnabledFor(myUid: String): Boolean = if (callerId == myUid) callerCameraEnabled else calleeCameraEnabled
    fun peerMicEnabledFor(myUid: String): Boolean = if (callerId == myUid) calleeMicEnabled else callerMicEnabled
    fun peerCameraEnabledFor(myUid: String): Boolean = if (callerId == myUid) calleeCameraEnabled else callerCameraEnabled
    fun peerFrameBase64For(myUid: String): String? = if (callerId == myUid) calleeFrameBase64 else callerFrameBase64
    fun peerAudioBase64For(myUid: String): String? = if (callerId == myUid) calleeAudioBase64 else callerAudioBase64
    fun peerAudioSeqFor(myUid: String): Long = if (callerId == myUid) calleeAudioSeq else callerAudioSeq
    fun myAudioSeqFor(myUid: String): Long = if (callerId == myUid) callerAudioSeq else calleeAudioSeq
}
