package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.GoogleAuthManager
import com.example.data.model.Friendship
import com.example.data.model.UserProfile
import com.example.data.model.UsernameLookup
import com.example.ui.components.FlashAvatar
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.theme.SnapEmerald
import com.example.ui.viewmodel.FriendLookupState
import com.example.ui.viewmodel.UiState
import com.example.util.ImageCodec
import kotlinx.coroutines.launch

@Composable
fun FriendsScreen(
    currentUserId: String,
    myProfile: UserProfile?,
    friendshipsState: UiState<List<Friendship>>,
    lookupState: FriendLookupState,
    onSearchUsername: (String) -> Unit,
    onSendRequest: (UsernameLookup) -> Unit,
    onAcceptRequest: (Friendship) -> Unit,
    onDeclineOrRemove: (Friendship) -> Unit,
    onOpenChat: (Friendship) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    var searchQuery by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    var copiedHandle by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("friends_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Text(
                    text = stringResource(id = R.string.add_friends),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (myProfile != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Your Friend Handle",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Text(
                                text = "@${myProfile.username}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = FlashYellow,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(myProfile.username))
                                copiedHandle = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_my_handle_button")
                        ) {
                            Icon(
                                imageVector = if (copiedHandle) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (copiedHandle) "Copied" else "Copy")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(id = R.string.search_username_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FlashYellow,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("friend_search_input")
                )
                Button(
                    onClick = { onSearchUsername(searchQuery) },
                    enabled = searchQuery.isNotBlank() && lookupState !is FriendLookupState.Searching,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlashYellow,
                        contentColor = OnFlashYellow
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("friend_search_button")
                ) {
                    Text(
                        text = stringResource(id = R.string.search_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            when (lookupState) {
                FriendLookupState.Idle -> Unit
                FriendLookupState.Searching -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = FlashYellow)
                        Text("Looking up handle…")
                    }
                }
                FriendLookupState.NotFound -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No FlashChat user found with that exact @username.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is FriendLookupState.Error -> {
                    Text(text = lookupState.message, color = SnapCoral)
                }
                is FriendLookupState.Found -> {
                    val user = lookupState.user
                    Surface(
                        color = SnapCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FlashAvatar(
                                displayName = user.displayName,
                                avatarColorIndex = user.avatarColor,
                                avatarBase64 = user.avatarBase64,
                                size = 44.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "@${user.username}",
                                    style = MaterialTheme.typography.labelMedium.copy(color = SnapCyan)
                                )
                            }
                            if (user.userId != currentUserId) {
                                Button(
                                    onClick = { onSendRequest(user) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FlashYellow,
                                        contentColor = OnFlashYellow
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("send_friend_request_button")
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(id = R.string.send_friend_request))
                                }
                            } else {
                                Text("You", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            when (friendshipsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = FlashYellow)
                    }
                }
                is UiState.Error -> {
                    Text(text = friendshipsState.message, color = SnapCoral)
                }
                is UiState.Success -> {
                    val all = friendshipsState.data
                    val incoming = all.filter { it.status == "pending" && it.recipientId == currentUserId }
                    val outgoing = all.filter { it.status == "pending" && it.requesterId == currentUserId }
                    val accepted = all.filter { it.status == "accepted" }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (incoming.isNotEmpty()) {
                            item {
                                Text(
                                    text = stringResource(id = R.string.pending_requests),
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            items(incoming, key = { it.id }) { req ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FlashAvatar(
                                            displayName = req.requesterDisplayName,
                                            avatarColorIndex = req.requesterAvatarColor,
                                            avatarBase64 = req.requesterAvatarBase64,
                                            size = 44.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(req.requesterDisplayName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "@${req.requesterUsername}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            )
                                        }
                                        Button(
                                            onClick = { onAcceptRequest(req) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SnapEmerald,
                                                contentColor = OnFlashYellow
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("accept_friend_button_${req.id}")
                                        ) {
                                            Text(stringResource(id = R.string.accept_request))
                                        }
                                        IconButton(
                                            onClick = { onDeclineOrRemove(req) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = stringResource(id = R.string.decline_request))
                                        }
                                    }
                                }
                            }
                        }

                        if (outgoing.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Sent Requests",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            items(outgoing, key = { "out_${it.id}" }) { req ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FlashAvatar(
                                            displayName = req.recipientDisplayName,
                                            avatarColorIndex = req.recipientAvatarColor,
                                            avatarBase64 = req.recipientAvatarBase64,
                                            size = 40.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(req.recipientDisplayName, style = MaterialTheme.typography.titleMedium)
                                            Text("Pending acceptance", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = { onDeclineOrRemove(req) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = stringResource(id = R.string.your_friends),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        if (accepted.isEmpty()) {
                            item {
                                Text(
                                    text = "No friends added yet. Search by exact @username above to connect!",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        } else {
                            items(accepted, key = { "acc_${it.id}" }) { friend ->
                                val name = friend.friendDisplayNameFor(currentUserId)
                                val username = friend.friendUsernameFor(currentUserId)
                                val color = friend.friendAvatarColorFor(currentUserId)
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onOpenChat(friend) }
                                        .testTag("friend_row_${friend.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        val avatarPhoto = friend.friendAvatarBase64For(currentUserId)
                                        FlashAvatar(
                                            displayName = name,
                                            avatarColorIndex = color,
                                            avatarBase64 = avatarPhoto,
                                            size = 44.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                            Text(
                                                text = "@$username",
                                                style = MaterialTheme.typography.labelSmall.copy(color = SnapCyan)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onOpenChat(friend) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chat with $name", tint = FlashYellow)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileSheet(
    profile: UserProfile?,
    onSaveProfile: (displayName: String, realName: String, avatarColor: Long, avatarBase64: String?) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var realName by remember(profile?.realName) { mutableStateOf(profile?.realName ?: "") }
    var avatarColor by remember(profile?.avatarColor) { mutableLongStateOf(profile?.avatarColor ?: 0L) }
    var avatarBase64 by remember(profile?.avatarBase64) {
        mutableStateOf(profile?.avatarBase64?.takeIf { it.isNotBlank() })
    }
    var isUploadingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isUploadingPhoto = true
                photoError = null
                scope.launch {
                    ImageCodec.encodeAvatarUriToBase64(context, uri)
                        .onSuccess { encoded ->
                            avatarBase64 = encoded
                            isUploadingPhoto = false
                        }
                        .onFailure { err ->
                            isUploadingPhoto = false
                            photoError = err.localizedMessage ?: "Failed to load profile photo"
                        }
                }
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = stringResource(id = R.string.my_profile),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !isUploadingPhoto) {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("profile_avatar_picker")
            ) {
                FlashAvatar(
                    displayName = displayName.ifBlank { profile?.displayName ?: "F" },
                    avatarColorIndex = avatarColor,
                    avatarBase64 = avatarBase64,
                    size = 92.dp
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(FlashYellow)
                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isUploadingPhoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = OnFlashYellow,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = stringResource(id = R.string.change_photo),
                            tint = OnFlashYellow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isUploadingPhoto,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("profile_change_photo_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(id = R.string.change_photo))
                }
                if (!avatarBase64.isNullOrBlank()) {
                    TextButton(
                        onClick = { avatarBase64 = null },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("profile_remove_photo_button")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = SnapCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(id = R.string.remove_photo),
                            color = SnapCoral
                        )
                    }
                }
            }

            if (photoError != null) {
                Text(
                    text = photoError!!,
                    style = MaterialTheme.typography.bodySmall.copy(color = SnapCoral)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = displayName.ifBlank { profile?.displayName ?: "FlashUser" },
                    style = MaterialTheme.typography.headlineMedium
                )
                if (realName.isNotBlank()) {
                    Text(
                        text = realName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                Text(
                    text = "@${profile?.username ?: "flashuser"}",
                    style = MaterialTheme.typography.titleMedium.copy(color = SnapCyan)
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = FlashYellow)
                        Text(
                            text = stringResource(id = R.string.snap_score_label),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "${profile?.snapScore ?: 0L}",
                        style = MaterialTheme.typography.headlineSmall.copy(color = FlashYellow)
                    )
                }
            }

            OutlinedTextField(
                value = realName,
                onValueChange = { if (it.length <= 60) realName = it },
                label = { Text(stringResource(id = R.string.real_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_real_name_input")
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 50) displayName = it },
                label = { Text(stringResource(id = R.string.display_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_display_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AvatarPalette.forEachIndexed { index, color ->
                    val selected = avatarColor.toInt() == index
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (selected) Modifier.border(3.dp, Color.White, CircleShape) else Modifier
                            )
                            .clickable { avatarColor = index.toLong() }
                            .testTag("avatar_color_$index"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = OnFlashYellow)
                        }
                    }
                }
            }

            Button(
                onClick = { onSaveProfile(displayName, realName, avatarColor, avatarBase64) },
                enabled = displayName.isNotBlank() && !isUploadingPhoto,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlashYellow,
                    contentColor = OnFlashYellow
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_save_button")
            ) {
                Text(
                    text = stringResource(id = R.string.save_profile),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            OutlinedButton(
                onClick = {
                    GoogleAuthManager.signOut(credentialManager, scope)
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = SnapCoral)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.sign_out),
                    style = MaterialTheme.typography.labelLarge.copy(color = SnapCoral)
                )
            }
        }
    }
}
