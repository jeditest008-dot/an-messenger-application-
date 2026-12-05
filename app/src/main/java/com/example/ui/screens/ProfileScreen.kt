package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.GoogleAuthManager
import com.example.data.model.UserProfile
import com.example.ui.components.FlashAvatar
import com.example.ui.components.ProfileBannerArt
import com.example.ui.components.ProfileBannerPreset
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.FlashYellow
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.OnFlashYellow
import com.example.ui.theme.SnapCoral
import com.example.ui.theme.SnapCyan
import com.example.util.ImageCodec
import kotlinx.coroutines.launch

@Composable
fun ProfileSheet(
    profile: UserProfile?,
    onSaveProfile: (
        username: String,
        displayName: String,
        realName: String,
        avatarColor: Long,
        avatarBase64: String?,
        bannerKey: String,
        bannerBase64: String?,
    ) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var username by remember(profile?.username) { mutableStateOf(profile?.username ?: "") }
    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var realName by remember(profile?.realName) { mutableStateOf(profile?.realName ?: "") }
    var avatarColor by remember(profile?.avatarColor) { mutableLongStateOf(profile?.avatarColor ?: 0L) }
    var avatarBase64 by remember(profile?.avatarBase64) {
        mutableStateOf(profile?.avatarBase64?.takeIf { it.isNotBlank() })
    }
    var bannerKey by remember(profile?.bannerKey) {
        mutableStateOf(profile?.bannerKey?.ifBlank { "midnight_flash" } ?: "midnight_flash")
    }
    var bannerBase64 by remember(profile?.bannerBase64) {
        mutableStateOf(profile?.bannerBase64?.takeIf { it.isNotBlank() })
    }
    var isUploadingPhoto by remember { mutableStateOf(false) }
    var isUploadingBanner by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    val isUsernameValid = username.matches(Regex("^[a-z0-9_]{3,30}$"))

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isUploadingPhoto = true
                photoError = null
                scope.launch {
                    ImageCodec.encodeAvatarUriToBase64(context, uri)
                        .onSuccess { encoded ->
                            avatarBase64 = encoded
                            isUploadingPhoto = false
                        }
                        .onFailure { err ->
                            isUploadingPhoto = false
                            photoError = err.localizedMessage ?: "Failed to load profile photo"
                        }
                }
            }
        }
    )

    val bannerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isUploadingBanner = true
                photoError = null
                scope.launch {
                    ImageCodec.encodeBannerUriToBase64(context, uri)
                        .onSuccess { encoded ->
                            bannerBase64 = encoded
                            bannerKey = "custom"
                            isUploadingBanner = false
                        }
                        .onFailure { err ->
                            isUploadingBanner = false
                            photoError = err.localizedMessage ?: "Failed to load banner photo"
                        }
                }
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = stringResource(id = R.string.my_profile),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                Surface(
                    color = ObsidianSurfaceHigh,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, FlashYellow.copy(alpha = 0.4f)),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = FlashYellow, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${profile?.snapScore ?: 0L}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = FlashYellow,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Banner + Overlapping Avatar Card
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .border(1.dp, ObsidianOutline, RoundedCornerShape(26.dp))
                    ) {
                        ProfileBannerArt(
                            bannerKey = bannerKey,
                            bannerBase64 = bannerBase64,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = !isUploadingBanner) {
                                        bannerPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("banner_hero_edit_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isUploadingBanner) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = FlashYellow,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Image,
                                            contentDescription = stringResource(id = R.string.banner_from_picture),
                                            tint = FlashYellow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(id = R.string.banner_from_picture),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Overlapping Avatar
                    Box(
                        contentAlignment = Alignment.BottomEnd,
                        modifier = Modifier
                            .offset(y = (-44).dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isUploadingPhoto) {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("profile_avatar_picker")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(98.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(4.dp)
                        ) {
                            FlashAvatar(
                                displayName = displayName.ifBlank { profile?.displayName ?: "F" },
                                avatarColorIndex = avatarColor,
                                avatarBase64 = avatarBase64,
                                size = 90.dp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(FlashYellow)
                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isUploadingPhoto) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = OnFlashYellow,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = stringResource(id = R.string.change_photo),
                                    tint = OnFlashYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Pull up below overlapping avatar
            Column(
                modifier = Modifier.offset(y = (-34).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = displayName.ifBlank { profile?.displayName ?: "FlashUser" },
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (realName.isNotBlank()) {
                        Text(
                            text = realName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                    Text(
                        text = "@${username.ifBlank { profile?.username ?: "flashuser" }}",
                        style = MaterialTheme.typography.titleMedium.copy(color = SnapCyan)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isUploadingPhoto,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("profile_change_photo_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(id = R.string.change_photo))
                    }
                    if (!avatarBase64.isNullOrBlank()) {
                        TextButton(
                            onClick = { avatarBase64 = null },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("profile_remove_photo_button")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = SnapCoral,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(id = R.string.remove_photo),
                                color = SnapCoral
                            )
                        }
                    }
                }

                if (photoError != null) {
                    Text(
                        text = photoError!!,
                        style = MaterialTheme.typography.bodySmall.copy(color = SnapCoral)
                    )
                }

                // Banner Studio Customization Card
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Palette, contentDescription = null, tint = FlashYellow, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(id = R.string.profile_banner_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (bannerKey == "custom") {
                                    TextButton(
                                        onClick = {
                                            bannerKey = "midnight_flash"
                                            bannerBase64 = null
                                        },
                                        modifier = Modifier.testTag("banner_reset_button")
                                    ) {
                                        Text(stringResource(id = R.string.reset_banner), color = SnapCyan)
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        bannerPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isUploadingBanner,
                                    modifier = Modifier.testTag("banner_pick_photo_button")
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, tint = FlashYellow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(id = R.string.banner_from_picture), color = FlashYellow)
                                }
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(ProfileBannerPreset.entries, key = { it.key }) { preset ->
                                val selected = bannerKey == preset.key
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            bannerKey = preset.key
                                            bannerBase64 = null
                                        }
                                        .testTag("banner_preset_${preset.key}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 92.dp, height = 54.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) FlashYellow else ObsidianOutline,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        ProfileBannerArt(
                                            bannerKey = preset.key,
                                            bannerBase64 = null,
                                            showBottomScrim = false,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            if (selected) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(4.dp)
                                                        .size(18.dp)
                                                        .clip(CircleShape)
                                                        .background(FlashYellow),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = OnFlashYellow,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (selected) FlashYellow else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // FlashScore Highlight Card
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = FlashYellow)
                            Text(
                                text = stringResource(id = R.string.snap_score_label),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "${profile?.snapScore ?: 0L}",
                            style = MaterialTheme.typography.headlineSmall.copy(color = FlashYellow)
                        )
                    }
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { raw ->
                        username = raw.lowercase()
                            .filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }
                            .take(30)
                    },
                    label = { Text(stringResource(id = R.string.username_label)) },
                    prefix = { Text("@") },
                    isError = username.isNotEmpty() && !isUsernameValid,
                    supportingText = { Text(stringResource(id = R.string.username_helper)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_username_input")
                )

                OutlinedTextField(
                    value = realName,
                    onValueChange = { if (it.length <= 60) realName = it },
                    label = { Text(stringResource(id = R.string.real_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_real_name_input")
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 50) displayName = it },
                    label = { Text(stringResource(id = R.string.display_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_display_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AvatarPalette.forEachIndexed { index, color ->
                        val selected = avatarColor.toInt() == index
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (selected) Modifier.border(3.dp, Color.White, CircleShape) else Modifier
                                )
                                .clickable { avatarColor = index.toLong() }
                                .testTag("avatar_color_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = OnFlashYellow)
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onSaveProfile(
                            username,
                            displayName,
                            realName,
                            avatarColor,
                            avatarBase64,
                            bannerKey,
                            bannerBase64
                        )
                    },
                    enabled = isUsernameValid && displayName.isNotBlank() && !isUploadingPhoto && !isUploadingBanner,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlashYellow,
                        contentColor = OnFlashYellow
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_save_button")
                ) {
                    Text(
                        text = stringResource(id = R.string.save_profile),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = {
                        GoogleAuthManager.signOut(credentialManager, scope)
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = SnapCoral)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.sign_out),
                        style = MaterialTheme.typography.labelLarge.copy(color = SnapCoral)
                    )
                }
            }
        }
    }
}
