package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Conversation
import com.example.data.model.Friendship
import com.example.data.model.SnapFilter
import com.example.data.model.SnapMessage
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.example.data.model.UsernameLookup
import com.example.data.repository.FlashChatRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSendingSnap = MutableStateFlow(false)
    val isSendingSnap: StateFlow<Boolean> = _isSendingSnap.asStateFlow()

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

    fun sendTextMessage(conversation: Conversation, text: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendTextMessage(conversation, profile, text)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun sendPhotoSnap(
        targetConversationIds: Set<String>,
        postToMyStory: Boolean,
        imageBase64: String,
        caption: String,
        filter: SnapFilter,
        durationSeconds: Long,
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
                repository.postStory(profile, acceptedFriendUids, imageBase64, caption, filter)
                    .onFailure { anyError = it }
            }

            _isSendingSnap.value = false
            val err = anyError
            if (err != null) {
                _statusBanner.value = err.localizedMessage ?: "Failed to send snap"
            } else {
                _statusBanner.value = when {
                    postToMyStory && selectedConvs.isNotEmpty() -> "Snap sent & added to Story!"
                    postToMyStory -> "Added to My Story!"
                    else -> "Snap sent!"
                }
                onComplete()
            }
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
        val me = (userProfileState.value as? UiState.Success)?.data ?: return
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
        val me = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.acceptFriendRequest(friendship, me)
                .onSuccess {
                    _statusBanner.value = "You and ${friendship.requesterDisplayName} are now friends!"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not accept request"
                }
        }
    }

    fun removeFriendship(friendship: Friendship) {
        viewModelScope.launch {
            repository.removeFriendship(friendship.id)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not remove" }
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

    fun updateProfile(
        displayName: String,
        realName: String,
        avatarColor: Long,
        avatarBase64: String?,
    ) {
        val me = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.updateProfile(me, displayName, realName, avatarColor, avatarBase64)
                .onSuccess { _statusBanner.value = "Profile updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Update failed" }
        }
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

    private companion object {
        const val TAG = "FlashChatVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
