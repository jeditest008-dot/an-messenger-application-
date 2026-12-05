package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.FlashMusicPlayer
import com.example.audio.FlashSong
import com.example.data.model.Conversation
import com.example.data.model.SnapFilter
import com.example.ui.components.FilteredSnapImage
import com.example.ui.components.FlashAvatar
import com.example.ui.components.SongBadgePill
import com.example.ui.components.SongPickerOverlay
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCyan
import com.example.util.ImageCodec
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CameraScreen(
    preselectedConversationId: String?,
    onPhotoCaptured: (base64: String, preselectedConvId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashEnabled by remember { mutableStateOf(false) }
    var cameraUnavailable by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorNote by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isProcessing = true
                scope.launch {
                    ImageCodec.encodeUriToBase64(context, uri)
                        .onSuccess { encoded ->
                            isProcessing = false
                            onPhotoCaptured(encoded, preselectedConversationId)
                        }
                        .onFailure {
                            isProcessing = false
                            errorNote = it.localizedMessage ?: "Failed to load selected photo"
                        }
                }
            }
        }
    )

    val imageCapture = remember(lensFacing, flashEnabled) {
        ImageCapture.Builder()
            .setFlashMode(if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF)
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        if (hasCameraPermission && !cameraUnavailable) {
            CameraXPreview(
                lensFacing = lensFacing,
                imageCapture = imageCapture,
                onCameraError = { cameraUnavailable = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Permission prompt or Gallery fallback
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(FlashYellow.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = FlashYellow,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = if (cameraUnavailable) "Camera unavailable here"
                    else stringResource(id = R.string.camera_permission_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (cameraUnavailable)
                        "Pick a photo from your gallery to add filters, captions, and a disappearing timer."
                    else stringResource(id = R.string.camera_permission_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                if (!hasCameraPermission) {
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FlashYellow,
                            contentColor = OnFlashYellow
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 320.dp)
                            .height(50.dp)
                            .testTag("allow_camera_button")
                    ) {
                        Text(
                            text = stringResource(id = R.string.allow_camera),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 320.dp)
                        .height(50.dp)
                        .testTag("camera_gallery_fallback_button")
                ) {
                    Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null, tint = SnapCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.pick_from_gallery),
                        style = MaterialTheme.typography.labelLarge.copy(color = SnapCyan)
                    )
                }
            }
        }

        // Top Camera Controls (Flash & Flip)
        if (hasCameraPermission && !cameraUnavailable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                        IconButton(
                            onClick = { flashEnabled = !flashEnabled },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("camera_flash_button")
                        ) {
                            Icon(
                                imageVector = if (flashEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = "Toggle flash",
                                tint = if (flashEnabled) FlashYellow else Color.White
                            )
                        }
                        IconButton(
                            onClick = {
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("camera_flip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FlipCameraAndroid,
                                contentDescription = "Flip camera",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Bottom Shutter + Gallery Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("camera_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = stringResource(id = R.string.pick_from_gallery),
                        tint = Color.White
                    )
                }

                // Iconic Snap Shutter Button
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .border(5.dp, FlashYellow, CircleShape)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .clickable(enabled = !isProcessing) {
                            isProcessing = true
                            val tempFile = File(context.cacheDir, "snap_${System.currentTimeMillis()}.jpg")
                            val outputOpts = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                            imageCapture.takePicture(
                                outputOpts,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        scope.launch {
                                            ImageCodec.encodeFileToBase64(tempFile)
                                                .onSuccess { encoded ->
                                                    tempFile.delete()
                                                    isProcessing = false
                                                    onPhotoCaptured(encoded, preselectedConversationId)
                                                }
                                                .onFailure {
                                                    tempFile.delete()
                                                    isProcessing = false
                                                    errorNote = it.localizedMessage ?: "Capture failed"
                                                }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isProcessing = false
                                        errorNote = exception.localizedMessage ?: "Camera capture error"
                                    }
                                }
                            )
                        }
                        .testTag("camera_shutter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(color = FlashYellow, modifier = Modifier.size(30.dp))
                    }
                }

                Spacer(modifier = Modifier.size(52.dp))
            }
        }

        if (isProcessing && (!hasCameraPermission || cameraUnavailable)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = FlashYellow)
            }
        }

        if (errorNote != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
            ) {
                Text(
                    text = errorNote!!,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun CameraXPreview(
    lensFacing: Int,
    imageCapture: ImageCapture,
    onCameraError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }

    DisposableEffect(lensFacing, imageCapture, lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null
        providerFuture.addListener({
            try {
                provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()
                provider?.unbindAll()
                provider?.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            } catch (_: Exception) {
                onCameraError()
            }
        }, executor)

        onDispose {
            provider?.unbindAll()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
fun SnapEditorOverlay(
    imageBase64: String,
    currentUserId: String,
    conversations: List<Conversation>,
    preselectedConversationId: String?,
    defaultPostToReels: Boolean = false,
    isSending: Boolean,
    onDiscard: () -> Unit,
    onSendSnap: (
        targetConversationIds: Set<String>,
        postToMyStory: Boolean,
        postToReels: Boolean,
        caption: String,
        filter: SnapFilter,
        durationSeconds: Long,
        selectedSong: FlashSong?,
    ) -> Unit,
) {
    BackHandler {
        FlashMusicPlayer.stop()
        onDiscard()
    }

    DisposableEffect(Unit) {
        onDispose { FlashMusicPlayer.stop() }
    }

    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(SnapFilter.NORMAL) }
    var durationSeconds by remember { mutableLongStateOf(5L) }
    var selectedSong by remember { mutableStateOf<FlashSong?>(null) }
    var showSongPicker by remember { mutableStateOf(false) }
    var showSendToSheet by remember(defaultPostToReels) { mutableStateOf(defaultPostToReels) }
    var postToStory by remember { mutableStateOf(false) }
    var postToReels by remember(defaultPostToReels) { mutableStateOf(defaultPostToReels) }
    var selectedConvIds by remember(preselectedConversationId, defaultPostToReels) {
        mutableStateOf(
            if (preselectedConversationId != null) setOf(preselectedConversationId) else emptySet()
        )
    }

    LaunchedEffect(conversations, preselectedConversationId, defaultPostToReels) {
        if (!defaultPostToReels && selectedConvIds.isEmpty() && conversations.isNotEmpty() && preselectedConversationId == null) {
            selectedConvIds = setOf(conversations.first().id)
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
    ) {
        // Photo Canvas
        FilteredSnapImage(
            imageBase64 = imageBase64,
            filterKey = selectedFilter.key,
            contentDescription = "Snap preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
        )

        // Top Bar (Discard + Song Picker + Timer Pills)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        FlashMusicPlayer.stop()
                        onDiscard()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("snap_editor_discard_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Discard", tint = Color.White)
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Snap duration",
                            tint = FlashYellow,
                            modifier = Modifier.size(16.dp)
                        )
                        listOf(3L, 5L, 10L).forEach { sec ->
                            val active = durationSeconds == sec
                            Surface(
                                color = if (active) FlashYellow else Color.Transparent,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { durationSeconds = sec }
                                    .testTag("snap_timer_${sec}s")
                            ) {
                                Text(
                                    text = "${sec}s",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (active) OnFlashYellow else Color.White,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (selectedSong != null) {
                    SongBadgePill(
                        songTitle = selectedSong!!.title,
                        songArtist = selectedSong!!.artist,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showSongPicker = true }
                            .testTag("snap_add_song_button")
                    )
                } else {
                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { showSongPicker = true }
                            .testTag("snap_add_song_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = FlashYellow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.add_song),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        // Caption Overlay + Filter Chips + Send Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.58f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 160) caption = it },
                placeholder = { Text("Add a caption…", color = Color.White.copy(alpha = 0.7f)) },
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
                    .testTag("snap_caption_input")
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                        ),
                        modifier = Modifier.testTag("snap_filter_${filter.key}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        FlashMusicPlayer.stop()
                        onSendSnap(emptySet(), true, false, caption, selectedFilter, durationSeconds, selectedSong)
                    },
                    enabled = !isSending,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("snap_quick_story_button")
                ) {
                    Text(
                        text = stringResource(id = R.string.post_to_story),
                        style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
                    )
                }

                Button(
                    onClick = { showSendToSheet = true },
                    enabled = !isSending,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlashYellow,
                        contentColor = OnFlashYellow
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("snap_send_to_button")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = OnFlashYellow)
                    } else {
                        Text(
                            text = "Send To",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Recipient Picker Modal Overlay
        if (showSendToSheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { showSendToSheet = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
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
                                text = "Send To…",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            IconButton(onClick = { showSendToSheet = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = stringResource(id = R.string.my_story),
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Visible to friends for 24h",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                    Switch(
                                        checked = postToStory,
                                        onCheckedChange = { postToStory = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = FlashYellow)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = stringResource(id = R.string.post_reel),
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Share in the public FlashChat Reels feed",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                    Switch(
                                        checked = postToReels,
                                        onCheckedChange = { postToReels = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = FlashYellow),
                                        modifier = Modifier.testTag("send_to_reels_switch")
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.height(220.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(conversations, key = { it.id }) { conv ->
                                val selected = conv.id in selectedConvIds
                                val peerName = conv.peerDisplayNameFor(currentUserId)
                                Surface(
                                    color = if (selected) FlashYellow.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            selectedConvIds = if (selected) {
                                                selectedConvIds - conv.id
                                            } else {
                                                selectedConvIds + conv.id
                                            }
                                        }
                                        .testTag("recipient_row_${conv.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        FlashAvatar(
                                            displayName = peerName,
                                            avatarColorIndex = conv.peerAvatarColorFor(currentUserId),
                                            avatarBase64 = conv.peerAvatarBase64For(currentUserId),
                                            size = 40.dp
                                        )
                                        Text(
                                            text = peerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (selected) FlashYellow else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                FlashMusicPlayer.stop()
                                onSendSnap(
                                    selectedConvIds,
                                    postToStory,
                                    postToReels,
                                    caption,
                                    selectedFilter,
                                    durationSeconds,
                                    selectedSong
                                )
                            },
                            enabled = !isSending && (selectedConvIds.isNotEmpty() || postToStory || postToReels),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FlashYellow,
                                contentColor = OnFlashYellow
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("confirm_send_snap_button")
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = OnFlashYellow)
                            } else {
                                Text(
                                    text = if (postToReels && selectedConvIds.isEmpty() && !postToStory) {
                                        stringResource(id = R.string.post_reel)
                                    } else {
                                        stringResource(id = R.string.send_snap)
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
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
