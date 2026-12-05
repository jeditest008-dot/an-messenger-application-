package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.FlashMusicCatalog
import com.example.audio.FlashMusicPlayer
import com.example.audio.FlashSong
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan

@Composable
fun SongPickerOverlay(
    selectedSong: FlashSong?,
    onSelectSong: (FlashSong?) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler {
        FlashMusicPlayer.stop()
        onDismiss()
    }

    DisposableEffect(Unit) {
        onDispose { FlashMusicPlayer.stop() }
    }

    val context = LocalContext.current
    val customSongs by FlashMusicCatalog.customSongs.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("All") }
    var previewingSongId by remember { mutableStateOf<String?>(null) }

    val deviceAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val customSong = FlashMusicCatalog.registerDeviceSong(context, uri)
                FlashMusicPlayer.stop()
                onSelectSong(customSong)
                onDismiss()
            }
        }
    )

    val allSongs = remember(customSongs) { customSongs + FlashMusicCatalog.songs }
    val genres = remember(customSongs) {
        listOf("All") + allSongs.map { it.genre }.distinct()
    }
    val filteredSongs = remember(searchQuery, selectedGenre, allSongs) {
        val q = searchQuery.trim().lowercase()
        allSongs.filter { song ->
            val matchesGenre = selectedGenre == "All" || song.genre == selectedGenre
            val matchesQuery = q.isEmpty() ||
                song.title.lowercase().contains(q) ||
                song.artist.lowercase().contains(q) ||
                song.genre.lowercase().contains(q)
            matchesGenre && matchesQuery
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.98f),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("song_picker_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(FlashYellow.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = FlashYellow
                        )
                    }
                    Text(
                        text = stringResource(id = R.string.select_song),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                IconButton(
                    onClick = {
                        FlashMusicPlayer.stop()
                        onDismiss()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("song_picker_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(id = R.string.close))
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search songs, artists, genres…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FlashYellow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("song_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(genres) { genre ->
                    FilterChip(
                        selected = selectedGenre == genre,
                        onClick = { selectedGenre = genre },
                        label = { Text(genre) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FlashYellow,
                            selectedLabelColor = OnFlashYellow
                        )
                    )
                }
            }

            OutlinedButton(
                onClick = { deviceAudioLauncher.launch(arrayOf("audio/*")) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("song_pick_device_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = SnapCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.pick_device_song),
                    color = SnapCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (selectedSong != null) {
                OutlinedButton(
                    onClick = {
                        FlashMusicPlayer.stop()
                        onSelectSong(null)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("song_remove_button")
                ) {
                    Text(
                        text = "${stringResource(id = R.string.remove_song)} (${selectedSong.title})",
                        color = SnapCoral
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredSongs, key = { it.id }) { song ->
                    val isSelected = selectedSong?.id == song.id
                    val isPreviewing = previewingSongId == song.id

                    Surface(
                        color = if (isSelected) FlashYellow.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                FlashMusicPlayer.stop()
                                onSelectSong(song)
                                onDismiss()
                            }
                            .testTag("song_row_${song.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPreviewing) {
                                        FlashMusicPlayer.stop()
                                        previewingSongId = null
                                    } else {
                                        previewingSongId = song.id
                                        FlashMusicPlayer.play(context, song)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (isPreviewing) FlashYellow else MaterialTheme.colorScheme.surfaceVariant)
                                    .testTag("song_preview_${song.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPreviewing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPreviewing) "Pause preview" else "Preview ${song.title}",
                                    tint = if (isPreviewing) OnFlashYellow else FlashYellow
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${song.artist} · ${song.genre} · ${song.durationLabel}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (isPreviewing) SnapCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = FlashYellow
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        FlashMusicPlayer.stop()
                                        onSelectSong(song)
                                        onDismiss()
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Use", color = FlashYellow, fontWeight = FontWeight.Bold)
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
fun SongBadgePill(
    songTitle: String,
    songArtist: String,
    modifier: Modifier = Modifier,
    isMuted: Boolean = false,
    onToggleMute: (() -> Unit)? = null,
) {
    val pulse = rememberInfiniteTransition(label = "songBars")
    val barScale by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(480),
            repeatMode = RepeatMode.Reverse
        ),
        label = "songBarScale"
    )

    Surface(
        color = Color.Black.copy(alpha = 0.62f),
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.height(14.dp)
            ) {
                val h1 = if (isMuted) 4.dp else (6 + 8 * barScale).dp
                val h2 = if (isMuted) 4.dp else (14 - 7 * barScale).dp
                val h3 = if (isMuted) 4.dp else (5 + 9 * barScale).dp
                Box(modifier = Modifier.width(3.dp).height(h1).clip(RoundedCornerShape(2.dp)).background(FlashYellow))
                Box(modifier = Modifier.width(3.dp).height(h2).clip(RoundedCornerShape(2.dp)).background(SnapCyan))
                Box(modifier = Modifier.width(3.dp).height(h3).clip(RoundedCornerShape(2.dp)).background(FlashYellow))
            }

            Text(
                text = "$songTitle · $songArtist",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 220.dp)
            )

            if (onToggleMute != null) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Unmute song" else "Mute song",
                    tint = FlashYellow,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onToggleMute() }
                )
            }
        }
    }
}
