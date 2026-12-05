package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.FlashSong
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.CreatorProfileTarget
import com.example.data.model.Friendship
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SnapFilter
import com.example.data.model.SnapMessage
import com.example.data.model.Story
import com.example.data.model.UserLocation
import com.example.data.model.UserProfile
import com.example.data.model.UsernameLookup
import com.example.data.repository.FlashChatRepository
import com.example.util.EncodedReelMedia
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface FriendLookupState {
    data object Idle : FriendLookupState
    data object Searching : FriendLookupState
    data class Found(val user: UsernameLookup) : FriendLookupState
    data object NotFound : FriendLookupState
    data class Error(val message: String) : FriendLookupState
}

@OptIn(ExperimentalCoroutinesApi::class)
class FlashChatViewModel(
    private val repository: FlashChatRepository,
    private val currentUserId: String,
) : ViewModel() {

    private fun <T> Flow<T>.asUiState(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error in $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Unable to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).asUiState("profile")

    val friendshipsState: StateFlow<UiState<List<Friendship>>> =
        repository.observeFriendships(currentUserId).asUiState("friendships")

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).asUiState("conversations")

    val storiesState: StateFlow<UiState<List<Story>>> =
        repository.observeStories(currentUserId).asUiState("stories")

    val reelsState: StateFlow<UiState<List<Reel>>> =
        repository.observeReels(currentUserId).asUiState("reels")

    val locationsState: StateFlow<UiState<List<UserLocation>>> =
        repository.observeLocations(currentUserId).asUiState("locations")

    val followingIds: StateFlow<Set<String>> =
        repository.observeFollowingIds(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Stream error in follows", error)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptySet()
            )

    private val _activeCommentReelId = MutableStateFlow<String?>(null)
    val activeCommentReelId: StateFlow<String?> = _activeCommentReelId.asStateFlow()

    val activeReelCommentsState: StateFlow<UiState<List<ReelComment>>> =
        _activeCommentReelId
            .flatMapLatest { reelId ->
                if (reelId == null) {
                    flowOf<UiState<List<ReelComment>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeReelComments(currentUserId, reelId)
                        .map<List<ReelComment>, UiState<List<ReelComment>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing reel comments", rootError)
                            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load comments"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessagesState: StateFlow<UiState<List<SnapMessage>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId == null) {
                    flowOf<UiState<List<SnapMessage>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeMessages(currentUserId, convId)
                        .map<List<SnapMessage>, UiState<List<SnapMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing messages", rootError)
                            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load messages"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _friendLookupState = MutableStateFlow<FriendLookupState>(FriendLookupState.Idle)
    val friendLookupState: StateFlow<FriendLookupState> = _friendLookupState.asStateFlow()

    private val _processingFriendshipIds = MutableStateFlow<Set<String>>(emptySet())
    val processingFriendshipIds: StateFlow<Set<String>> = _processingFriendshipIds.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSendingSnap = MutableStateFlow(false)
    val isSendingSnap: StateFlow<Boolean> = _isSendingSnap.asStateFlow()

    private val _focusedCallId = MutableStateFlow<String?>(null)
    private val _dismissedCallIds = MutableStateFlow<Set<String>>(emptySet())
    private var localAudioSeq = 0L

    private val callsFlow: StateFlow<List<CallSession>> =
        repository.observeCalls(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Stream error in calls", error)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val activeCall: StateFlow<CallSession?> = combine(
        callsFlow,
        _focusedCallId,
        _dismissedCallIds
    ) { calls, focusedId, dismissedIds ->
        val focused = if (focusedId != null) {
            calls.firstOrNull { it.id == focusedId && it.status in listOf("ringing", "active") }
        } else {
            null
        }
        if (focused != null) {
            focused
        } else {
            val cutoffMs = System.currentTimeMillis() - 120_000L
            calls.firstOrNull { call ->
                call.id !in dismissedIds &&
                    (call.status == "active" ||
                        (call.status == "ringing" &&
                            call.calleeId == currentUserId &&
                            (call.createdAt ?: Timestamp.now()).toDate().time >= cutoffMs))
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized()
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to initialize profile"
                }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun openConversation(conversation: Conversation) {
        _activeConversationId.value = conversation.id
        viewModelScope.launch {
            repository.markChatRead(conversation)
        }
    }

    fun closeConversation() {
        _activeConversationId.value = null
    }

    fun sendTextMessage(
        conversation: Conversation,
        text: String,
        replyTo: SnapMessage? = null,
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendTextMessage(conversation, profile, text, replyTo)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun sendVideoMessage(
        conversation: Conversation,
        media: EncodedReelMedia,
        caption: String = "",
        replyTo: SnapMessage? = null,
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (profile == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        viewModelScope.launch {
            _isSendingSnap.value = true
            val result = if (media.mediaKind == "video") {
                repository.sendVideoMessage(conversation, profile, media, caption, replyTo)
            } else {
                repository.sendPhotoSnap(
                    conversation = conversation,
                    sender = profile,
                    imageBase64 = media.coverBase64,
                    caption = caption,
                    filter = SnapFilter.NORMAL,
                    durationSeconds = 5L
                )
            }
            result.onSuccess {
                _statusBanner.value = if (media.mediaKind == "video") "Video sent!" else "Photo snap sent!"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to send media"
            }
            _isSendingSnap.value = false
        }
    }

    fun updateChatWallpaper(
        conversationId: String,
        wallpaperKey: String,
        wallpaperBase64: String? = null,
    ) {
        viewModelScope.launch {
            repository.updateChatWallpaper(conversationId, wallpaperKey, wallpaperBase64)
                .onSuccess { _statusBanner.value = "Chat wallpaper updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update wallpaper" }
        }
    }

    fun sendPhotoSnap(
        targetConversationIds: Set<String>,
        postToMyStory: Boolean,
        postToReels: Boolean = false,
        imageBase64: String,
        caption: String,
        filter: SnapFilter,
        durationSeconds: Long,
        selectedSong: FlashSong? = null,
        onComplete: () -> Unit,
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (profile == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        val conversations = (conversationsState.value as? UiState.Success)?.data.orEmpty()
        val friendships = (friendshipsState.value as? UiState.Success)?.data.orEmpty()
        val acceptedFriendUids = friendships
            .filter { it.status == "accepted" }
            .map { it.friendUidFor(currentUserId) }

        viewModelScope.launch {
            _isSendingSnap.value = true
            var anyError: Throwable? = null

            val selectedConvs = conversations.filter { it.id in targetConversationIds }
            for (conv in selectedConvs) {
                repository.sendPhotoSnap(conv, profile, imageBase64, caption, filter, durationSeconds)
                    .onFailure { anyError = it }
            }
            if (postToMyStory) {
                repository.postStory(
                    author = profile,
                    friendUids = acceptedFriendUids,
                    imageBase64 = imageBase64,
                    caption = caption,
                    filter = filter,
                    song = selectedSong
                ).onFailure { anyError = it }
            }
            if (postToReels) {
                repository.postReel(
                    author = profile,
                    imageBase64 = imageBase64,
                    framesBase64 = emptyList(),
                    mediaKind = "photo",
                    caption = caption,
                    filter = filter,
                    durationSeconds = durationSeconds,
                    song = selectedSong
                ).onFailure { anyError = it }
            }

            _isSendingSnap.value = false
            val err = anyError
            if (err != null) {
                _statusBanner.value = err.localizedMessage ?: "Failed to send snap"
            } else {
                _statusBanner.value = when {
                    postToReels && postToMyStory -> "Posted to Story & Reels!"
                    postToReels -> "Reel posted!"
                    postToMyStory && selectedConvs.isNotEmpty() -> "Snap sent & added to Story!"
                    postToMyStory -> "Added to My Story!"
                    else -> "Snap sent!"
                }
                onComplete()
            }
        }
    }

    fun postReelFromMedia(
        media: EncodedReelMedia,
        caption: String,
        filter: SnapFilter,
        song: FlashSong?,
        onComplete: () -> Unit,
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (profile == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        viewModelScope.launch {
            _isSendingSnap.value = true
            repository.postReel(
                author = profile,
                imageBase64 = media.coverBase64,
                framesBase64 = media.framesBase64,
                mediaKind = media.mediaKind,
                caption = caption,
                filter = filter,
                durationSeconds = media.durationSeconds,
                song = song,
            ).onSuccess {
                _isSendingSnap.value = false
                _statusBanner.value = "Reel posted!"
                onComplete()
            }.onFailure { err ->
                _isSendingSnap.value = false
                _statusBanner.value = err.localizedMessage ?: "Failed to post reel"
            }
        }
    }

    fun toggleLikeReel(reelId: String) {
        viewModelScope.launch {
            repository.toggleLikeReel(reelId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update like" }
        }
    }

    fun openReelComments(reelId: String) {
        _activeCommentReelId.value = reelId
    }

    fun closeReelComments() {
        _activeCommentReelId.value = null
    }

    fun addReelComment(
        reelId: String,
        text: String,
        replyTo: ReelComment? = null,
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        if (profile == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        viewModelScope.launch {
            repository.addReelComment(reelId, profile, text, replyTo)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not post comment" }
        }
    }

    fun deleteReelComment(reelId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteReelComment(reelId, commentId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not delete comment" }
        }
    }

    fun toggleFollowCreator(
        targetUserId: String,
        targetUsername: String,
        targetDisplayName: String,
    ) {
        val me = (userProfileState.value as? UiState.Success)?.data
        if (me == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        viewModelScope.launch {
            repository.toggleFollow(me, targetUserId, targetUsername, targetDisplayName)
                .onSuccess { nowFollowing ->
                    _statusBanner.value = if (nowFollowing) "Following @$targetUsername" else "Unfollowed @$targetUsername"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update follow" }
        }
    }

    fun deleteReel(reelId: String) {
        viewModelScope.launch {
            repository.deleteReel(reelId)
                .onSuccess { _statusBanner.value = "Reel deleted" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete reel" }
        }
    }

    fun markSnapViewed(conversation: Conversation, message: SnapMessage) {
        viewModelScope.launch {
            repository.markSnapViewedAndExpired(conversation, message)
        }
    }

    fun toggleSaveChatMessage(conversationId: String, message: SnapMessage) {
        viewModelScope.launch {
            repository.toggleSaveChatMessage(conversationId, message)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update saved state" }
        }
    }

    fun searchFriendByUsername(query: String) {
        viewModelScope.launch {
            _friendLookupState.value = FriendLookupState.Searching
            repository.lookupUsername(query)
                .onSuccess { user ->
                    _friendLookupState.value = if (user != null) {
                        FriendLookupState.Found(user)
                    } else {
                        FriendLookupState.NotFound
                    }
                }
                .onFailure { error ->
                    _friendLookupState.value = FriendLookupState.Error(
                        error.localizedMessage ?: "Invalid username"
                    )
                }
        }
    }

    fun resetFriendLookup() {
        _friendLookupState.value = FriendLookupState.Idle
    }

    fun sendFriendRequest(target: UsernameLookup) {
        val me = (userProfileState.value as? UiState.Success)?.data
        if (me == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        viewModelScope.launch {
            repository.sendFriendRequest(me, target)
                .onSuccess {
                    _statusBanner.value = "Friend request sent to @${target.username}"
                    _friendLookupState.value = FriendLookupState.Idle
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not send request"
                }
        }
    }

    fun acceptFriendRequest(friendship: Friendship) {
        val me = (userProfileState.value as? UiState.Success)?.data
        if (me == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        if (friendship.id in _processingFriendshipIds.value) return
        viewModelScope.launch {
            _processingFriendshipIds.value = _processingFriendshipIds.value + friendship.id
            repository.acceptFriendRequest(friendship, me)
                .onSuccess {
                    val acceptedFriendUids = (friendshipsState.value as? UiState.Success)?.data
                        .orEmpty()
                        .filter { it.status == "accepted" || it.id == friendship.id }
                        .map { it.friendUidFor(currentUserId) }
                    repository.refreshLocationViewersIfActive(me, acceptedFriendUids)
                    _statusBanner.value = "You and ${friendship.requesterDisplayName} are now friends!"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not accept request"
                }
            _processingFriendshipIds.value = _processingFriendshipIds.value - friendship.id
        }
    }

    fun removeFriendship(friendship: Friendship) {
        if (friendship.id in _processingFriendshipIds.value) return
        viewModelScope.launch {
            _processingFriendshipIds.value = _processingFriendshipIds.value + friendship.id
            repository.removeFriendship(friendship.id)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not remove" }
            _processingFriendshipIds.value = _processingFriendshipIds.value - friendship.id
        }
    }

    fun openChatWithFriend(friendship: Friendship) {
        val me = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val convId = repository.ensureConversationWithFriend(
                me = me,
                friendUid = friendship.friendUidFor(currentUserId),
                friendName = friendship.friendDisplayNameFor(currentUserId),
                friendAvatarColor = friendship.friendAvatarColorFor(currentUserId),
                friendAvatarBase64 = friendship.friendAvatarBase64For(currentUserId),
            )
            _activeConversationId.value = convId
        }
    }

    fun openChatWithCreator(
        target: CreatorProfileTarget,
        onOpened: () -> Unit = {},
    ) {
        val me = (userProfileState.value as? UiState.Success)?.data
        if (me == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.ensureConversationWithFriend(
                    me = me,
                    friendUid = target.userId,
                    friendName = target.displayName,
                    friendAvatarColor = target.avatarColor,
                    friendAvatarBase64 = target.avatarBase64,
                )
            }.onSuccess { convId ->
                _activeCommentReelId.value = null
                _activeConversationId.value = convId
                onOpened()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not open chat"
            }
        }
    }

    fun sendFriendRequestFromProfile(target: CreatorProfileTarget) {
        val lookup = UsernameLookup(
            id = target.username,
            userId = target.userId,
            username = target.username,
            displayName = target.displayName,
            avatarColor = target.avatarColor,
            avatarBase64 = target.avatarBase64,
        )
        sendFriendRequest(lookup)
    }

    fun toggleFavoriteFriend(targetUserId: String, targetDisplayName: String) {
        val me = (userProfileState.value as? UiState.Success)?.data
        if (me == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        viewModelScope.launch {
            repository.toggleFavoriteFriend(me, targetUserId)
                .onSuccess { nowFav ->
                    _statusBanner.value = if (nowFav) {
                        "$targetDisplayName added to Favorite Friends"
                    } else {
                        "$targetDisplayName removed from Favorite Friends"
                    }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not update favorite"
                }
        }
    }

    fun updateProfile(
        username: String,
        displayName: String,
        realName: String,
        avatarColor: Long,
        avatarBase64: String?,
        bannerKey: String,
        bannerBase64: String?,
    ) {
        val me = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.updateProfile(
                currentProfile = me,
                newUsername = username,
                newDisplayName = displayName,
                newRealName = realName,
                newAvatarColor = avatarColor,
                newAvatarBase64 = avatarBase64,
                newBannerKey = bannerKey,
                newBannerBase64 = bannerBase64,
            )
                .onSuccess { _statusBanner.value = "Profile updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun revealMyLocation(
        latitude: Double,
        longitude: Double,
        cityLabel: String,
        moodStatus: String,
        silent: Boolean = false,
    ) {
        val me = (userProfileState.value as? UiState.Success)?.data
        if (me == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        val acceptedFriendUids = (friendshipsState.value as? UiState.Success)?.data
            .orEmpty()
            .filter { it.status == "accepted" }
            .map { it.friendUidFor(currentUserId) }
        viewModelScope.launch {
            repository.revealLocation(
                me = me,
                friendUids = acceptedFriendUids,
                latitude = latitude,
                longitude = longitude,
                cityLabel = cityLabel,
                moodStatus = moodStatus
            ).onSuccess {
                if (!silent) {
                    _statusBanner.value = "Location revealed to friends"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Unable to share location"
            }
        }
    }

    fun hideMyLocation() {
        viewModelScope.launch {
            repository.hideLocation(currentUserId)
                .onSuccess { _statusBanner.value = "Ghost Mode on · Location hidden" }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Could not enable Ghost Mode" }
        }
    }

    suspend fun fetchLatestUserLookup(username: String): UsernameLookup? {
        return repository.lookupUsername(username).getOrNull()
    }

    fun markStorySeen(story: Story) {
        viewModelScope.launch {
            repository.markStorySeen(story)
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess { _statusBanner.value = "Story deleted" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete story" }
        }
    }

    fun replyToStory(authorId: String, authorName: String, authorAvatarColor: Long, replyText: String) {
        val me = (userProfileState.value as? UiState.Success)?.data ?: return
        if (replyText.isBlank()) return
        viewModelScope.launch {
            val convId = repository.ensureConversationWithFriend(me, authorId, authorName, authorAvatarColor)
            val conversations = (conversationsState.value as? UiState.Success)?.data.orEmpty()
            val conv = conversations.firstOrNull { it.id == convId }
                ?: Conversation(
                    id = convId,
                    memberUids = if (authorId == me.userId) listOf(me.userId) else listOf(me.userId, authorId).sorted(),
                    creatorId = me.userId,
                    peerId = authorId,
                    creatorName = me.displayName,
                    peerName = authorName,
                )
            repository.sendTextMessage(conv, me, "Replied to story: ${replyText.trim()}")
                .onSuccess { _statusBanner.value = "Reply sent to $authorName" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to reply" }
        }
    }

    fun startCall(
        calleeUid: String,
        calleeName: String,
        calleeAvatarColor: Long,
        calleeAvatarBase64: String?,
        isVideo: Boolean,
    ) {
        val me = (userProfileState.value as? UiState.Success)?.data
        if (me == null) {
            _statusBanner.value = "Profile is still loading, please wait"
            return
        }
        if (calleeUid == me.userId) {
            _statusBanner.value = "You cannot call yourself"
            return
        }
        viewModelScope.launch {
            localAudioSeq = 0L
            repository.startCall(
                caller = me,
                calleeUid = calleeUid,
                calleeName = calleeName,
                calleeAvatarColor = calleeAvatarColor,
                calleeAvatarBase64 = calleeAvatarBase64,
                callType = if (isVideo) "video" else "audio"
            ).onSuccess { callId ->
                _focusedCallId.value = callId
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Unable to start call"
            }
        }
    }

    fun startCallFromConversation(conversation: Conversation, isVideo: Boolean) {
        if (conversation.isSelfChat()) return
        startCall(
            calleeUid = conversation.peerUidFor(currentUserId),
            calleeName = conversation.peerDisplayNameFor(currentUserId),
            calleeAvatarColor = conversation.peerAvatarColorFor(currentUserId),
            calleeAvatarBase64 = conversation.peerAvatarBase64For(currentUserId),
            isVideo = isVideo,
        )
    }

    fun answerCall(call: CallSession, acceptVideo: Boolean) {
        localAudioSeq = 0L
        _focusedCallId.value = call.id
        viewModelScope.launch {
            repository.answerCall(call, acceptVideo)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to answer call" }
        }
    }

    fun endOrDeclineCall(call: CallSession) {
        _dismissedCallIds.value = _dismissedCallIds.value + call.id
        if (_focusedCallId.value == call.id) {
            _focusedCallId.value = null
        }
        viewModelScope.launch {
            repository.endOrDeclineCall(call)
        }
    }

    fun toggleCallMic(call: CallSession) {
        val nextMic = !call.myMicEnabledFor(currentUserId)
        val curCam = call.myCameraEnabledFor(currentUserId)
        viewModelScope.launch {
            repository.updateCallControls(call, micEnabled = nextMic, cameraEnabled = curCam)
        }
    }

    fun toggleCallCamera(call: CallSession) {
        val curMic = call.myMicEnabledFor(currentUserId)
        val nextCam = !call.myCameraEnabledFor(currentUserId)
        viewModelScope.launch {
            repository.updateCallControls(call, micEnabled = curMic, cameraEnabled = nextCam)
        }
    }

    fun pushCallCameraFrame(call: CallSession, frameBase64: String) {
        viewModelScope.launch {
            repository.pushCallFrame(call, frameBase64)
        }
    }

    fun pushCallAudioChunk(call: CallSession, audioBase64: String) {
        val nextSeq = (++localAudioSeq).coerceAtLeast(call.myAudioSeqFor(currentUserId) + 1L)
        localAudioSeq = nextSeq
        viewModelScope.launch {
            repository.pushCallAudio(call, audioBase64, nextSeq)
        }
    }

    private companion object {
        const val TAG = "FlashChatVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
