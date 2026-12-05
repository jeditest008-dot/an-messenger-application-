package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.SnapMessage
import com.example.ui.components.ChatWallpaperBackground
import com.example.ui.components.ChatWallpaperPickerSheet
import com.example.ui.components.FilteredSnapImage
import com.example.ui.components.FlashAvatar
import com.example.ui.components.StreakBadge
import com.example.ui.components.VideoMessageViewer
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.viewmodel.UiState
import com.example.util.EncodedReelMedia
import com.example.util.ImageCodec
import kotlinx.coroutines.launch

@Composable
fun ChatDetailScreen(
    conversation: Conversation,
    currentUserId: String,
    messagesState: UiState<List<SnapMessage>>,
    isSendingMedia: Boolean = false,
    onBack: () -> Unit,
    onSendText: (String, SnapMessage?) -> Unit,
    onSendVideoMedia: (EncodedReelMedia, SnapMessage?) -> Unit,
    onUpdateWallpaper: (wallpaperKey: String, wallpaperBase64: String?) -> Unit,
    onStartCall: (isVideo: Boolean) -> Unit = {},
    onOpenSnapCamera: () -> Unit,
    onViewSnap: (SnapMessage) -> Unit,
    onToggleSaveMessage: (SnapMessage) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf("") }
    var replyingToMessage by remember(conversation.id) { mutableStateOf<SnapMessage?>(null) }
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var isEncodingVideo by remember { mutableStateOf(false) }
    var isEncodingWallpaper by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var viewingVideoMessage by remember { mutableStateOf<SnapMessage?>(null) }

    val listState = rememberLazyListState()
    val peerName = conversation.peerDisplayNameFor(currentUserId)
    val peerColor = conversation.peerAvatarColorFor(currentUserId)
    val peerAvatarBase64 = conversation.peerAvatarBase64For(currentUserId)

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isEncodingVideo = true
                mediaError = null
                scope.launch {
                    ImageCodec.encodeReelMediaUri(context, uri)
                        .onSuccess { encoded ->
                            isEncodingVideo = false
                            val reply = replyingToMessage
                            replyingToMessage = null
                            onSendVideoMedia(encoded, reply)
                        }
                        .onFailure { err ->
                            isEncodingVideo = false
                            mediaError = err.localizedMessage ?: "Failed to prepare video"
                        }
                }
            }
        }
    )

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isEncodingWallpaper = true
                mediaError = null
                scope.launch {
                    ImageCodec.encodeWallpaperUriToBase64(context, uri)
                        .onSuccess { base64 ->
                            isEncodingWallpaper = false
                            showWallpaperSheet = false
                            onUpdateWallpaper("custom", base64)
                        }
                        .onFailure { err ->
                            isEncodingWallpaper = false
                            mediaError = err.localizedMessage ?: "Failed to load wallpaper"
                        }
                }
            }
        }
    )

    LaunchedEffect(messagesState) {
        val count = (messagesState as? UiState.Success)?.data?.size ?: 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to chats"
                        )
                    }

                    FlashAvatar(
                        displayName = peerName,
                        avatarColorIndex = peerColor,
                        avatarBase64 = peerAvatarBase64,
                        size = 40.dp
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = peerName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                        Text(
                            text = if (conversation.isSelfChat()) "Personal disappearing vault" else "Tap chats to save · Snaps vanish after view",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            maxLines = 1
                        )
                    }

                    if (conversation.streakCount > 0) {
                        StreakBadge(streakCount = conversation.streakCount)
                    }

                    if (!conversation.isSelfChat()) {
                        IconButton(
                            onClick = { onStartCall(false) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_voice_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = stringResource(id = R.string.voice_call),
                                tint = Color(0xFF2EE59D)
                            )
                        }
                        IconButton(
                            onClick = { onStartCall(true) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_video_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = stringResource(id = R.string.video_call),
                                tint = SnapCyan
                            )
                        }
                    }

                    IconButton(
                        onClick = { showWallpaperSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_wallpaper_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wallpaper,
                            contentDescription = stringResource(id = R.string.change_wallpaper),
                            tint = SnapCyan
                        )
                    }

                    IconButton(
                        onClick = onOpenSnapCamera,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_header_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Send Snap",
                            tint = FlashYellow
                        )
                    }
                }
            }

            // Messages + Wallpaper Background
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                ChatWallpaperBackground(
                    wallpaperKey = conversation.wallpaperKey,
                    wallpaperBase64 = conversation.wallpaperBase64,
                    modifier = Modifier.fillMaxSize()
                )

                when (messagesState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator(color = FlashYellow)
                    }
                    is UiState.Error -> {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = messagesState.message,
                                style = MaterialTheme.typography.bodyLarge.copy(color = SnapCoral),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    is UiState.Success -> {
                        val messages = messagesState.data
                        if (messages.isEmpty()) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.52f),
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.padding(32.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(22.dp)
                                ) {
                                    Text(
                                        text = "Start a FlashChat",
                                        style = MaterialTheme.typography.titleLarge.copy(color = Color.White)
                                    )
                                    Text(
                                        text = "Send a disappearing Snap, share a Video, or type a message below.",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = Color.White.copy(alpha = 0.85f)
                                        ),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 640.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    when (msg.messageType) {
                                        "snap" -> SnapMessageRow(
                                            message = msg,
                                            isMe = msg.senderId == currentUserId,
                                            onViewSnap = { onViewSnap(msg) },
                                            onReply = { replyingToMessage = msg }
                                        )
                                        "video" -> VideoMessageRow(
                                            message = msg,
                                            isMe = msg.senderId == currentUserId,
                                            onWatchVideo = { viewingVideoMessage = msg },
                                            onToggleSave = { onToggleSaveMessage(msg) },
                                            onReply = { replyingToMessage = msg }
                                        )
                                        else -> TextMessageRow(
                                            message = msg,
                                            isMe = msg.senderId == currentUserId,
                                            onToggleSave = { onToggleSaveMessage(msg) },
                                            onReply = { replyingToMessage = msg }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (mediaError != null) {
                    Surface(
                        color = SnapCoral,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = mediaError!!,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val activeReply = replyingToMessage
                    if (activeReply != null) {
                        val replyPreview = when (activeReply.messageType) {
                            "snap" -> activeReply.text.ifBlank { "Photo Snap" }
                            "video" -> activeReply.text.ifBlank { "Video clip" }
                            else -> activeReply.text
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SnapCyan.copy(alpha = 0.14f))
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("chat_reply_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = null,
                                tint = SnapCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(id = R.string.replying_to, activeReply.senderName),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = SnapCyan,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = replyPreview,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { replyingToMessage = null },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("cancel_chat_reply_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(id = R.string.cancel_reply)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onOpenSnapCamera,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(FlashYellow)
                                .testTag("chat_composer_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Capture Photo Snap",
                                tint = OnFlashYellow
                            )
                        }

                        IconButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            enabled = !isEncodingVideo && !isSendingMedia,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("chat_composer_video_button")
                        ) {
                            if (isEncodingVideo || isSendingMedia) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = FlashYellow,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = stringResource(id = R.string.send_video),
                                    tint = SnapCyan
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text(
                                    text = stringResource(id = R.string.type_a_chat),
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            },
                            singleLine = false,
                            maxLines = 3,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = SnapCyan,
                                focusedBorderColor = SnapCyan,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                                focusedContainerColor = Color(0xFF1A202C),
                                unfocusedContainerColor = Color(0xFF1A202C)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )

                        IconButton(
                            onClick = {
                                val trimmed = draft.trim()
                                if (trimmed.isNotEmpty()) {
                                    val reply = replyingToMessage
                                    replyingToMessage = null
                                    onSendText(trimmed, reply)
                                    draft = ""
                                }
                            },
                            enabled = draft.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (draft.isNotBlank()) SnapCyan else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .testTag("chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send chat",
                                tint = if (draft.isNotBlank()) OnFlashYellow else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (showWallpaperSheet) {
            ChatWallpaperPickerSheet(
                currentKey = conversation.wallpaperKey,
                isEncoding = isEncodingWallpaper,
                onSelectPreset = { key -> onUpdateWallpaper(key, null) },
                onPickCustomPhoto = {
                    wallpaperPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onClose = { showWallpaperSheet = false }
            )
        }

        if (viewingVideoMessage != null) {
            VideoMessageViewer(
                message = viewingVideoMessage!!,
                onClose = { viewingVideoMessage = null }
            )
        }
    }
}

@Composable
private fun QuotedMessageSnippet(
    senderName: String,
    previewText: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Reply,
            contentDescription = null,
            tint = SnapCyan,
            modifier = Modifier.size(14.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = senderName,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = SnapCyan,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (previewText.isNotBlank()) {
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.85f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TextMessageRow(
    message: SnapMessage,
    isMe: Boolean,
    onToggleSave: () -> Unit,
    onReply: () -> Unit,
) {
    val accent = if (isMe) SnapCyan else SnapCoral
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Color.Black.copy(alpha = if (message.savedInChat) 0.68f else 0.50f)
            )
            .border(
                width = 1.dp,
                color = if (message.savedInChat) FlashYellow.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onToggleSave() }
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 10.dp)
            .testTag("chat_message_${message.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isMe) "ME" else message.senderName.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onReply,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reply_message_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = stringResource(id = R.string.reply),
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Icon(
                    imageVector = if (message.savedInChat) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (message.savedInChat) "Saved in chat" else "Tap to save",
                    tint = if (message.savedInChat) FlashYellow else Color.White.copy(alpha = 0.7f),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(16.dp)
                )
            }
        }
        if (!message.replyToMessageId.isNullOrBlank()) {
            Box(modifier = Modifier.padding(end = 8.dp)) {
                QuotedMessageSnippet(
                    senderName = message.replyToSenderName ?: "Friend",
                    previewText = message.replyToPreviewText ?: ""
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge.copy(color = Color.White)
            )
        }
    }
}

@Composable
private fun VideoMessageRow(
    message: SnapMessage,
    isMe: Boolean,
    onWatchVideo: () -> Unit,
    onToggleSave: () -> Unit,
    onReply: () -> Unit,
) {
    val accent = if (isMe) SnapCyan else FlashYellow
    Surface(
        color = Color.Black.copy(alpha = 0.56f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable { onWatchVideo() }
            .testTag("video_message_${message.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            if (!message.replyToMessageId.isNullOrBlank()) {
                QuotedMessageSnippet(
                    senderName = message.replyToSenderName ?: "Friend",
                    previewText = message.replyToPreviewText ?: ""
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 88.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    FilteredSnapImage(
                        imageBase64 = message.imageBase64,
                        filterKey = message.filterName,
                        contentDescription = "Video thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Watch video",
                            tint = FlashYellow,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isMe) "YOU SENT A VIDEO" else "${message.senderName.uppercase()} SENT A VIDEO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Tap to watch · ${message.durationSeconds.coerceAtLeast(1L)}s",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.9f)),
                            maxLines = 2
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onReply,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reply_message_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = stringResource(id = R.string.reply),
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (message.savedInChat) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (message.savedInChat) "Saved in chat" else "Tap to save",
                            tint = if (message.savedInChat) FlashYellow else Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapMessageRow(
    message: SnapMessage,
    isMe: Boolean,
    onViewSnap: () -> Unit,
    onReply: () -> Unit,
) {
    val canOpen = !message.expired && !message.imageBase64.isNullOrBlank()
    val pulse = rememberInfiniteTransition(label = "snapPulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.78f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "snapAlpha"
    )

    Surface(
        color = if (canOpen) SnapCoral.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.48f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (canOpen) alpha else 0.78f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = canOpen) { onViewSnap() }
            .testTag("snap_message_${message.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = when {
                    canOpen -> Icons.Default.Visibility
                    message.expired -> Icons.Default.LockOpen
                    else -> Icons.Default.CheckBoxOutlineBlank
                },
                contentDescription = null,
                tint = if (canOpen) SnapCoral else Color.White.copy(alpha = 0.7f)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMe) "YOU SENT A SNAP" else "${message.senderName.uppercase()} SENT A SNAP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (canOpen) SnapCoral else Color.White.copy(alpha = 0.72f),
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        canOpen -> "${stringResource(id = R.string.tap_to_view_snap)} · ${message.durationSeconds}s"
                        else -> "${stringResource(id = R.string.snap_opened)} · Disappeared"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (canOpen) Color.White else Color.White.copy(alpha = 0.75f)
                    )
                )
            }

            IconButton(
                onClick = onReply,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reply_message_${message.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = stringResource(id = R.string.reply),
                    tint = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}
