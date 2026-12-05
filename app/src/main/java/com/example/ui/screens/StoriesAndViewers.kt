package com.example.ui.screens

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.FlashMusicCatalog
import com.example.audio.FlashMusicPlayer
import com.example.data.model.SnapMessage
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.example.ui.components.FilteredSnapImage
import com.example.ui.components.FlashAvatar
import com.example.ui.components.SongBadgePill
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay

data class StoryAuthorGroup(
    val authorId: String,
    val authorDisplayName: String,
    val authorUsername: String,
    val authorAvatarColor: Long,
    val authorAvatarBase64: String? = null,
    val stories: List<Story>,
    val hasUnseen: Boolean,
)

@Composable
fun StoriesScreen(
    currentUserId: String,
    myProfile: UserProfile?,
    storiesState: UiState<List<Story>>,
    onAddStoryClick: () -> Unit,
    onOpenStoryGroup: (StoryAuthorGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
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
            when (storiesState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = FlashYellow)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = storiesState.message,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                is UiState.Success -> {
                    val allStories = storiesState.data
                    val myStories = remember(allStories, currentUserId) {
                        allStories.filter { it.authorId == currentUserId }
                    }
                    val friendGroups = remember(allStories, currentUserId) {
                        allStories
                            .filter { it.authorId != currentUserId }
                            .groupBy { it.authorId }
                            .map { (authorId, list) ->
                                val latest = list.last()
                                StoryAuthorGroup(
                                    authorId = authorId,
                                    authorDisplayName = latest.authorDisplayName,
                                    authorUsername = latest.authorUsername,
                                    authorAvatarColor = latest.authorAvatarColor,
                                    authorAvatarBase64 = latest.authorAvatarBase64,
                                    stories = list.sortedBy { it.createdAt?.toDate()?.time ?: 0L },
                                    hasUnseen = list.any { currentUserId !in it.seenByUids }
                                )
                            }
                    }

                    // My Story Card
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                if (myStories.isNotEmpty()) {
                                    val first = myStories.last()
                                    onOpenStoryGroup(
                                        StoryAuthorGroup(
                                            authorId = currentUserId,
                                            authorDisplayName = myProfile?.displayName ?: first.authorDisplayName,
                                            authorUsername = myProfile?.username ?: first.authorUsername,
                                            authorAvatarColor = myProfile?.avatarColor ?: first.authorAvatarColor,
                                            authorAvatarBase64 = myProfile?.avatarBase64 ?: first.authorAvatarBase64,
                                            stories = myStories.sortedBy { it.createdAt?.toDate()?.time ?: 0L },
                                            hasUnseen = false
                                        )
                                    )
                                } else {
                                    onAddStoryClick()
                                }
                            }
                            .testTag("my_story_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FlashAvatar(
                                displayName = myProfile?.displayName ?: myStories.firstOrNull()?.authorDisplayName ?: "Me",
                                avatarColorIndex = myProfile?.avatarColor ?: myStories.firstOrNull()?.authorAvatarColor ?: 0L,
                                avatarBase64 = myProfile?.avatarBase64 ?: myStories.lastOrNull()?.authorAvatarBase64,
                                size = 48.dp,
                                showStoryRing = myStories.isNotEmpty(),
                                isUnviewedStory = myStories.isNotEmpty()
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(id = R.string.my_story),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (myStories.isEmpty()) "Tap + to share a 24h story"
                                    else "${myStories.size} active snap${if (myStories.size > 1) "s" else ""} · Tap to view",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            IconButton(
                                onClick = onAddStoryClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(FlashYellow)
                                    .testTag("add_my_story_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAPhoto,
                                    contentDescription = "Add to My Story",
                                    tint = OnFlashYellow
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (friendGroups.isEmpty() && myStories.isEmpty()) {
                        EmptyStoriesState(onAddStoryClick = onAddStoryClick)
                    } else if (friendGroups.isNotEmpty()) {
                        Text(
                            text = stringResource(id = R.string.friends_stories),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(friendGroups, key = { it.authorId }) { group ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onOpenStoryGroup(group) }
                                        .padding(6.dp)
                                        .testTag("story_ring_${group.authorId}")
                                ) {
                                    FlashAvatar(
                                        displayName = group.authorDisplayName,
                                        avatarColorIndex = group.authorAvatarColor,
                                        avatarBase64 = group.authorAvatarBase64,
                                        size = 58.dp,
                                        showStoryRing = true,
                                        isUnviewedStory = group.hasUnseen
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = group.authorDisplayName.split(" ").first(),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(friendGroups, key = { "card_${it.authorId}" }) { group ->
                                val latest = group.stories.last()
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable { onOpenStoryGroup(group) }
                                        .testTag("story_card_${group.authorId}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        FilteredSnapImage(
                                            imageBase64 = latest.imageBase64,
                                            filterKey = latest.filterName,
                                            contentDescription = "${group.authorDisplayName} story thumbnail",
                                            modifier = Modifier
                                                .size(72.dp, 92.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = group.authorDisplayName,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                            Text(
                                                text = "@${group.authorUsername}",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = SnapCyan
                                                )
                                            )
                                            if (latest.caption.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = latest.caption,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 2
                                                )
                                            }
                                            if (!latest.songTitle.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.MusicNote,
                                                        contentDescription = null,
                                                        tint = FlashYellow,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "${latest.songTitle} · ${latest.songArtist ?: ""}",
                                                        style = MaterialTheme.typography.labelSmall.copy(color = FlashYellow),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Only user's own story exists
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Add friends to see their 24-hour stories here alongside yours!",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.padding(18.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStoriesState(onAddStoryClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_stories),
            contentDescription = stringResource(id = R.string.empty_stories_title),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(190.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(id = R.string.empty_stories_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(id = R.string.empty_stories_subtitle),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onAddStoryClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = FlashYellow,
                contentColor = OnFlashYellow
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("empty_post_story_button")
        ) {
            Icon(imageVector = Icons.Default.AddAPhoto, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(id = R.string.post_to_story), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SnapCountdownViewer(
    message: SnapMessage,
    onSnapFinished: () -> Unit,
) {
    BackHandler { onSnapFinished() }

    val totalSeconds = message.durationSeconds.coerceIn(1L, 15L).toInt()
    var remainingSeconds by remember(message.id) { mutableIntStateOf(totalSeconds) }
    var progress by remember(message.id) { mutableFloatStateOf(1f) }

    LaunchedEffect(message.id) {
        val totalMs = totalSeconds * 1000L
        val stepMs = 50L
        var elapsed = 0L
        while (elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            progress = (1f - elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            remainingSeconds = (((totalMs - elapsed) + 999L) / 1000L).toInt().coerceAtLeast(1)
        }
        onSnapFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .clickable { onSnapFinished() }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("snap_countdown_viewer")
    ) {
        FilteredSnapImage(
            imageBase64 = message.imageBase64,
            filterKey = message.filterName,
            contentDescription = "Disappearing photo snap",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Top Header + Countdown Ring
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))
                )
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "Disappears after viewing",
                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.8f))
                )
            }

            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { progress },
                    color = FlashYellow,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    strokeWidth = 4.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Text(
                    text = "$remainingSeconds",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        if (message.text.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.titleLarge.copy(color = Color.White),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun StoryFullViewer(
    group: StoryAuthorGroup,
    currentUserId: String,
    onMarkSeen: (Story) -> Unit,
    onDeleteStory: (String) -> Unit,
    onReplyToStory: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler {
        FlashMusicPlayer.stop()
        onClose()
    }

    DisposableEffect(Unit) {
        onDispose { FlashMusicPlayer.stop() }
    }

    var currentIndex by remember(group.authorId) { mutableIntStateOf(0) }
    val stories = group.stories
    if (stories.isEmpty()) {
        FlashMusicPlayer.stop()
        onClose()
        return
    }
    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val story = stories[safeIndex]
    val context = LocalContext.current
    var progress by remember(story.id) { mutableFloatStateOf(0f) }
    var replyText by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }

    LaunchedEffect(story.id, story.songId, isMuted, paused) {
        val song = FlashMusicCatalog.findById(story.songId)
        if (song != null && !isMuted && !paused) {
            FlashMusicPlayer.play(context, song)
        } else {
            FlashMusicPlayer.stop()
        }
    }

    LaunchedEffect(story.id) {
        onMarkSeen(story)
        progress = 0f
        val durationMs = 5000L
        var elapsed = 0L
        val step = 50L
        while (elapsed < durationMs) {
            delay(step)
            if (!paused && replyText.isBlank()) {
                elapsed += step
                progress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            }
        }
        if (safeIndex < stories.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            FlashMusicPlayer.stop()
            onClose()
        }
    }

    val relativeTime = remember(story.createdAt) {
        val ts = story.createdAt
        if (ts == null) "Just now"
        else DateUtils.getRelativeTimeSpanString(
            ts.toDate().time,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("story_full_viewer")
    ) {
        FilteredSnapImage(
            imageBase64 = story.imageBase64,
            filterKey = story.filterName,
            contentDescription = "Story photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(safeIndex, stories.size) {
                    detectTapGestures(
                        onPress = {
                            paused = true
                            tryAwaitRelease()
                            paused = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.35f) {
                                if (safeIndex > 0) currentIndex = safeIndex - 1
                            } else {
                                if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1
                                else onClose()
                            }
                        }
                    )
                }
        )

        // Segmented Progress + Author Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                stories.forEachIndexed { idx, _ ->
                    val barProgress = when {
                        idx < safeIndex -> 1f
                        idx == safeIndex -> progress
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { barProgress },
                        color = FlashYellow,
                        trackColor = Color.White.copy(alpha = 0.3f),
                        modifier = Modifier
                            .weight(1f)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlashAvatar(
                        displayName = group.authorDisplayName,
                        avatarColorIndex = group.authorAvatarColor,
                        avatarBase64 = group.authorAvatarBase64,
                        size = 38.dp
                    )
                    Column {
                        Text(
                            text = group.authorDisplayName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = relativeTime,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!story.songId.isNullOrBlank()) {
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("story_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute story song" else "Mute story song",
                                tint = FlashYellow
                            )
                        }
                    }

                    if (story.authorId == currentUserId) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = "Views",
                                    tint = FlashYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${story.seenByUids.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                onDeleteStory(story.id)
                                if (stories.size <= 1) {
                                    FlashMusicPlayer.stop()
                                    onClose()
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_story_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete story",
                                tint = SnapCoral
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            FlashMusicPlayer.stop()
                            onClose()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_story_viewer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(id = R.string.close),
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // Song + Caption + Reply Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
                )
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!story.songTitle.isNullOrBlank()) {
                SongBadgePill(
                    songTitle = story.songTitle,
                    songArtist = story.songArtist ?: "FlashMusic",
                    isMuted = isMuted,
                    onToggleMute = { isMuted = !isMuted },
                    modifier = Modifier.testTag("story_song_badge")
                )
            }

            if (story.caption.isNotBlank()) {
                Text(
                    text = story.caption,
                    style = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (story.authorId != currentUserId) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("Reply to ${group.authorDisplayName}…", color = Color.White.copy(alpha = 0.7f)) },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = FlashYellow,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                            focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("story_reply_input")
                    )
                    IconButton(
                        onClick = {
                            if (replyText.isNotBlank()) {
                                onReplyToStory(replyText)
                                replyText = ""
                            }
                        },
                        enabled = replyText.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (replyText.isNotBlank()) FlashYellow else Color.White.copy(alpha = 0.2f))
                            .testTag("story_reply_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send reply",
                            tint = if (replyText.isNotBlank()) OnFlashYellow else Color.White
                        )
                    }
                }
            }
        }
    }
}
