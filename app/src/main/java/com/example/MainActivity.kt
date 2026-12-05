package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.CreatorProfileTarget
import com.example.data.model.SnapMessage
import com.example.data.repository.FlashChatRepository
import com.example.ui.components.AuthScreen
import com.example.ui.components.CreatorProfilePopup
import com.example.ui.components.FlashAvatar
import com.example.ui.components.ReelCommentsSheet
import com.example.ui.screens.CallOverlayScreen
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.LocationMapScreen
import com.example.ui.screens.ProfileSheet
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.SnapCountdownViewer
import com.example.ui.screens.SnapEditorOverlay
import com.example.ui.screens.StoriesScreen
import com.example.ui.screens.StoryAuthorGroup
import com.example.ui.screens.StoryFullViewer
import com.example.ui.theme.FlashChatTheme
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.theme.SnapEmerald
import com.example.ui.viewmodel.FlashChatViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(val titleRes: Int, val tag: String) {
    CHATS(R.string.tab_chats, "nav_chats"),
    MAP(R.string.tab_map, "nav_map"),
    CAMERA(R.string.tab_camera, "nav_camera"),
    STORIES(R.string.tab_stories, "nav_stories"),
    REELS(R.string.tab_reels, "nav_reels"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FlashChatTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedFlashChat(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedFlashChat(currentUserId: String) {
    val viewModel: FlashChatViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FlashChatViewModel(FlashChatRepository(db), currentUserId)
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val friendshipsState by viewModel.friendshipsState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val reelsState by viewModel.reelsState.collectAsStateWithLifecycle()
    val locationsState by viewModel.locationsState.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val activeCommentReelId by viewModel.activeCommentReelId.collectAsStateWithLifecycle()
    val activeReelCommentsState by viewModel.activeReelCommentsState.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val lookupState by viewModel.friendLookupState.collectAsStateWithLifecycle()
    val processingFriendshipIds by viewModel.processingFriendshipIds.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isSendingSnap by viewModel.isSendingSnap.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    var currentTab by remember { mutableStateOf(MainTab.CHATS) }
    var showFriendsScreen by remember { mutableStateOf(false) }
    var showProfileScreen by remember { mutableStateOf(false) }
    var pendingPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var preselectedConvIdForCamera by remember { mutableStateOf<String?>(null) }
    var openCameraForReelMode by remember { mutableStateOf(false) }
    var viewingSnap by remember { mutableStateOf<SnapMessage?>(null) }
    var viewingStoryGroup by remember { mutableStateOf<StoryAuthorGroup?>(null) }
    var viewingCreatorProfile by remember { mutableStateOf<CreatorProfileTarget?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val favoriteFriendUids = remember(profile?.favoriteFriendUids) {
        profile?.favoriteFriendUids?.toSet().orEmpty()
    }
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val activeConversation = conversations.firstOrNull { it.id == activeConvId }
    val pendingIncomingCount = (friendshipsState as? UiState.Success)?.data
        ?.count { it.status == "pending" && it.recipientId == currentUserId } ?: 0

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        Column {
                            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = { TabIcon(tab = tab, selected = selected) },
                                        label = {
                                            Text(
                                                text = stringResource(id = tab.titleRes),
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = OnFlashYellow,
                                            selectedTextColor = FlashYellow,
                                            indicatorColor = FlashYellow
                                        ),
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = { TabIcon(tab = tab, selected = selected) },
                                    label = { Text(stringResource(id = tab.titleRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = OnFlashYellow,
                                        selectedTextColor = FlashYellow,
                                        indicatorColor = FlashYellow
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top Branded Header
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { showProfileScreen = true }
                                        .padding(2.dp)
                                        .testTag("header_profile_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, FlashYellow.copy(alpha = 0.75f), CircleShape)
                                            .padding(2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        FlashAvatar(
                                            displayName = profile?.displayName ?: "Me",
                                            avatarColorIndex = profile?.avatarColor ?: 0L,
                                            avatarBase64 = profile?.avatarBase64,
                                            size = 40.dp
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = stringResource(id = currentTab.titleRes),
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        if (profile != null) {
                                            Text(
                                                text = "@${profile.username}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = SnapCyan)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (profile != null) {
                                        Surface(
                                            color = ObsidianSurfaceHigh,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, FlashYellow.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable { showProfileScreen = true }
                                                .testTag("header_flash_score_pill")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Bolt,
                                                    contentDescription = stringResource(id = R.string.snap_score_label),
                                                    tint = FlashYellow,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "${profile.snapScore}",
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        color = FlashYellow,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    Box {
                                        Surface(
                                            color = ObsidianSurfaceHigh,
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, ObsidianOutline)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    viewModel.resetFriendLookup()
                                                    showFriendsScreen = true
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("header_add_friends_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PersonAdd,
                                                    contentDescription = stringResource(id = R.string.add_friends),
                                                    tint = FlashYellow
                                                )
                                            }
                                        }
                                        if (pendingIncomingCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(2.dp)
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(SnapCoral)
                                                    .testTag("pending_friend_requests_badge")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Active Tab Body
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (currentTab) {
                                MainTab.CHATS -> ChatsScreen(
                                    currentUserId = currentUserId,
                                    conversationsState = conversationsState,
                                    friendshipsState = friendshipsState,
                                    favoriteFriendUids = favoriteFriendUids,
                                    onOpenConversation = { viewModel.openConversation(it) },
                                    onQuickCameraForConversation = { conv ->
                                        openCameraForReelMode = false
                                        preselectedConvIdForCamera = conv.id
                                        currentTab = MainTab.CAMERA
                                    },
                                    onOpenFriends = {
                                        viewModel.resetFriendLookup()
                                        showFriendsScreen = true
                                    }
                                )
                                MainTab.MAP -> LocationMapScreen(
                                    currentUserId = currentUserId,
                                    myProfile = profile,
                                    locationsState = locationsState,
                                    onRevealLocation = { lat, lng, city, mood, silent ->
                                        viewModel.revealMyLocation(lat, lng, city, mood, silent)
                                    },
                                    onHideLocation = { viewModel.hideMyLocation() },
                                    onOpenChatWithUser = { userLoc ->
                                        val target = CreatorProfileTarget(
                                            userId = userLoc.userId,
                                            username = userLoc.username,
                                            displayName = userLoc.displayName,
                                            avatarColor = userLoc.avatarColor,
                                            avatarBase64 = userLoc.avatarBase64
                                        )
                                        viewModel.openChatWithCreator(target) {
                                            currentTab = MainTab.CHATS
                                        }
                                    },
                                    onStartCallWithUser = { userLoc, isVideo ->
                                        viewModel.startCall(
                                            calleeUid = userLoc.userId,
                                            calleeName = userLoc.displayName,
                                            calleeAvatarColor = userLoc.avatarColor,
                                            calleeAvatarBase64 = userLoc.avatarBase64,
                                            isVideo = isVideo
                                        )
                                    }
                                )
                                MainTab.CAMERA -> CameraScreen(
                                    preselectedConversationId = preselectedConvIdForCamera,
                                    onPhotoCaptured = { base64, convId ->
                                        pendingPhotoBase64 = base64
                                        preselectedConvIdForCamera = convId
                                    }
                                )
                                MainTab.STORIES -> StoriesScreen(
                                    currentUserId = currentUserId,
                                    myProfile = profile,
                                    storiesState = storiesState,
                                    onAddStoryClick = {
                                        openCameraForReelMode = false
                                        preselectedConvIdForCamera = null
                                        currentTab = MainTab.CAMERA
                                    },
                                    onOpenStoryGroup = { viewingStoryGroup = it }
                                )
                                MainTab.REELS -> ReelsScreen(
                                    currentUserId = currentUserId,
                                    reelsState = reelsState,
                                    followingIds = followingIds,
                                    isPostingReel = isSendingSnap,
                                    suppressPlayback = activeConversation != null ||
                                        activeCall != null ||
                                        pendingPhotoBase64 != null ||
                                        viewingSnap != null ||
                                        viewingStoryGroup != null ||
                                        activeCommentReelId != null ||
                                        viewingCreatorProfile != null ||
                                        showFriendsScreen ||
                                        showProfileScreen,
                                    onPostReelMedia = { media, caption, filter, song, onComplete ->
                                        viewModel.postReelFromMedia(media, caption, filter, song, onComplete)
                                    },
                                    onOpenCameraForReel = {
                                        openCameraForReelMode = true
                                        preselectedConvIdForCamera = null
                                        currentTab = MainTab.CAMERA
                                    },
                                    onToggleLike = { viewModel.toggleLikeReel(it) },
                                    onOpenComments = { viewModel.openReelComments(it.id) },
                                    onToggleFollow = { reel ->
                                        viewModel.toggleFollowCreator(
                                            targetUserId = reel.authorId,
                                            targetUsername = reel.authorUsername,
                                            targetDisplayName = reel.authorDisplayName
                                        )
                                    },
                                    onOpenCreatorProfile = { viewingCreatorProfile = it },
                                    onDeleteReel = { viewModel.deleteReel(it) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Overlays (with BackHandler inside each composable)
        if (activeConversation != null) {
            ChatDetailScreen(
                conversation = activeConversation,
                currentUserId = currentUserId,
                messagesState = activeMessagesState,
                isSendingMedia = isSendingSnap,
                onBack = { viewModel.closeConversation() },
                onSendText = { text, replyTo -> viewModel.sendTextMessage(activeConversation, text, replyTo) },
                onSendVideoMedia = { media, replyTo -> viewModel.sendVideoMessage(activeConversation, media, replyTo = replyTo) },
                onUpdateWallpaper = { key, b64 ->
                    viewModel.updateChatWallpaper(activeConversation.id, key, b64)
                },
                onStartCall = { isVideo ->
                    viewModel.startCallFromConversation(activeConversation, isVideo)
                },
                onOpenSnapCamera = {
                    openCameraForReelMode = false
                    preselectedConvIdForCamera = activeConversation.id
                    viewModel.closeConversation()
                    currentTab = MainTab.CAMERA
                },
                onViewSnap = { snap -> viewingSnap = snap },
                onToggleSaveMessage = { msg ->
                    viewModel.toggleSaveChatMessage(activeConversation.id, msg)
                }
            )
        }

        if (pendingPhotoBase64 != null) {
            SnapEditorOverlay(
                imageBase64 = pendingPhotoBase64!!,
                currentUserId = currentUserId,
                conversations = conversations,
                preselectedConversationId = preselectedConvIdForCamera,
                defaultPostToReels = openCameraForReelMode,
                isSending = isSendingSnap,
                onDiscard = {
                    pendingPhotoBase64 = null
                    preselectedConvIdForCamera = null
                    openCameraForReelMode = false
                },
                onSendSnap = { targetIds, postToStory, postToReels, caption, filter, duration, selectedSong ->
                    viewModel.sendPhotoSnap(
                        targetConversationIds = targetIds,
                        postToMyStory = postToStory,
                        postToReels = postToReels,
                        imageBase64 = pendingPhotoBase64!!,
                        caption = caption,
                        filter = filter,
                        durationSeconds = duration,
                        selectedSong = selectedSong,
                        onComplete = {
                            pendingPhotoBase64 = null
                            preselectedConvIdForCamera = null
                            openCameraForReelMode = false
                            currentTab = when {
                                postToReels -> MainTab.REELS
                                postToStory && targetIds.isEmpty() -> MainTab.STORIES
                                else -> MainTab.CHATS
                            }
                        }
                    )
                }
            )
        }

        if (viewingSnap != null && activeConversation != null) {
            val snap = viewingSnap!!
            SnapCountdownViewer(
                message = snap,
                onSnapFinished = {
                    viewingSnap = null
                    viewModel.markSnapViewed(activeConversation, snap)
                }
            )
        }

        if (viewingStoryGroup != null) {
            val group = viewingStoryGroup!!
            StoryFullViewer(
                group = group,
                currentUserId = currentUserId,
                onMarkSeen = { viewModel.markStorySeen(it) },
                onDeleteStory = { viewModel.deleteStory(it) },
                onReplyToStory = { reply ->
                    viewModel.replyToStory(
                        authorId = group.authorId,
                        authorName = group.authorDisplayName,
                        authorAvatarColor = group.authorAvatarColor,
                        replyText = reply
                    )
                },
                onClose = { viewingStoryGroup = null }
            )
        }

        if (activeCommentReelId != null) {
            val commentReelId = activeCommentReelId!!
            val commentReel = (reelsState as? UiState.Success)?.data
                ?.firstOrNull { it.id == commentReelId }
            ReelCommentsSheet(
                reel = commentReel,
                commentsState = activeReelCommentsState,
                currentUserId = currentUserId,
                onAddComment = { text, replyTo -> viewModel.addReelComment(commentReelId, text, replyTo) },
                onDeleteComment = { commentId -> viewModel.deleteReelComment(commentReelId, commentId) },
                onOpenCreatorProfile = { viewingCreatorProfile = it },
                onClose = { viewModel.closeReelComments() }
            )
        }

        if (viewingCreatorProfile != null) {
            val baseTarget = viewingCreatorProfile!!
            var resolvedTarget by remember(baseTarget.userId) { mutableStateOf(baseTarget) }
            LaunchedEffect(baseTarget.userId, baseTarget.username) {
                viewModel.fetchLatestUserLookup(baseTarget.username)?.let { lookup ->
                    resolvedTarget = baseTarget.copy(
                        displayName = lookup.displayName.ifBlank { baseTarget.displayName },
                        avatarColor = lookup.avatarColor,
                        avatarBase64 = lookup.avatarBase64 ?: baseTarget.avatarBase64,
                        bannerKey = lookup.bannerKey.ifBlank { baseTarget.bannerKey },
                        bannerBase64 = lookup.bannerBase64 ?: baseTarget.bannerBase64,
                    )
                }
            }
            val target = resolvedTarget
            val existingFriendship = (friendshipsState as? UiState.Success)?.data
                ?.firstOrNull { it.friendUidFor(currentUserId) == target.userId }
            val creatorReels = (reelsState as? UiState.Success)?.data
                ?.filter { it.authorId == target.userId }.orEmpty()
            CreatorProfilePopup(
                target = target,
                currentUserId = currentUserId,
                isFollowing = target.userId in followingIds,
                isFavoriteFriend = target.userId in favoriteFriendUids,
                friendship = existingFriendship,
                creatorReels = creatorReels,
                onToggleFollow = {
                    viewModel.toggleFollowCreator(
                        targetUserId = target.userId,
                        targetUsername = target.username,
                        targetDisplayName = target.displayName
                    )
                },
                onChatClick = {
                    viewModel.openChatWithCreator(target) {
                        viewingCreatorProfile = null
                        currentTab = MainTab.CHATS
                    }
                },
                onStartCall = { isVideo ->
                    viewingCreatorProfile = null
                    viewModel.startCall(
                        calleeUid = target.userId,
                        calleeName = target.displayName,
                        calleeAvatarColor = target.avatarColor,
                        calleeAvatarBase64 = target.avatarBase64,
                        isVideo = isVideo
                    )
                },
                onToggleFavorite = {
                    viewModel.toggleFavoriteFriend(target.userId, target.displayName)
                },
                onAddFriend = {
                    viewModel.sendFriendRequestFromProfile(target)
                },
                onAcceptFriend = { friendship ->
                    viewModel.acceptFriendRequest(friendship)
                },
                onClose = { viewingCreatorProfile = null }
            )
        }

        if (showFriendsScreen) {
            FriendsScreen(
                currentUserId = currentUserId,
                myProfile = profile,
                friendshipsState = friendshipsState,
                lookupState = lookupState,
                processingIds = processingFriendshipIds,
                favoriteFriendUids = favoriteFriendUids,
                onSearchUsername = { viewModel.searchFriendByUsername(it) },
                onSendRequest = { viewModel.sendFriendRequest(it) },
                onAcceptRequest = { viewModel.acceptFriendRequest(it) },
                onDeclineOrRemove = { viewModel.removeFriendship(it) },
                onToggleFavorite = { uid, name -> viewModel.toggleFavoriteFriend(uid, name) },
                onOpenChat = { friendship ->
                    showFriendsScreen = false
                    viewModel.openChatWithFriend(friendship)
                    currentTab = MainTab.CHATS
                },
                onStartCall = { friendship, isVideo ->
                    showFriendsScreen = false
                    viewModel.startCall(
                        calleeUid = friendship.friendUidFor(currentUserId),
                        calleeName = friendship.friendDisplayNameFor(currentUserId),
                        calleeAvatarColor = friendship.friendAvatarColorFor(currentUserId),
                        calleeAvatarBase64 = friendship.friendAvatarBase64For(currentUserId),
                        isVideo = isVideo
                    )
                },
                onBack = { showFriendsScreen = false }
            )
        }

        if (showProfileScreen) {
            ProfileSheet(
                profile = profile,
                onSaveProfile = { username, displayName, realName, color, avatarBase64, bannerKey, bannerBase64 ->
                    viewModel.updateProfile(
                        username = username,
                        displayName = displayName,
                        realName = realName,
                        avatarColor = color,
                        avatarBase64 = avatarBase64,
                        bannerKey = bannerKey,
                        bannerBase64 = bannerBase64
                    )
                },
                onBack = { showProfileScreen = false }
            )
        }

        if (activeCall != null) {
            val call = activeCall!!
            CallOverlayScreen(
                call = call,
                currentUserId = currentUserId,
                onAnswer = { acceptVideo -> viewModel.answerCall(call, acceptVideo) },
                onEndOrDecline = { viewModel.endOrDeclineCall(call) },
                onToggleMic = { viewModel.toggleCallMic(call) },
                onToggleCamera = { viewModel.toggleCallCamera(call) },
                onSendVideoFrame = { frame -> viewModel.pushCallCameraFrame(call, frame) },
                onSendAudioChunk = { audio -> viewModel.pushCallAudioChunk(call, audio) }
            )
        }
    }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean) {
    val icon = when (tab) {
        MainTab.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
        MainTab.MAP -> if (selected) Icons.Default.Map else Icons.Outlined.Map
        MainTab.CAMERA -> if (selected) Icons.Default.CameraAlt else Icons.Outlined.CameraAlt
        MainTab.STORIES -> if (selected) Icons.Default.Groups else Icons.Outlined.Groups
        MainTab.REELS -> if (selected) Icons.Default.PlayCircle else Icons.Outlined.PlayCircle
    }
    Icon(
        imageVector = icon,
        contentDescription = stringResource(id = tab.titleRes)
    )
}
