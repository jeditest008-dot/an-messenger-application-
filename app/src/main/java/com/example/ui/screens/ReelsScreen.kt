package com.example.ui.screens

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.FlashMusicCatalog
import com.example.audio.FlashMusicPlayer
import com.example.audio.FlashSong
import com.example.data.model.CreatorProfileTarget
import com.example.data.model.Reel
import com.example.data.model.SnapFilter
import com.example.ui.components.FilteredSnapImage
import com.example.ui.components.FlashAvatar
import com.example.ui.components.SongBadgePill
import com.example.ui.components.SongPickerOverlay
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.viewmodel.UiState
import com.example.util.EncodedReelMedia
import com.example.util.ImageCodec
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ReelsFeedFilter {
    FOR_YOU,
    FOLLOWING,
}

@Composable
fun ReelsScreen(
    currentUserId: String,
    reelsState: UiState<List<Reel>>,
    followingIds: Set<String> = emptySet(),
    isPostingReel: Boolean,
    suppressPlayback: Boolean,
    onPostReelMedia: (media: EncodedReelMedia, caption: String, filter: SnapFilter, song: FlashSong?, onComplete: () -> Unit) -> Unit,
    onOpenCameraForReel: () -> Unit,
    onToggleLike: (String) -> Unit,
    onOpenComments: (Reel) -> Unit,
    onToggleFollow: (Reel) -> Unit,
    onOpenCreatorProfile: (CreatorProfileTarget) -> Unit,
    onDeleteReel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFeed by remember { mutableStateOf(ReelsFeedFilter.FOR_YOU) }

    var composerMedia by remember { mutableStateOf<EncodedReelMedia?>(null) }
    var isEncodingMedia by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var showCreateChooser by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isEncodingMedia = true
                mediaError = null
                scope.launch {
                    ImageCodec.encodeReelMediaUri(context, uri)
                        .onSuccess { encoded ->
                            isEncodingMedia = false
                            composerMedia = encoded
                        }
                        .onFailure { err ->
                            isEncodingMedia = false
                            mediaError = err.localizedMessage ?: "Unable to load selected photo/video"
                        }
                }
            }
        }
    )

    DisposableEffect(Unit) {
        onDispose { FlashMusicPlayer.stop() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        when (reelsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = FlashYellow)
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = reelsState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }

            is UiState.Success -> {
                val allReels = reelsState.data
                if (allReels.isEmpty()) {
                    LaunchedEffect(Unit) { FlashMusicPlayer.stop() }
                    EmptyReelsState(
                        onPickMedia = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        onOpenCamera = onOpenCameraForReel
                    )
                } else {
                    val displayedReels = remember(allReels, selectedFeed, followingIds) {
                        if (selectedFeed == ReelsFeedFilter.FOLLOWING) {
                            allReels.filter { it.authorId in followingIds }
                        } else {
                            allReels
                        }
                    }

                    val pagerState = rememberPagerState(pageCount = { displayedReels.size })
                    val currentReel = displayedReels.getOrNull(pagerState.currentPage)

                    LaunchedEffect(
                        currentReel?.id,
                        currentReel?.songId,
                        displayedReels.isEmpty(),
                        isMuted,
                        composerMedia != null,
                        suppressPlayback
                    ) {
                        if (displayedReels.isEmpty() || composerMedia != null || suppressPlayback || isMuted) {
                            FlashMusicPlayer.stop()
                        } else {
                            val song = FlashMusicCatalog.findById(currentReel?.songId)
                            if (song != null) {
                                FlashMusicPlayer.play(context, song)
                            } else {
                                FlashMusicPlayer.stop()
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (displayedReels.isEmpty()) {
                            EmptyFollowingReelsState(
                                onSwitchToForYou = { selectedFeed = ReelsFeedFilter.FOR_YOU }
                            )
                        } else {
                            VerticalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("reels_vertical_pager")
                            ) { pageIndex ->
                                val reel = displayedReels[pageIndex]
                                ReelPageItem(
                                    reel = reel,
                                    isCurrentPage = pageIndex == pagerState.currentPage && composerMedia == null && !suppressPlayback,
                                    isLikedByMe = currentUserId in reel.likedByUids,
                                    isFollowing = reel.authorId in followingIds,
                                    isOwner = reel.authorId == currentUserId,
                                    isMuted = isMuted,
                                    onToggleMute = { isMuted = !isMuted },
                                    onToggleLike = { onToggleLike(reel.id) },
                                    onOpenComments = { onOpenComments(reel) },
                                    onToggleFollow = { onToggleFollow(reel) },
                                    onOpenCreatorProfile = {
                                        onOpenCreatorProfile(
                                            CreatorProfileTarget(
                                                userId = reel.authorId,
                                                username = reel.authorUsername,
                                                displayName = reel.authorDisplayName,
                                                avatarColor = reel.authorAvatarColor,
                                                avatarBase64 = reel.authorAvatarBase64,
                                            )
                                        )
                                    },
                                    onDelete = { onDeleteReel(reel.id) }
                                )
                            }
                        }

                        ReelsTopOverlayBar(
                            selectedFeed = selectedFeed,
                            onSelectFeed = { selectedFeed = it },
                            hasAudio = !currentReel?.songId.isNullOrBlank(),
                            isMuted = isMuted,
                            onToggleMute = { isMuted = !isMuted },
                            onCreateClick = { showCreateChooser = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                        )
                    }
                }
            }
        }

        if (isEncodingMedia) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = FlashYellow)
                    Text(
                        text = "Preparing Reel…",
                        style = MaterialTheme.typography.titleMedium.copy(color = Color.White)
                    )
                }
            }
        }

        if (mediaError != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
            ) {
                Text(
                    text = mediaError!!,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        if (showCreateChooser) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.68f))
                    .clickable { showCreateChooser = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(id = R.string.create_reel),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            IconButton(onClick = { showCreateChooser = false }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(id = R.string.close))
                            }
                        }

                        Button(
                            onClick = {
                                showCreateChooser = false
                                mediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FlashYellow,
                                contentColor = OnFlashYellow
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("reel_pick_gallery_button")
                        ) {
                            Icon(Icons.Default.VideoLibrary, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.reel_from_gallery),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                showCreateChooser = false
                                onOpenCameraForReel()
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("reel_open_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = SnapCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.reel_from_camera),
                                style = MaterialTheme.typography.titleMedium.copy(color = SnapCyan)
                            )
                        }
                    }
                }
            }
        }

        if (composerMedia != null) {
            ReelComposerOverlay(
                media = composerMedia!!,
                isPosting = isPostingReel,
                onDiscard = {
                    FlashMusicPlayer.stop()
                    composerMedia = null
                },
                onPostReel = { caption, filter, song ->
                    onPostReelMedia(composerMedia!!, caption, filter, song) {
                        FlashMusicPlayer.stop()
                        composerMedia = null
                    }
                }
            )
        }
    }
}

@Composable
private fun ReelsTopOverlayBar(
    selectedFeed: ReelsFeedFilter,
    onSelectFeed: (ReelsFeedFilter) -> Unit,
    hasAudio: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.52f),
            shape = RoundedCornerShape(50)
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FeedTabChip(
                    label = stringResource(id = R.string.for_you),
                    selected = selectedFeed == ReelsFeedFilter.FOR_YOU,
                    onClick = { onSelectFeed(ReelsFeedFilter.FOR_YOU) },
                    modifier = Modifier.testTag("reels_filter_for_you")
                )
                FeedTabChip(
                    label = stringResource(id = R.string.following_feed),
                    selected = selectedFeed == ReelsFeedFilter.FOLLOWING,
                    onClick = { onSelectFeed(ReelsFeedFilter.FOLLOWING) },
                    modifier = Modifier.testTag("reels_filter_following")
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasAudio) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("reels_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White
                    )
                }
            }

            IconButton(
                onClick = onCreateClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(FlashYellow)
                    .testTag("reels_create_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(id = R.string.create_reel),
                    tint = OnFlashYellow
                )
            }
        }
    }
}

@Composable
private fun FeedTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) FlashYellow else Color.Transparent,
        shape = RoundedCornerShape(50),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (selected) OnFlashYellow else Color.White,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ReelPageItem(
    reel: Reel,
    isCurrentPage: Boolean,
    isLikedByMe: Boolean,
    isFollowing: Boolean,
    isOwner: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenCreatorProfile: () -> Unit,
    onDelete: () -> Unit,
) {
    val activeFrames = remember(reel.id, reel.framesBase64, reel.imageBase64) {
        if (reel.framesBase64.isNotEmpty()) reel.framesBase64 else listOf(reel.imageBase64)
    }
    var frameIndex by remember(reel.id) { mutableIntStateOf(0) }
    var showHeartBurst by remember(reel.id) { mutableStateOf(false) }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650L)
            showHeartBurst = false
        }
    }

    LaunchedEffect(reel.id, isCurrentPage, activeFrames.size) {
        if (isCurrentPage && activeFrames.size > 1) {
            while (true) {
                delay(420L)
                frameIndex = (frameIndex + 1) % activeFrames.size
            }
        }
    }

    val motion = rememberInfiniteTransition(label = "reelMotion")
    val zoomScale by motion.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isCurrentPage && activeFrames.size == 1) 1.08f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reelZoom"
    )

    val relativeTime = remember(reel.createdAt) {
        val ts = reel.createdAt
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
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(ObsidianBg)
            .pointerInput(reel.id, isLikedByMe) {
                detectTapGestures(
                    onDoubleTap = {
                        if (!isLikedByMe) {
                            onToggleLike()
                        }
                        showHeartBurst = true
                    }
                )
            }
            .testTag("reel_page_${reel.id}")
    ) {
        FilteredSnapImage(
            imageBase64 = activeFrames.getOrElse(frameIndex) { reel.imageBase64 },
            filterKey = reel.filterName,
            contentDescription = "Reel by ${reel.authorDisplayName}",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent)))
        )

        Surface(
            color = Color.Black.copy(alpha = 0.5f),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 68.dp, start = 14.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = FlashYellow,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (reel.mediaKind == "video") "Video Reel · ${reel.durationSeconds}s" else "Photo Reel",
                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
                )
            }
        }

        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn(initialScale = 0.4f) + fadeIn(),
            exit = scaleOut(targetScale = 1.25f) + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = SnapCoral,
                modifier = Modifier.size(96.dp)
            )
        }

        // Bottom Overlay: Author + Follow + Caption + Song + Right Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))))
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenCreatorProfile)
                            .padding(vertical = 2.dp, horizontal = 2.dp)
                            .testTag("reel_author_profile_${reel.id}")
                    ) {
                        FlashAvatar(
                            displayName = reel.authorDisplayName,
                            avatarColorIndex = reel.authorAvatarColor,
                            avatarBase64 = reel.authorAvatarBase64,
                            size = 42.dp
                        )
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = reel.authorDisplayName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "@${reel.authorUsername} · $relativeTime",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            )
                        }
                    }
                    if (!isOwner) {
                        Surface(
                            color = if (isFollowing) Color.Black.copy(alpha = 0.48f) else FlashYellow,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .then(
                                    if (isFollowing) Modifier.border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(50))
                                    else Modifier
                                )
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onToggleFollow)
                                .testTag("reel_follow_button_${reel.authorId}")
                        ) {
                            Text(
                                text = stringResource(id = if (isFollowing) R.string.following else R.string.follow),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isFollowing) Color.White else OnFlashYellow,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                if (reel.caption.isNotBlank()) {
                    Text(
                        text = reel.caption,
                        style = MaterialTheme.typography.bodyLarge.copy(color = Color.White)
                    )
                }

                if (!reel.songTitle.isNullOrBlank()) {
                    SongBadgePill(
                        songTitle = reel.songTitle,
                        songArtist = reel.songArtist ?: "FlashMusic",
                        isMuted = isMuted,
                        onToggleMute = onToggleMute
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onToggleLike,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .testTag("reel_like_button_${reel.id}")
                    ) {
                        Icon(
                            imageVector = if (isLikedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like reel",
                            tint = if (isLikedByMe) SnapCoral else Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${reel.likeCount}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onOpenComments,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .testTag("reel_comment_button_${reel.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = stringResource(id = R.string.comments),
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${reel.commentCount}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                if (isOwner) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .testTag("reel_delete_button_${reel.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete reel",
                            tint = SnapCoral
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFollowingReelsState(
    onSwitchToForYou: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "No reels from people you follow yet",
            style = MaterialTheme.typography.headlineSmall.copy(color = Color.White),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Follow creators in For You to see their latest Reels right here.",
            style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.72f)),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onSwitchToForYou,
            colors = ButtonDefaults.buttonColors(
                containerColor = FlashYellow,
                contentColor = OnFlashYellow
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("reels_switch_to_for_you_button")
        ) {
            Text(
                text = "Browse For You",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun EmptyReelsState(
    onPickMedia: () -> Unit,
    onOpenCamera: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .background(FlashYellow.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = null,
                tint = FlashYellow,
                modifier = Modifier.size(42.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(id = R.string.empty_reels_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(id = R.string.empty_reels_subtitle),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onPickMedia,
            colors = ButtonDefaults.buttonColors(
                containerColor = FlashYellow,
                contentColor = OnFlashYellow
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .height(50.dp)
                .testTag("empty_reel_gallery_button")
        ) {
            Icon(Icons.Default.VideoLibrary, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.reel_from_gallery),
                style = MaterialTheme.typography.labelLarge
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenCamera,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .height(50.dp)
                .testTag("empty_reel_camera_button")
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = SnapCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.reel_from_camera),
                style = MaterialTheme.typography.labelLarge.copy(color = SnapCyan)
            )
        }
    }
}

@Composable
private fun ReelComposerOverlay(
    media: EncodedReelMedia,
    isPosting: Boolean,
    onDiscard: () -> Unit,
    onPostReel: (caption: String, filter: SnapFilter, song: FlashSong?) -> Unit,
) {
    BackHandler { onDiscard() }

    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(SnapFilter.NORMAL) }
    var selectedSong by remember { mutableStateOf<FlashSong?>(null) }
    var showSongPicker by remember { mutableStateOf(false) }

    val frames = remember(media) {
        if (media.framesBase64.isNotEmpty()) media.framesBase64 else listOf(media.coverBase64)
    }
    var previewIndex by remember(media) { mutableIntStateOf(0) }

    LaunchedEffect(frames.size, showSongPicker) {
        if (!showSongPicker && frames.size > 1) {
            while (true) {
                delay(420L)
                previewIndex = (previewIndex + 1) % frames.size
            }
        }
    }

    LaunchedEffect(selectedSong?.id, showSongPicker) {
        if (showSongPicker) return@LaunchedEffect
        val song = selectedSong
        if (song != null) FlashMusicPlayer.play(context, song) else FlashMusicPlayer.stop()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("reel_composer_overlay")
    ) {
        FilteredSnapImage(
            imageBase64 = frames.getOrElse(previewIndex) { media.coverBase64 },
            filterKey = selectedFilter.key,
            contentDescription = "Reel preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDiscard,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .testTag("reel_composer_discard_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Discard", tint = Color.White)
            }

            Surface(
                color = if (selectedSong != null) FlashYellow else Color.Black.copy(alpha = 0.62f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { showSongPicker = true }
                    .testTag("reel_add_song_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (selectedSong != null) OnFlashYellow else FlashYellow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = selectedSong?.title ?: stringResource(id = R.string.add_song),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (selectedSong != null) OnFlashYellow else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 300) caption = it },
                placeholder = { Text("Write a caption for your Reel…", color = Color.White.copy(alpha = 0.7f)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = FlashYellow,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                    focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                    unfocusedContainerColor = Color.Black.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reel_caption_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SnapFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        leadingIcon = if (selectedFilter == filter) {
                            { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FlashYellow,
                            selectedLabelColor = OnFlashYellow,
                            selectedLeadingIconColor = OnFlashYellow,
                            containerColor = Color.White.copy(alpha = 0.14f),
                            labelColor = Color.White
                        )
                    )
                }
            }

            Button(
                onClick = { onPostReel(caption, selectedFilter, selectedSong) },
                enabled = !isPosting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlashYellow,
                    contentColor = OnFlashYellow
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_post_reel_button")
            ) {
                if (isPosting) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = OnFlashYellow)
                } else {
                    Text(
                        text = stringResource(id = R.string.post_reel),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        if (showSongPicker) {
            SongPickerOverlay(
                selectedSong = selectedSong,
                onSelectSong = { selectedSong = it },
                onDismiss = { showSongPicker = false }
            )
        }
    }
}
