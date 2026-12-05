package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.SnapMessage
import com.example.ui.components.FlashAvatar
import com.example.ui.components.StreakBadge
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.viewmodel.UiState

@Composable
fun ChatDetailScreen(
    conversation: Conversation,
    currentUserId: String,
    messagesState: UiState<List<SnapMessage>>,
    onBack: () -> Unit,
    onSendText: (String) -> Unit,
    onOpenSnapCamera: () -> Unit,
    onViewSnap: (SnapMessage) -> Unit,
    onToggleSaveMessage: (SnapMessage) -> Unit,
) {
    BackHandler { onBack() }

    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val peerName = conversation.peerDisplayNameFor(currentUserId)
    val peerColor = conversation.peerAvatarColorFor(currentUserId)
    val peerAvatarBase64 = conversation.peerAvatarBase64For(currentUserId)

    LaunchedEffect(messagesState) {
        val count = (messagesState as? UiState.Success)?.data?.size ?: 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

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

                StreakBadge(streakCount = conversation.streakCount)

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

        // Messages
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(color = FlashYellow)
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.padding(24.dp)
                    )
                }
                is UiState.Success -> {
                    val messages = messagesState.data
                    if (messages.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Text(
                                text = "Start a FlashChat",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Send a disappearing Photo Snap or type a quick message below.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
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
                                if (msg.messageType == "snap") {
                                    SnapMessageRow(
                                        message = msg,
                                        isMe = msg.senderId == currentUserId,
                                        onViewSnap = { onViewSnap(msg) }
                                    )
                                } else {
                                    TextMessageRow(
                                        message = msg,
                                        isMe = msg.senderId == currentUserId,
                                        onToggleSave = { onToggleSaveMessage(msg) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(stringResource(id = R.string.type_a_chat)) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SnapCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                IconButton(
                    onClick = {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendText(trimmed)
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

@Composable
private fun TextMessageRow(
    message: SnapMessage,
    isMe: Boolean,
    onToggleSave: () -> Unit,
) {
    val accent = if (isMe) SnapCyan else SnapCoral
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (message.savedInChat) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
            )
            .clickable { onToggleSave() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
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
            Icon(
                imageVector = if (message.savedInChat) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = if (message.savedInChat) "Saved in chat" else "Tap to save",
                tint = if (message.savedInChat) FlashYellow else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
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
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun SnapMessageRow(
    message: SnapMessage,
    isMe: Boolean,
    onViewSnap: () -> Unit,
) {
    val canOpen = !message.expired && !message.imageBase64.isNullOrBlank()
    val pulse = rememberInfiniteTransition(label = "snapPulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "snapAlpha"
    )

    Surface(
        color = if (canOpen) SnapCoral.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (canOpen) alpha else 0.72f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = canOpen) { onViewSnap() }
            .testTag("snap_message_${message.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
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
                tint = if (canOpen) SnapCoral else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMe) "YOU SENT A SNAP" else "${message.senderName.uppercase()} SENT A SNAP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (canOpen) SnapCoral else MaterialTheme.colorScheme.onSurfaceVariant,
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
                        color = if (canOpen) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}
