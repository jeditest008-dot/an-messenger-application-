package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.CallMediaEngine
import com.example.audio.FlashMusicPlayer
import com.example.data.model.CallSession
import com.example.ui.components.FlashAvatar
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.theme.SnapEmerald
import com.example.util.ImageCodec
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@Composable
fun CallOverlayScreen(
    call: CallSession,
    currentUserId: String,
    onAnswer: (acceptVideo: Boolean) -> Unit,
    onEndOrDecline: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onSendVideoFrame: (String) -> Unit,
    onSendAudioChunk: (String) -> Unit,
) {
    BackHandler { onEndOrDecline() }

    val context = LocalContext.current
    val isCaller = call.isCaller(currentUserId)
    val peerName = call.peerNameFor(currentUserId)
    val peerColor = call.peerAvatarColorFor(currentUserId)
    val peerAvatarBase64 = call.peerAvatarBase64For(currentUserId)
    val myMicEnabled = call.myMicEnabledFor(currentUserId)
    val myCameraEnabled = call.myCameraEnabledFor(currentUserId)
    val peerMicEnabled = call.peerMicEnabledFor(currentUserId)
    val peerCameraEnabled = call.peerCameraEnabledFor(currentUserId)
    val peerFrameBase64 = call.peerFrameBase64For(currentUserId)
    val peerAudioBase64 = call.peerAudioBase64For(currentUserId)
    val peerAudioSeq = call.peerAudioSeqFor(currentUserId)

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }
    var speakerOn by remember(call.id) { mutableStateOf(call.callType == "video") }
    var elapsedSeconds by remember(call.id) { mutableLongStateOf(0L) }
    var cameraUnavailable by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { results ->
            hasMicPermission = results[Manifest.permission.RECORD_AUDIO] ?: hasMicPermission
            hasCameraPermission = results[Manifest.permission.CAMERA] ?: hasCameraPermission
        }
    )

    val micLevel by CallMediaEngine.micLevel.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        FlashMusicPlayer.stop()
    }

    DisposableEffect(Unit) {
        onDispose { CallMediaEngine.stopAll(context) }
    }

    LaunchedEffect(call.id, call.status, isCaller) {
        if (call.status == "ringing") {
            CallMediaEngine.startRingingTone(context, isIncoming = !isCaller)
        } else {
            CallMediaEngine.stopRingingTone()
        }
    }

    LaunchedEffect(call.id, call.status, isCaller, myCameraEnabled) {
        if (isCaller || call.status == "active") {
            val missing = buildList {
                if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
                if ((myCameraEnabled || call.callType == "video") && !hasCameraPermission) {
                    add(Manifest.permission.CAMERA)
                }
            }
            if (missing.isNotEmpty()) {
                permissionLauncher.launch(missing.toTypedArray())
            }
        }
    }

    LaunchedEffect(speakerOn) {
        CallMediaEngine.setSpeakerphone(context, speakerOn)
    }

    LaunchedEffect(call.id, call.status, myMicEnabled, hasMicPermission) {
        if (call.status == "active" && myMicEnabled && hasMicPermission) {
            CallMediaEngine.startMicCapture(context, call.id) { audioBase64 ->
                onSendAudioChunk(audioBase64)
            }
        } else {
            CallMediaEngine.stopMicCapture()
        }
    }

    LaunchedEffect(call.id, call.status, peerAudioSeq, peerAudioBase64, peerMicEnabled) {
        if (call.status == "active" && peerMicEnabled) {
            CallMediaEngine.playRemoteAudioChunk(call.id, peerAudioSeq, peerAudioBase64)
        }
    }

    LaunchedEffect(call.id, call.status) {
        if (call.status == "active") {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    val isIncomingRinging = call.status == "ringing" && !isCaller

    Surface(
        color = ObsidianBg,
        modifier = Modifier
            .fillMaxSize()
            .testTag("call_overlay_screen")
    ) {
        if (isIncomingRinging) {
            IncomingCallContent(
                peerName = peerName,
                peerColor = peerColor,
                peerAvatarBase64 = peerAvatarBase64,
                isVideoCall = call.callType == "video",
                onDecline = onEndOrDecline,
                onAcceptAudio = {
                    val missing = if (!hasMicPermission) arrayOf(Manifest.permission.RECORD_AUDIO) else null
                    if (missing != null) permissionLauncher.launch(missing)
                    onAnswer(false)
                },
                onAcceptVideo = {
                    val missing = buildList {
                        if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
                        if (!hasCameraPermission) add(Manifest.permission.CAMERA)
                    }
                    if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
                    onAnswer(true)
                }
            )
        } else {
            ActiveCallContent(
                call = call,
                peerName = peerName,
                peerColor = peerColor,
                peerAvatarBase64 = peerAvatarBase64,
                myMicEnabled = myMicEnabled,
                myCameraEnabled = myCameraEnabled,
                peerMicEnabled = peerMicEnabled,
                peerCameraEnabled = peerCameraEnabled,
                peerFrameBase64 = peerFrameBase64,
                hasMicPermission = hasMicPermission,
                hasCameraPermission = hasCameraPermission,
                cameraUnavailable = cameraUnavailable,
                lensFacing = lensFacing,
                speakerOn = speakerOn,
                micLevel = micLevel,
                elapsedSeconds = elapsedSeconds,
                onRequestPermissions = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.RECORD_AUDIO,
                            Manifest.permission.CAMERA
                        )
                    )
                },
                onToggleMic = onToggleMic,
                onToggleCamera = {
                    if (!myCameraEnabled && !hasCameraPermission) {
                        permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                    }
                    onToggleCamera()
                },
                onFlipCamera = {
                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                        CameraSelector.LENS_FACING_BACK
                    } else {
                        CameraSelector.LENS_FACING_FRONT
                    }
                },
                onToggleSpeaker = { speakerOn = !speakerOn },
                onCameraUnavailable = { cameraUnavailable = true },
                onSendVideoFrame = onSendVideoFrame,
                onEndCall = onEndOrDecline
            )
        }
    }
}

@Composable
private fun IncomingCallContent(
    peerName: String,
    peerColor: Long,
    peerAvatarBase64: String?,
    isVideoCall: Boolean,
    onDecline: () -> Unit,
    onAcceptAudio: () -> Unit,
    onAcceptVideo: () -> Unit,
) {
    val pulse = rememberInfiniteTransition(label = "incomingRing")
    val ringScale by pulse.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringScale"
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF101828), ObsidianBg, Color(0xFF0A0E16))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = (if (isVideoCall) SnapCyan else SnapEmerald).copy(alpha = 0.18f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = stringResource(
                        id = if (isVideoCall) R.string.incoming_video_call else R.string.incoming_voice_call
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (isVideoCall) SnapCyan else SnapEmerald,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .scale(ringScale)
                        .alpha(ringAlpha)
                        .clip(CircleShape)
                        .border(3.dp, FlashYellow, CircleShape)
                )
                FlashAvatar(
                    displayName = peerName,
                    avatarColorIndex = peerColor,
                    avatarBase64 = peerAvatarBase64,
                    size = 116.dp
                )
            }
            Text(
                text = peerName,
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )
            Text(
                text = "FlashChat Live Call",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White.copy(alpha = 0.7f)
                )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallRoundActionButton(
                icon = Icons.Default.CallEnd,
                label = stringResource(id = R.string.decline),
                containerColor = SnapCoral,
                contentColor = Color.White,
                onClick = onDecline,
                testTag = "call_decline_button"
            )
            CallRoundActionButton(
                icon = Icons.Default.Call,
                label = stringResource(id = R.string.accept),
                containerColor = SnapEmerald,
                contentColor = OnFlashYellow,
                onClick = onAcceptAudio,
                testTag = "call_accept_audio_button"
            )
            if (isVideoCall) {
                CallRoundActionButton(
                    icon = Icons.Default.Videocam,
                    label = stringResource(id = R.string.video_call),
                    containerColor = SnapCyan,
                    contentColor = OnFlashYellow,
                    onClick = onAcceptVideo,
                    testTag = "call_accept_video_button"
                )
            }
        }
    }
}

@Composable
private fun ActiveCallContent(
    call: CallSession,
    peerName: String,
    peerColor: Long,
    peerAvatarBase64: String?,
    myMicEnabled: Boolean,
    myCameraEnabled: Boolean,
    peerMicEnabled: Boolean,
    peerCameraEnabled: Boolean,
    peerFrameBase64: String?,
    hasMicPermission: Boolean,
    hasCameraPermission: Boolean,
    cameraUnavailable: Boolean,
    lensFacing: Int,
    speakerOn: Boolean,
    micLevel: Float,
    elapsedSeconds: Long,
    onRequestPermissions: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onCameraUnavailable: () -> Unit,
    onSendVideoFrame: (String) -> Unit,
    onEndCall: () -> Unit,
) {
    val peerBitmap = remember(peerFrameBase64) {
        ImageCodec.decodeBase64ToImageBitmap(peerFrameBase64)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Remote Video Stage or Audio Avatar Stage
        if (call.status == "active" && peerCameraEnabled && peerBitmap != null) {
            Image(
                bitmap = peerBitmap,
                contentDescription = "$peerName video feed",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF131B2B), ObsidianBg, Color(0xFF0A0D14))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    FlashAvatar(
                        displayName = peerName,
                        avatarColorIndex = peerColor,
                        avatarBase64 = peerAvatarBase64,
                        size = 120.dp
                    )
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    val statusLabel = when (call.status) {
                        "ringing" -> stringResource(id = R.string.calling)
                        "active" -> formatCallDuration(elapsedSeconds)
                        else -> call.status.replaceFirstChar { it.uppercase() }
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.titleMedium.copy(color = SnapCyan)
                    )
                    if (call.status == "active" && !peerMicEnabled) {
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MicOff,
                                    contentDescription = null,
                                    tint = SnapCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$peerName is muted",
                                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Call Info + Mic VU + Permission Banner
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.52f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (call.status == "active") SnapEmerald else FlashYellow)
                        )
                        Text(
                            text = if (call.status == "active") {
                                "$peerName · ${formatCallDuration(elapsedSeconds)}"
                            } else {
                                "$peerName · ${stringResource(id = R.string.calling)}"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                if (myMicEnabled && hasMicPermission && call.status == "active") {
                    Surface(
                        color = Color.Black.copy(alpha = 0.52f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Microphone active",
                                tint = SnapEmerald,
                                modifier = Modifier.size(15.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction = micLevel.coerceIn(0.15f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(SnapEmerald)
                                )
                            }
                        }
                    }
                }
            }

            val needsCameraPerm = myCameraEnabled && !hasCameraPermission
            if (!hasMicPermission || needsCameraPerm) {
                Button(
                    onClick = onRequestPermissions,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlashYellow,
                        contentColor = OnFlashYellow
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("call_grant_permissions_button")
                ) {
                    Text(
                        text = stringResource(id = R.string.grant_mic_camera_hint),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Local Camera PiP Preview + Live Frame Capture
        if (myCameraEnabled && hasCameraPermission && !cameraUnavailable) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 64.dp, end = 16.dp)
                    .size(width = 112.dp, height = 156.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(2.dp, FlashYellow.copy(alpha = 0.75f), RoundedCornerShape(20.dp))
                    .background(Color.Black)
                    .testTag("call_local_pip_preview")
            ) {
                CallLocalCameraPreview(
                    lensFacing = lensFacing,
                    isActiveCall = call.status == "active",
                    onCameraError = onCameraUnavailable,
                    onFrameCaptured = onSendVideoFrame,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Bottom Call Controls Capsule
        Surface(
            color = Color.Black.copy(alpha = 0.68f),
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallRoundActionButton(
                    icon = if (myMicEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                    label = stringResource(id = if (myMicEnabled) R.string.mute_mic else R.string.unmute_mic),
                    containerColor = if (myMicEnabled) Color.White.copy(alpha = 0.18f) else Color.White,
                    contentColor = if (myMicEnabled) Color.White else ObsidianBg,
                    onClick = onToggleMic,
                    testTag = "call_mic_button"
                )
                CallRoundActionButton(
                    icon = if (myCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                    label = stringResource(id = if (myCameraEnabled) R.string.camera_off else R.string.camera_on),
                    containerColor = if (myCameraEnabled) SnapCyan else Color.White.copy(alpha = 0.18f),
                    contentColor = if (myCameraEnabled) OnFlashYellow else Color.White,
                    onClick = onToggleCamera,
                    testTag = "call_camera_button"
                )
                CallRoundActionButton(
                    icon = Icons.Default.FlipCameraAndroid,
                    label = stringResource(id = R.string.flip_camera),
                    containerColor = Color.White.copy(alpha = if (myCameraEnabled) 0.18f else 0.08f),
                    contentColor = Color.White.copy(alpha = if (myCameraEnabled) 1f else 0.4f),
                    enabled = myCameraEnabled,
                    onClick = onFlipCamera,
                    testTag = "call_flip_camera_button"
                )
                CallRoundActionButton(
                    icon = if (speakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.Hearing,
                    label = stringResource(id = R.string.speaker),
                    containerColor = if (speakerOn) FlashYellow else Color.White.copy(alpha = 0.18f),
                    contentColor = if (speakerOn) OnFlashYellow else Color.White,
                    onClick = onToggleSpeaker,
                    testTag = "call_speaker_button"
                )
                CallRoundActionButton(
                    icon = Icons.Default.CallEnd,
                    label = stringResource(id = R.string.end_call),
                    containerColor = SnapCoral,
                    contentColor = Color.White,
                    onClick = onEndCall,
                    testTag = "call_end_button"
                )
            }
        }
    }
}

@Composable
private fun CallRoundActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(containerColor)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White.copy(alpha = if (enabled) 0.9f else 0.45f)
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CallLocalCameraPreview(
    lensFacing: Int,
    isActiveCall: Boolean,
    onCameraError: () -> Unit,
    onFrameCaptured: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val currentActive by rememberUpdatedState(isActiveCall)
    val currentLens by rememberUpdatedState(lensFacing)
    val currentOnFrame by rememberUpdatedState(onFrameCaptured)

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    LaunchedEffect(lensFacing) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()
                val preview = Preview.Builder().build().apply {
                    setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                var lastSentAt = 0L
                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    try {
                        val now = System.currentTimeMillis()
                        if (currentActive && now - lastSentAt >= 850L) {
                            lastSentAt = now
                            val bitmap = imageProxy.toBitmap()
                            val encoded = ImageCodec.encodeCallBitmapToBase64(
                                bitmap = bitmap,
                                rotationDegrees = imageProxy.imageInfo.rotationDegrees,
                                mirrorHorizontal = currentLens == CameraSelector.LENS_FACING_FRONT
                            )
                            if (encoded.isNotBlank()) {
                                ContextCompat.getMainExecutor(context).execute {
                                    currentOnFrame(encoded)
                                }
                            }
                        }
                    } catch (_: Throwable) {
                    } finally {
                        imageProxy.close()
                    }
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
            } catch (_: Throwable) {
                onCameraError()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

private fun formatCallDuration(totalSeconds: Long): String {
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return "%02d:%02d".format(mins, secs)
}
