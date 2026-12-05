package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserLocation
import com.example.data.model.UserProfile
import com.example.location.DeviceLocation
import com.example.location.FlashLocationProvider
import com.example.ui.components.FlashAvatar
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.ui.theme.SnapEmerald
import com.example.ui.theme.SnapViolet
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val MapMoodPresets = listOf(
    "Chilling",
    "Coffee",
    "Out & About",
    "Listening",
    "Gaming",
    "Studying"
)

@Composable
fun LocationMapScreen(
    currentUserId: String,
    myProfile: UserProfile?,
    locationsState: UiState<List<UserLocation>>,
    onRevealLocation: (lat: Double, lng: Double, cityLabel: String, moodStatus: String, silent: Boolean) -> Unit,
    onHideLocation: () -> Unit,
    onOpenChatWithUser: (UserLocation) -> Unit,
    onStartCallWithUser: (UserLocation, isVideo: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locations = (locationsState as? UiState.Success)?.data.orEmpty()
    val mySharedLocation = remember(locations, currentUserId) {
        locations.firstOrNull { it.userId == currentUserId }
    }
    val friendLocations = remember(locations, currentUserId) {
        locations.filter { it.userId != currentUserId }
    }
    val isRevealed = mySharedLocation != null

    var hasPermission by remember {
        mutableStateOf(FlashLocationProvider.hasLocationPermission(context))
    }
    var permissionDeniedNotice by remember { mutableStateOf(false) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var localPreviewLocation by remember { mutableStateOf<DeviceLocation?>(null) }
    var selectedMood by remember(mySharedLocation?.moodStatus) {
        mutableStateOf(mySharedLocation?.moodStatus?.ifBlank { "Chilling" } ?: "Chilling")
    }
    var selectedUserId by remember { mutableStateOf<String?>(null) }
    var pendingRevealAfterPermission by remember { mutableStateOf(false) }

    // Camera pan/zoom state on vector map
    var centerLat by remember { mutableStateOf(37.7749) }
    var centerLng by remember { mutableStateOf(-122.4194) }
    var hasInitializedCenter by remember { mutableStateOf(false) }
    var mapZoom by remember { mutableFloatStateOf(1.35f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    fun fetchGps(publishIfRevealed: Boolean, forcePublish: Boolean = false) {
        scope.launch {
            isFetchingGps = true
            gpsError = null
            FlashLocationProvider.fetchCurrentLocation(context)
                .onSuccess { loc ->
                    localPreviewLocation = loc
                    centerLat = loc.latitude
                    centerLng = loc.longitude
                    panOffset = Offset.Zero
                    hasInitializedCenter = true
                    if (forcePublish || publishIfRevealed) {
                        onRevealLocation(
                            loc.latitude,
                            loc.longitude,
                            loc.cityLabel,
                            selectedMood,
                            !forcePublish && publishIfRevealed
                        )
                    }
                }
                .onFailure { err ->
                    gpsError = err.localizedMessage ?: "Unable to fetch GPS location"
                }
            isFetchingGps = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasPermission = granted
        permissionDeniedNotice = !granted
        if (granted) {
            val shouldReveal = pendingRevealAfterPermission || isRevealed
            pendingRevealAfterPermission = false
            fetchGps(publishIfRevealed = isRevealed, forcePublish = shouldReveal)
        } else {
            pendingRevealAfterPermission = false
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && localPreviewLocation == null) {
            FlashLocationProvider.fetchCurrentLocation(context)
                .onSuccess { loc ->
                    localPreviewLocation = loc
                    if (!hasInitializedCenter) {
                        centerLat = loc.latitude
                        centerLng = loc.longitude
                        hasInitializedCenter = true
                    }
                }
        }
    }

    LaunchedEffect(locations) {
        if (!hasInitializedCenter) {
            val anchor = mySharedLocation ?: friendLocations.firstOrNull()
            if (anchor != null) {
                centerLat = anchor.latitude
                centerLng = anchor.longitude
                hasInitializedCenter = true
            }
        }
    }

    val myCoords = remember(mySharedLocation, localPreviewLocation) {
        when {
            mySharedLocation != null -> mySharedLocation.latitude to mySharedLocation.longitude
            localPreviewLocation != null -> localPreviewLocation!!.latitude to localPreviewLocation!!.longitude
            else -> null
        }
    }

    val selectedPerson = remember(locations, selectedUserId) {
        locations.firstOrNull { it.userId == selectedUserId }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "mapRadar")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A1019))
    ) {
        // 1. Interactive Vector Snap Map Canvas
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        mapZoom = (mapZoom * zoom).coerceIn(0.6f, 4.5f)
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-1200f, 1200f),
                            y = (panOffset.y + pan.y).coerceIn(-1200f, 1200f)
                        )
                    }
                }
        ) {
            val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
            // ~5km span at zoom 1.0 across viewport width
            val degreesPerPx = 0.055 / (widthPx.coerceAtLeast(1f) * mapZoom)
            val cosLat = cos(centerLat * PI / 180.0).coerceAtLeast(0.25)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Deep coastal ocean + land gradient
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF132238), Color(0xFF0B121D), Color(0xFF080D14)),
                        center = Offset(w * 0.5f + panOffset.x * 0.15f, h * 0.48f + panOffset.y * 0.15f),
                        radius = maxOf(w, h) * 0.85f
                    )
                )

                // Stylized river/waterway curve moving with pan/zoom
                val gridStep = 84f * mapZoom.coerceIn(0.7f, 2.5f)
                val shiftX = ((panOffset.x % gridStep) + gridStep) % gridStep
                val shiftY = ((panOffset.y % gridStep) + gridStep) % gridStep

                // Park zones
                drawCircle(
                    color = Color(0xFF102A26).copy(alpha = 0.65f),
                    radius = 120f * mapZoom.coerceAtMost(2.2f),
                    center = Offset(w * 0.28f + panOffset.x * 0.45f, h * 0.38f + panOffset.y * 0.45f)
                )
                drawCircle(
                    color = Color(0xFF102A26).copy(alpha = 0.5f),
                    radius = 95f * mapZoom.coerceAtMost(2.2f),
                    center = Offset(w * 0.76f + panOffset.x * 0.45f, h * 0.62f + panOffset.y * 0.45f)
                )

                val riverPath = Path().apply {
                    moveTo(-w * 0.2f + panOffset.x * 0.4f, h * 0.72f + panOffset.y * 0.4f)
                    cubicTo(
                        w * 0.25f + panOffset.x * 0.4f,
                        h * 0.52f + panOffset.y * 0.4f,
                        w * 0.65f + panOffset.x * 0.4f,
                        h * 0.86f + panOffset.y * 0.4f,
                        w * 1.2f + panOffset.x * 0.4f,
                        h * 0.42f + panOffset.y * 0.4f
                    )
                }
                drawPath(
                    path = riverPath,
                    color = Color(0xFF0F2C44),
                    style = Stroke(width = 34f * mapZoom.coerceIn(0.8f, 2.0f))
                )

                // Secondary street grid
                var x = shiftX
                var colIdx = 0
                while (x < w) {
                    val isMajor = colIdx % 3 == 0
                    drawLine(
                        color = if (isMajor) Color(0xFF24344B) else Color(0xFF162131),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = if (isMajor) 2.5f else 1.2f
                    )
                    x += gridStep
                    colIdx++
                }
                var y = shiftY
                var rowIdx = 0
                while (y < h) {
                    val isMajor = rowIdx % 3 == 0
                    drawLine(
                        color = if (isMajor) Color(0xFF24344B) else Color(0xFF162131),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (isMajor) 2.5f else 1.2f
                    )
                    y += gridStep
                    rowIdx++
                }

                // Radar pulse around my anchor
                if (myCoords != null) {
                    val (myLat, myLng) = myCoords
                    val px = w / 2f + panOffset.x + ((myLng - centerLng) * cosLat / degreesPerPx).toFloat()
                    val py = h / 2f + panOffset.y - ((myLat - centerLat) / degreesPerPx).toFloat()
                    val beaconColor = if (isRevealed) SnapEmerald else SnapViolet
                    drawCircle(
                        color = beaconColor.copy(alpha = (1f - pulseProgress) * 0.35f),
                        radius = (34f + pulseProgress * 110f),
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = beaconColor.copy(alpha = 0.28f),
                        radius = 48f,
                        center = Offset(px, py),
                        style = Stroke(width = 2f)
                    )
                }
            }

            // Plot User Pins (revealed friends + self)
            val pinList = buildList {
                if (mySharedLocation != null) add(mySharedLocation)
                addAll(friendLocations)
            }

            pinList.forEachIndexed { idx, userLoc ->
                val isSelf = userLoc.userId == currentUserId
                val rawX = widthPx / 2f + panOffset.x +
                    ((userLoc.longitude - centerLng) * cosLat / degreesPerPx).toFloat()
                val rawY = heightPx / 2f + panOffset.y -
                    ((userLoc.latitude - centerLat) / degreesPerPx).toFloat()
                // Micro-offset if multiple pins share near-identical coordinates
                val spiralAngle = idx * 2.1f
                val jitterX = if (idx == 0) 0f else cos(spiralAngle) * 18f
                val jitterY = if (idx == 0) 0f else sin(spiralAngle) * 18f
                val pinHalfPx = with(LocalDensity.current) { 44.dp.toPx() }
                val finalX = (rawX + jitterX - pinHalfPx).roundToInt()
                val finalY = (rawY + jitterY - pinHalfPx).roundToInt()

                MapUserPin(
                    location = userLoc,
                    isSelf = isSelf,
                    isSelected = selectedUserId == userLoc.userId,
                    onClick = { selectedUserId = userLoc.userId },
                    modifier = Modifier
                        .offset { IntOffset(finalX, finalY) }
                        .testTag(if (isSelf) "map_pin_self" else "map_pin_${userLoc.userId}")
                )
            }

            // Local Ghost Preview Pin if hidden but local GPS known
            if (!isRevealed && localPreviewLocation != null) {
                val loc = localPreviewLocation!!
                val rawX = widthPx / 2f + panOffset.x +
                    ((loc.longitude - centerLng) * cosLat / degreesPerPx).toFloat()
                val rawY = heightPx / 2f + panOffset.y -
                    ((loc.latitude - centerLat) / degreesPerPx).toFloat()
                val halfPx = with(LocalDensity.current) { 38.dp.toPx() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset((rawX - halfPx).roundToInt(), (rawY - halfPx).roundToInt())
                        }
                        .width(76.dp)
                        .testTag("map_ghost_preview_pin"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ObsidianSurface.copy(alpha = 0.92f))
                                .border(2.dp, SnapViolet, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = stringResource(id = R.string.ghost_mode_label),
                                tint = SnapViolet,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Surface(
                            color = ObsidianSurface.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Ghost",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = SnapViolet,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Top Privacy Control & Vibe Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    1.dp,
                    if (isRevealed) SnapEmerald.copy(alpha = 0.55f) else SnapViolet.copy(alpha = 0.45f)
                ),
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isRevealed) SnapEmerald.copy(alpha = 0.18f)
                                        else SnapViolet.copy(alpha = 0.18f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isRevealed) Icons.Default.LocationOn else Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    tint = if (isRevealed) SnapEmerald else SnapViolet,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(
                                        id = if (isRevealed) R.string.location_revealed else R.string.ghost_mode_active
                                    ),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRevealed) SnapEmerald else Color.White
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isRevealed && mySharedLocation != null ->
                                            "${mySharedLocation.cityLabel} · ${mySharedLocation.moodStatus}"
                                        localPreviewLocation != null ->
                                            "GPS ready (${localPreviewLocation!!.cityLabel}) · Hidden from friends"
                                        else -> "Friends cannot see your location right now"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = ObsidianSurfaceHigh,
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = {
                                        if (hasPermission) {
                                            fetchGps(publishIfRevealed = isRevealed, forcePublish = false)
                                        } else {
                                            pendingRevealAfterPermission = false
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                    },
                                    enabled = !isFetchingGps,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("map_refresh_gps_button")
                                ) {
                                    if (isFetchingGps) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = FlashYellow,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.MyLocation,
                                            contentDescription = stringResource(id = R.string.update_my_location),
                                            tint = SnapCyan
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (isRevealed) {
                                        onHideLocation()
                                    } else if (hasPermission) {
                                        val preview = localPreviewLocation
                                        if (preview != null) {
                                            onRevealLocation(
                                                preview.latitude,
                                                preview.longitude,
                                                preview.cityLabel,
                                                selectedMood,
                                                false
                                            )
                                        } else {
                                            fetchGps(publishIfRevealed = true, forcePublish = true)
                                        }
                                    } else {
                                        pendingRevealAfterPermission = true
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                enabled = !isFetchingGps,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRevealed) ObsidianSurfaceHigh else FlashYellow,
                                    contentColor = if (isRevealed) SnapCoral else OnFlashYellow
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("map_privacy_toggle_button")
                            ) {
                                Text(
                                    text = stringResource(
                                        id = if (isRevealed) R.string.hide_my_location else R.string.reveal_my_location
                                    ),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }

                    // Vibe / Mood Selector
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(MapMoodPresets) { mood ->
                            val active = selectedMood == mood
                            FilterChip(
                                selected = active,
                                onClick = {
                                    selectedMood = mood
                                    val loc = mySharedLocation
                                    if (loc != null) {
                                        onRevealLocation(
                                            loc.latitude,
                                            loc.longitude,
                                            loc.cityLabel,
                                            mood,
                                            true
                                        )
                                    }
                                },
                                label = { Text(mood) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FlashYellow,
                                    selectedLabelColor = OnFlashYellow,
                                    containerColor = ObsidianSurfaceHigh,
                                    labelColor = Color.White
                                ),
                                modifier = Modifier.testTag("map_mood_${mood.lowercase().replace(" ", "_")}")
                            )
                        }
                    }

                    if (permissionDeniedNotice) {
                        Text(
                            text = stringResource(id = R.string.location_permission_hint),
                            style = MaterialTheme.typography.bodySmall.copy(color = SnapCoral)
                        )
                    } else if (gpsError != null) {
                        Text(
                            text = gpsError!!,
                            style = MaterialTheme.typography.bodySmall.copy(color = SnapCoral)
                        )
                    }
                }
            }
        }

        // 3. Map Controls (Compass, Zoom +/-, Recenter) on Right
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.92f),
                shape = CircleShape,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                IconButton(
                    onClick = {
                        val anchor = myCoords ?: friendLocations.firstOrNull()?.let { it.latitude to it.longitude }
                        if (anchor != null) {
                            centerLat = anchor.first
                            centerLng = anchor.second
                        }
                        panOffset = Offset.Zero
                        mapZoom = 1.45f
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("map_recenter_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Explore,
                        contentDescription = stringResource(id = R.string.map_recenter),
                        tint = FlashYellow
                    )
                }
            }

            Surface(
                color = ObsidianSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { mapZoom = (mapZoom * 1.3f).coerceAtMost(4.5f) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("map_zoom_in_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Zoom in", tint = Color.White)
                    }
                    IconButton(
                        onClick = { mapZoom = (mapZoom / 1.3f).coerceAtLeast(0.6f) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("map_zoom_out_button")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Zoom out", tint = Color.White)
                    }
                }
            }
        }

        // 4. Bottom Selected Pin Detail Card + Friends Carousel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedPerson != null) {
                SelectedPersonMapCard(
                    person = selectedPerson,
                    isSelf = selectedPerson.userId == currentUserId,
                    myCoords = myCoords,
                    onChat = { onOpenChatWithUser(selectedPerson) },
                    onStartCall = { isVideo -> onStartCallWithUser(selectedPerson, isVideo) },
                    onOpenExternalMap = {
                        val geoUri = Uri.parse(
                            "geo:${selectedPerson.latitude},${selectedPerson.longitude}?q=${selectedPerson.latitude},${selectedPerson.longitude}(${Uri.encode(selectedPerson.displayName)})"
                        )
                        val intent = Intent(Intent.ACTION_VIEW, geoUri)
                        runCatching { context.startActivity(intent) }
                    },
                    onDismiss = { selectedUserId = null },
                    modifier = Modifier.widthIn(max = 560.dp)
                )
            }

            // Bottom Friends Carousel
            Surface(
                color = ObsidianSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                if (locations.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = SnapViolet
                        )
                        Text(
                            text = stringResource(id = R.string.empty_map_friends),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.friends_on_map) + " (${locations.size})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            ),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(locations, key = { it.userId }) { userLoc ->
                                val isSelf = userLoc.userId == currentUserId
                                val isFocused = selectedUserId == userLoc.userId
                                Surface(
                                    color = if (isFocused) FlashYellow.copy(alpha = 0.16f) else ObsidianSurfaceHigh,
                                    shape = RoundedCornerShape(16.dp),
                                    border = if (isFocused) BorderStroke(1.dp, FlashYellow) else null,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            selectedUserId = userLoc.userId
                                            centerLat = userLoc.latitude
                                            centerLng = userLoc.longitude
                                            panOffset = Offset.Zero
                                            mapZoom = 1.65f
                                        }
                                        .testTag("map_carousel_${userLoc.userId}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FlashAvatar(
                                            displayName = userLoc.displayName,
                                            avatarColorIndex = userLoc.avatarColor,
                                            avatarBase64 = userLoc.avatarBase64,
                                            size = 34.dp
                                        )
                                        Column {
                                            Text(
                                                text = if (isSelf) "You" else userLoc.displayName,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelf) SnapEmerald else Color.White
                                                ),
                                                maxLines = 1
                                            )
                                            Text(
                                                text = userLoc.moodStatus.ifBlank { userLoc.cityLabel },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                maxLines = 1
                                            )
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
private fun MapUserPin(
    location: UserLocation,
    isSelf: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ringColor = when {
        isSelected -> FlashYellow
        isSelf -> SnapEmerald
        else -> SnapCyan
    }
    Column(
        modifier = modifier
            .width(88.dp)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(if (isSelected) 56.dp else 50.dp)
                .clip(CircleShape)
                .background(ObsidianBg)
                .border(2.5.dp, ringColor, CircleShape)
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            FlashAvatar(
                displayName = location.displayName,
                avatarColorIndex = location.avatarColor,
                avatarBase64 = location.avatarBase64,
                size = if (isSelected) 48.dp else 42.dp
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Surface(
            color = ObsidianBg.copy(alpha = 0.92f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, ringColor.copy(alpha = 0.7f))
        ) {
            Text(
                text = if (isSelf) "You" else location.displayName,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SelectedPersonMapCard(
    person: UserLocation,
    isSelf: Boolean,
    myCoords: Pair<Double, Double>?,
    onChat: () -> Unit,
    onStartCall: (Boolean) -> Unit,
    onOpenExternalMap: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val updatedAgo = remember(person.updatedAt, person.createdAt) {
        val ts = person.updatedAt ?: person.createdAt
        if (ts == null) "Just now"
        else DateUtils.getRelativeTimeSpanString(
            ts.toDate().time,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
    }
    val distanceLabel = remember(person.latitude, person.longitude, myCoords, isSelf) {
        if (isSelf) "Your shared spot"
        else if (myCoords != null) {
            FlashLocationProvider.formatDistanceBetween(
                myCoords.first,
                myCoords.second,
                person.latitude,
                person.longitude
            )
        } else {
            person.cityLabel
        }
    }

    Surface(
        color = ObsidianSurface.copy(alpha = 0.97f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, FlashYellow.copy(alpha = 0.4f)),
        tonalElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("selected_map_person_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlashAvatar(
                    displayName = person.displayName,
                    avatarColorIndex = person.avatarColor,
                    avatarBase64 = person.avatarBase64,
                    size = 48.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSelf) "${person.displayName} (You)" else person.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                    Text(
                        text = "@${person.username} · ${person.moodStatus} · $updatedAgo",
                        style = MaterialTheme.typography.labelSmall.copy(color = SnapCyan),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${person.cityLabel} ($distanceLabel)",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(id = R.string.close))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onChat,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlashYellow,
                        contentColor = OnFlashYellow
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("map_card_chat_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(id = R.string.chat_action))
                }
                if (!isSelf) {
                    OutlinedButton(
                        onClick = { onStartCall(false) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("map_card_voice_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = stringResource(id = R.string.voice_call), tint = SnapEmerald, modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(
                        onClick = { onStartCall(true) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("map_card_video_call_button")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = stringResource(id = R.string.video_call), tint = SnapCyan, modifier = Modifier.size(18.dp))
                    }
                }
                OutlinedButton(
                    onClick = onOpenExternalMap,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("map_card_open_maps_button")
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = "Open in Maps", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
