package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Groups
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
import com.example.data.model.SnapMessage
import com.example.data.repository.FlashChatRepository
import com.example.ui.components.AuthScreen
import com.example.ui.components.FlashAvatar
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.ProfileSheet
import com.example.ui.screens.SnapCountdownViewer
import com.example.ui.screens.SnapEditorOverlay
import com.example.ui.screens.StoriesScreen
import com.example.ui.screens.StoryAuthorGroup
import com.example.ui.screens.StoryFullViewer
import com.example.ui.theme.FlashChatTheme
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCyan
import com.example.ui.viewmodel.FlashChatViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(val titleRes: Int, val tag: String) {
    CHATS(R.string.tab_chats, "nav_chats"),
    CAMERA(R.string.tab_camera, "nav_camera"),
    STORIES(R.string.tab_stories, "nav_stories"),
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
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val lookupState by viewModel.friendLookupState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isSendingSnap by viewModel.isSendingSnap.collectAsStateWithLifecycle()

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
    var viewingSnap by remember { mutableStateOf<SnapMessage?>(null) }
    var viewingStoryGroup by remember { mutableStateOf<StoryAuthorGroup?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val activeConversation = conversations.firstOrNull { it.id == activeConvId }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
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
                                    label = { Text(stringResource(id = tab.titleRes)) },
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
                                    .padding(4.dp)
                                    .testTag("header_profile_button")
                            ) {
                                FlashAvatar(
                                    displayName = profile?.displayName ?: "Me",
                                    avatarColorIndex = profile?.avatarColor ?: 0L,
                                    avatarBase64 = profile?.avatarBase64,
                                    size = 42.dp
                                )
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

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape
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
                        }

                        // Active Tab Body
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (currentTab) {
                                MainTab.CHATS -> ChatsScreen(
                                    currentUserId = currentUserId,
                                    conversationsState = conversationsState,
                                    friendshipsState = friendshipsState,
                                    onOpenConversation = { viewModel.openConversation(it) },
                                    onQuickCameraForConversation = { conv ->
                                        preselectedConvIdForCamera = conv.id
                                        currentTab = MainTab.CAMERA
                                    },
                                    onOpenFriends = {
                                        viewModel.resetFriendLookup()
                                        showFriendsScreen = true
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
                                        preselectedConvIdForCamera = null
                                        currentTab = MainTab.CAMERA
                                    },
                                    onOpenStoryGroup = { viewingStoryGroup = it }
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
                onBack = { viewModel.closeConversation() },
                onSendText = { viewModel.sendTextMessage(activeConversation, it) },
                onOpenSnapCamera = {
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
                isSending = isSendingSnap,
                onDiscard = {
                    pendingPhotoBase64 = null
                    preselectedConvIdForCamera = null
                },
                onSendSnap = { targetIds, postToStory, caption, filter, duration ->
                    viewModel.sendPhotoSnap(
                        targetConversationIds = targetIds,
                        postToMyStory = postToStory,
                        imageBase64 = pendingPhotoBase64!!,
                        caption = caption,
                        filter = filter,
                        durationSeconds = duration,
                        onComplete = {
                            pendingPhotoBase64 = null
                            preselectedConvIdForCamera = null
                            currentTab = if (postToStory && targetIds.isEmpty()) MainTab.STORIES else MainTab.CHATS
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

        if (showFriendsScreen) {
            FriendsScreen(
                currentUserId = currentUserId,
                myProfile = profile,
                friendshipsState = friendshipsState,
                lookupState = lookupState,
                onSearchUsername = { viewModel.searchFriendByUsername(it) },
                onSendRequest = { viewModel.sendFriendRequest(it) },
                onAcceptRequest = { viewModel.acceptFriendRequest(it) },
                onDeclineOrRemove = { viewModel.removeFriendship(it) },
                onOpenChat = { friendship ->
                    showFriendsScreen = false
                    viewModel.openChatWithFriend(friendship)
                    currentTab = MainTab.CHATS
                },
                onBack = { showFriendsScreen = false }
            )
        }

        if (showProfileScreen) {
            ProfileSheet(
                profile = profile,
                onSaveProfile = { displayName, realName, color, avatarBase64 ->
                    viewModel.updateProfile(displayName, realName, color, avatarBase64)
                },
                onBack = { showProfileScreen = false }
            )
        }
    }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean) {
    val icon = when (tab) {
        MainTab.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
        MainTab.CAMERA -> if (selected) Icons.Default.CameraAlt else Icons.Outlined.CameraAlt
        MainTab.STORIES -> if (selected) Icons.Default.Groups else Icons.Outlined.Groups
    }
    Icon(
        imageVector = icon,
        contentDescription = stringResource(id = tab.titleRes)
    )
}
