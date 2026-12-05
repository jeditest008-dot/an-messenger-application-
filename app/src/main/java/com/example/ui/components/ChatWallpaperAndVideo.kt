package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SnapMessage
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnFlashYellow
import com.example.util.ImageCodec
import kotlinx.coroutines.delay

enum class ChatWallpaperPreset(
    val key: String,
    val label: String,
    val colors: List<Color>,
) {
    DEFAULT("default", "Obsidian", listOf(Color(0xFF0D1015), Color(0xFF151B27), Color(0xFF0D1015))),
    MIDNIGHT("midnight", "Midnight", listOf(Color(0xFF090B1A), Color(0xFF1F2A56), Color(0xFF0D1326))),
    SUNSET("sunset", "Sunset", listOf(Color(0xFF2B1028), Color(0xFF7A2847), Color(0xFF1C1018))),
    OCEAN("ocean", "Ocean", listOf(Color(0xFF06212E), Color(0xFF0E4D64), Color(0xFF081B26))),
    AURORA("aurora", "Aurora", listOf(Color(0xFF1E1136), Color(0xFF472173), Color(0xFF121024))),
    EMERALD("emerald", "Emerald", listOf(Color(0xFF09241B), Color(0xFF14523C), Color(0xFF081A14))),
}

@Composable
fun ChatWallpaperBackground(
    wallpaperKey: String,
    wallpaperBase64: String?,
    modifier: Modifier = Modifier,
) {
    val customBitmap = remember(wallpaperKey, wallpaperBase64) {
        if (wallpaperKey == "custom") ImageCodec.decodeBase64ToImageBitmap(wallpaperBase64) else null
    }
    if (customBitmap != null) {
        Box(modifier = modifier) {
            Image(
                bitmap = customBitmap,
                contentDescription = "Chat wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f))
            )
        }
    } else {
        val preset = ChatWallpaperPreset.entries.firstOrNull { it.key == wallpaperKey }
            ?: ChatWallpaperPreset.DEFAULT
        Box(
            modifier = modifier.background(
                Brush.verticalGradient(preset.colors)
            )
        )
    }
}

@Composable
fun ChatWallpaperPickerSheet(
    currentKey: String,
    isEncoding: Boolean,
    onSelectPreset: (String) -> Unit,
    onPickCustomPhoto: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable { onClose() }
            .testTag("chat_wallpaper_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .clickable(enabled = false) {}
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.change_wallpaper),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_wallpaper_sheet_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(id = R.string.close))
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(ChatWallpaperPreset.entries, key = { it.key }) { preset ->
                        val selected = currentKey == preset.key
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onSelectPreset(preset.key)
                                    onClose()
                                }
                                .testTag("wallpaper_preset_${preset.key}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 74.dp, height = 104.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.verticalGradient(preset.colors))
                                    .then(
                                        if (selected) Modifier.border(3.dp, FlashYellow, RoundedCornerShape(16.dp))
                                        else Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(FlashYellow),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = OnFlashYellow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) FlashYellow else MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onPickCustomPhoto,
                        enabled = !isEncoding,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FlashYellow,
                            contentColor = OnFlashYellow
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("wallpaper_custom_photo_button")
                    ) {
                        if (isEncoding) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = OnFlashYellow, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.choose_custom_wallpaper),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onSelectPreset("default")
                            onClose()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("wallpaper_reset_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(id = R.string.reset_wallpaper))
                    }
                }
            }
        }
    }
}

@Composable
fun VideoMessageViewer(
    message: SnapMessage,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    val frames = remember(message.id, message.framesBase64, message.imageBase64) {
        when {
            message.framesBase64.isNotEmpty() -> message.framesBase64
            !message.imageBase64.isNullOrBlank() -> listOf(message.imageBase64)
            else -> emptyList()
        }
    }
    var frameIndex by remember(message.id) { mutableIntStateOf(0) }

    LaunchedEffect(message.id, frames.size) {
        if (frames.size > 1) {
            while (true) {
                delay(380L)
                frameIndex = (frameIndex + 1) % frames.size
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("video_message_viewer")
    ) {
        FilteredSnapImage(
            imageBase64 = frames.getOrNull(frameIndex) ?: message.imageBase64,
            filterKey = message.filterName,
            contentDescription = "Video message from ${message.senderName}",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = FlashYellow,
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = OnFlashYellow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Video · ${message.durationSeconds.coerceAtLeast(1L)}s",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    )
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .testTag("close_video_viewer_button")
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
