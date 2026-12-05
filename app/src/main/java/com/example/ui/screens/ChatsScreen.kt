package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.Friendship
import com.example.ui.components.FlashAvatar
import com.example.ui.components.SnapStatusLine
import com.example.ui.components.StreakBadge
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.viewmodel.UiState

@Composable
fun ChatsScreen(
    currentUserId: String,
    conversationsState: UiState<List<Conversation>>,
    friendshipsState: UiState<List<Friendship>>,
    favoriteFriendUids: Set<String> = emptySet(),
    onOpenConversation: (Conversation) -> Unit,
    onQuickCameraForConversation: (Conversation) -> Unit,
    onOpenFriends: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterQuery by remember { mutableStateOf("") }
    val pendingIncomingCount = remember(friendshipsState) {
        (friendshipsState as? UiState.Success)?.data?.count {
            it.status == "pending" && it.recipientId == currentUserId
        } ?: 0
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
        ) {
            if (pendingIncomingCount > 0) {
                Surface(
                    color = SnapCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenFriends() }
                        .testTag("pending_friend_requests_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = SnapCyan
                            )
                            Text(
                                text = "$pendingIncomingCount pending friend request${if (pendingIncomingCount > 1) "s" else ""}",
                                style = MaterialTheme.typography.titleMedium.copy(color = SnapCyan)
                            )
                        }
                        Text(
                            text = "Review",
                            style = MaterialTheme.typography.labelLarge.copy(color = FlashYellow)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("Search chats") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FlashYellow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chats_search_input")
            )

            val activeFriendConvs = remember(conversationsState, favoriteFriendUids) {
                (conversationsState as? UiState.Success)?.data
                    .orEmpty()
                    .filter { !it.isSelfChat() }
                    .sortedByDescending { it.peerUidFor(currentUserId) in favoriteFriendUids }
                    .take(10)
            }
            if (activeFriendConvs.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(activeFriendConvs, key = { "quick_${it.id}" }) { conv ->
                        val isFav = conv.peerUidFor(currentUserId) in favoriteFriendUids
                        val hasUnread = conv.hasUnreadSnapFor == currentUserId || conv.hasUnreadChatFor == currentUserId
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .width(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenConversation(conv) }
                                .padding(vertical = 2.dp)
                                .testTag("quick_chat_chip_${conv.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .then(
                                        if (hasUnread) {
                                            Modifier.border(2.dp, SnapCoral, CircleShape)
                                        } else if (isFav) {
                                            Modifier.border(2.dp, FlashYellow, CircleShape)
                                        } else {
                                            Modifier.border(1.dp, ObsidianOutline, CircleShape)
                                        }
                                    )
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                FlashAvatar(
                                    displayName = conv.peerDisplayNameFor(currentUserId),
                                    avatarColorIndex = conv.peerAvatarColorFor(currentUserId),
                                    avatarBase64 = conv.peerAvatarBase64For(currentUserId),
                                    size = 46.dp
                                )
                            }
                            Text(
                                text = conv.peerDisplayNameFor(currentUserId).substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isFav) FlashYellow else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when (conversationsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = FlashYellow)
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = conversationsState.message,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.error
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(conversationsState.data, filterQuery, favoriteFriendUids) {
                        val q = filterQuery.trim().lowercase()
                        val matching = if (q.isEmpty()) conversationsState.data
                        else conversationsState.data.filter {
                            it.peerDisplayNameFor(currentUserId).lowercase().contains(q)
                        }
                        matching.sortedByDescending { conv ->
                            !conv.isSelfChat() && conv.peerUidFor(currentUserId) in favoriteFriendUids
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyChatsState(onAddFriends = onOpenFriends)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.id }) { conv ->
                                val isFav = !conv.isSelfChat() && conv.peerUidFor(currentUserId) in favoriteFriendUids
                                ConversationRow(
                                    conversation = conv,
                                    currentUserId = currentUserId,
                                    isFavorite = isFav,
                                    onClick = { onOpenConversation(conv) },
                                    onQuickCamera = { onQuickCameraForConversation(conv) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    currentUserId: String,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onQuickCamera: () -> Unit,
) {
    val peerName = conversation.peerDisplayNameFor(currentUserId)
    val peerColor = conversation.peerAvatarColorFor(currentUserId)
    val peerAvatarBase64 = conversation.peerAvatarBase64For(currentUserId)
    val relativeTime = remember(conversation.updatedAt, conversation.createdAt) {
        val ts = conversation.updatedAt ?: conversation.createdAt
        if (ts == null) "Just now"
        else DateUtils.getRelativeTimeSpanString(
            ts.toDate().time,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
    }

    val hasUnreadSnap = conversation.hasUnreadSnapFor == currentUserId
    val hasUnreadChat = conversation.hasUnreadChatFor == currentUserId
    val cardBorder = when {
        hasUnreadSnap -> BorderStroke(1.dp, SnapCoral.copy(alpha = 0.6f))
        hasUnreadChat -> BorderStroke(1.dp, SnapCyan.copy(alpha = 0.5f))
        isFavorite -> BorderStroke(1.dp, FlashYellow.copy(alpha = 0.28f))
        else -> BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.55f))
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        border = cardBorder,
        tonalElevation = if (hasUnreadSnap || hasUnreadChat) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .testTag("conversation_row_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlashAvatar(
                displayName = peerName,
                avatarColorIndex = peerColor,
                avatarBase64 = peerAvatarBase64,
                size = 48.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = stringResource(id = R.string.favorite_friend),
                            tint = FlashYellow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "· $relativeTime",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                SnapStatusLine(
                    conversation = conversation,
                    currentUserId = currentUserId
                )
            }

            StreakBadge(streakCount = conversation.streakCount)

            IconButton(
                onClick = onQuickCamera,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("quick_camera_${conversation.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Send Snap to $peerName",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyChatsState(
    onAddFriends: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_chats),
            contentDescription = stringResource(id = R.string.empty_chats_title),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(200.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(id = R.string.empty_chats_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(id = R.string.empty_chats_subtitle),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onAddFriends,
            colors = ButtonDefaults.buttonColors(
                containerColor = FlashYellow,
                contentColor = OnFlashYellow
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("empty_add_friends_button")
        ) {
            Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(id = R.string.add_friends),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
