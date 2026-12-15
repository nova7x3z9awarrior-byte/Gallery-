package com.example.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.local.EncryptedVaultDataSource
import com.example.data.local.EncryptedVaultImageModel
import com.example.data.local.VaultImageFetcher
import com.example.data.local.VaultSecurityManager
import com.example.data.model.VaultMediaItem
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.AppleRed
import com.example.ui.theme.BottomBarBlack
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private enum class PinMode {
    UNLOCK,
    SETUP,
    CHANGE_CURRENT,
    CHANGE_NEW,
    RECOVERY_NEW
}

@kotlin.OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun VaultScreen(
    isPinConfigured: Boolean,
    isUnlocked: Boolean,
    vaultItems: List<VaultMediaItem>,
    vaultSecurity: VaultSecurityManager,
    onUnlock: () -> Unit,
    onLockAndExit: () -> Unit,
    onUnhideItems: (List<VaultMediaItem>) -> Unit,
    onDeleteItems: (List<VaultMediaItem>) -> Unit
) {
    val context = LocalContext.current
    var selectedVaultItem by remember { mutableStateOf<VaultMediaItem?>(null) }
    var isChangePinFlow by remember { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember(vaultItems) { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmDeleteBatch by remember { mutableStateOf<List<VaultMediaItem>?>(null) }

    val vaultImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(VaultImageFetcher.Factory())
            }
            .diskCachePolicy(CachePolicy.DISABLED)
            .build()
    }

    DisposableEffect(vaultImageLoader) {
        onDispose {
            vaultImageLoader.memoryCache?.clear()
            vaultImageLoader.shutdown()
        }
    }

    BackHandler {
        when {
            isChangePinFlow -> isChangePinFlow = false
            selectedVaultItem != null -> selectedVaultItem = null
            isSelectionMode -> {
                isSelectionMode = false
                selectedIds = emptySet()
            }
            else -> onLockAndExit()
        }
    }

    if (!isUnlocked || isChangePinFlow) {
        VaultPinScreen(
            isPinConfigured = isPinConfigured,
            isChangePin = isChangePinFlow,
            vaultSecurity = vaultSecurity,
            onUnlocked = {
                isChangePinFlow = false
                onUnlock()
            },
            onBack = {
                if (isChangePinFlow) {
                    isChangePinFlow = false
                } else {
                    onLockAndExit()
                }
            }
        )
        return
    }

    selectedVaultItem?.let { viewing ->
        VaultDetailViewer(
            item = viewing,
            vaultImageLoader = vaultImageLoader,
            onBack = { selectedVaultItem = null },
            onUnhide = {
                selectedVaultItem = null
                onUnhideItems(listOf(viewing))
            },
            onDelete = {
                confirmDeleteBatch = listOf(viewing)
            }
        )
    } ?: Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isSelectionMode) {
                        isSelectionMode = false
                        selectedIds = emptySet()
                    } else {
                        onLockAndExit()
                    }
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isSelectionMode) "${selectedIds.size} Selected" else "Private Vault",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "${vaultItems.size} encrypted items",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (vaultItems.isNotEmpty()) {
                IconButton(
                    onClick = {
                        if (isSelectionMode) {
                            selectedIds = if (selectedIds.size == vaultItems.size) {
                                emptySet()
                            } else {
                                vaultItems.map { it.id }.toSet()
                            }
                        } else {
                            isSelectionMode = true
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckBox,
                        contentDescription = if (isSelectionMode) "Select All" else "Select items",
                        tint = if (isSelectionMode) AppleBlue else TextPrimary
                    )
                }
            }
            IconButton(
                onClick = { isChangePinFlow = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("vault_change_pin_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = "Change Vault PIN",
                    tint = TextPrimary
                )
            }
            IconButton(onClick = onLockAndExit, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Lock Vault",
                    tint = AppleBlue
                )
            }
        }

        if (vaultItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.LockOpen,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Private Vault is empty", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Use More → Hide on any photo or video to encrypt & hide it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(vaultItems, key = { it.id }) { item ->
                    val isSelected = selectedIds.contains(item.id)
                    val model = remember(item.filePath, item.isEncrypted, item.isVideo, item.mimeType) {
                        EncryptedVaultImageModel(
                            file = File(item.filePath),
                            isEncrypted = item.isEncrypted,
                            isVideo = item.isVideo,
                            mimeType = item.mimeType
                        )
                    }
                    val req = remember(model) {
                        ImageRequest.Builder(context)
                            .data(model)
                            .size(360)
                            .diskCachePolicy(CachePolicy.DISABLED)
                            .crossfade(false)
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(TactileCard)
                            .combinedClickable(
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    } else {
                                        selectedVaultItem = item
                                    }
                                },
                                onLongClick = {
                                    isSelectionMode = true
                                    selectedIds = selectedIds + item.id
                                }
                            )
                    ) {
                        AsyncImage(
                            model = req,
                            imageLoader = vaultImageLoader,
                            contentDescription = item.originalDisplayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (item.isVideo) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(5.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = FormatUtils.formatDuration(item.durationMillis),
                                    color = TextPrimary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        if (isSelectionMode) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) AppleBlue else Color.Black.copy(alpha = 0.45f))
                                    .border(1.5.dp, if (isSelected) AppleBlue else TextPrimary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isSelectionMode) {
                val chosen = vaultItems.filter { selectedIds.contains(it.id) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BottomBarBlack)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (chosen.isNotEmpty()) {
                                isSelectionMode = false
                                selectedIds = emptySet()
                                onUnhideItems(chosen)
                            }
                        },
                        enabled = chosen.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Unhide (${chosen.size})")
                    }
                    Button(
                        onClick = { if (chosen.isNotEmpty()) confirmDeleteBatch = chosen },
                        enabled = chosen.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AppleRed),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Delete (${chosen.size})")
                    }
                }
            }
        }
    }

    confirmDeleteBatch?.let { targets ->
        AlertDialog(
            onDismissRequest = { confirmDeleteBatch = null },
            containerColor = TactileCard,
            title = { Text("Delete from Private Vault?", color = TextPrimary) },
            text = {
                Text(
                    "Permanently delete ${targets.size} encrypted item(s)? This cannot be undone.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteBatch = null
                    selectedVaultItem = null
                    isSelectionMode = false
                    selectedIds = emptySet()
                    onDeleteItems(targets)
                }) {
                    Text("Delete", color = AppleRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteBatch = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VaultDetailViewer(
    item: VaultMediaItem,
    vaultImageLoader: ImageLoader,
    onBack: () -> Unit,
    onUnhide: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(item.filePath) { File(item.filePath) }
    val fileUri = remember(file) { Uri.fromFile(file) }
    var isBuffering by remember(item.id) { mutableStateOf(item.isVideo) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Text(
                text = item.originalDisplayName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (item.isVideo) {
                val player = remember(file, item.isEncrypted) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build()
                    ExoPlayer.Builder(context).build().apply {
                        setAudioAttributes(attrs, true)
                        if (item.isEncrypted) {
                            val mediaSource = ProgressiveMediaSource.Factory(
                                EncryptedVaultDataSource.Factory(file)
                            ).createMediaSource(ExoMediaItem.fromUri(fileUri))
                            setMediaSource(mediaSource)
                        } else {
                            setMediaItem(ExoMediaItem.fromUri(fileUri))
                        }
                        repeatMode = Player.REPEAT_MODE_ONE
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(player) {
                    val listener = object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            isBuffering = playbackState == Player.STATE_BUFFERING
                        }
                    }
                    player.addListener(listener)
                    onDispose {
                        player.removeListener(listener)
                        player.release()
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = true
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            this.player = player
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                if (isBuffering) {
                    CircularProgressIndicator(color = AppleBlue)
                }
            } else {
                val model = remember(file, item.isEncrypted, item.mimeType) {
                    EncryptedVaultImageModel(
                        file = file,
                        isEncrypted = item.isEncrypted,
                        isVideo = false,
                        mimeType = item.mimeType
                    )
                }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(model)
                        .size(2048)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .build(),
                    imageLoader = vaultImageLoader,
                    contentDescription = item.originalDisplayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BottomBarBlack)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = onUnhide,
                colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Unhide")
            }
            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(containerColor = AppleRed),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete")
            }
        }
    }
}

@Composable
private fun VaultPinScreen(
    isPinConfigured: Boolean,
    isChangePin: Boolean,
    vaultSecurity: VaultSecurityManager,
    onUnlocked: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lockoutUntilMillis by vaultSecurity.lockoutUntilMillis.collectAsStateWithLifecycle(initialValue = 0L)
    val biometricEnabled by vaultSecurity.isBiometricEnabled.collectAsStateWithLifecycle(initialValue = true)

    var pinMode by remember(isPinConfigured, isChangePin) {
        mutableStateOf(
            when {
                isChangePin -> PinMode.CHANGE_CURRENT
                !isPinConfigured -> PinMode.SETUP
                else -> PinMode.UNLOCK
            }
        )
    }
    var pinInput by remember { mutableStateOf("") }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var verifiedCurrentPin by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember { mutableLongStateOf(0L) }

    // Keep persistent lockout countdown live even if user leaves & re-opens Vault
    LaunchedEffect(lockoutUntilMillis) {
        while (true) {
            val remainingMs = lockoutUntilMillis - System.currentTimeMillis()
            if (remainingMs > 0L) {
                lockoutSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                delay(500L)
            } else {
                lockoutSeconds = 0L
                break
            }
        }
    }

    val keyguardManager = remember(context) {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }
    val canDeviceRecovery = remember(keyguardManager) {
        keyguardManager?.isDeviceSecure == true
    }

    var recoveryForReset by remember { mutableStateOf(false) }

    @Suppress("DEPRECATION")
    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (recoveryForReset) {
                recoveryForReset = false
                firstSetupPin = null
                pinInput = ""
                errorMessage = null
                pinMode = PinMode.RECOVERY_NEW
            } else {
                onUnlocked()
            }
        } else {
            recoveryForReset = false
        }
    }

    fun launchBiometricOrDeviceAuth(forPinReset: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !forPinReset) {
            val canBiometric = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = context.getSystemService(BiometricManager::class.java)
                bm?.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                ) == BiometricManager.BIOMETRIC_SUCCESS
            } else {
                context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_FINGERPRINT)
            }
            if (canBiometric) {
                val builder = BiometricPrompt.Builder(context)
                    .setTitle("Unlock Private Vault")
                    .setSubtitle("Verify your identity to access hidden media")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    @Suppress("DEPRECATION")
                    builder.setNegativeButton("Use PIN", ContextCompat.getMainExecutor(context)) { _, _ -> }
                }
                val prompt = builder.build()
                prompt.authenticate(
                    CancellationSignal(),
                    ContextCompat.getMainExecutor(context),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            onUnlocked()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                            if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                                errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                            ) {
                                errorMessage = errString?.toString()
                            }
                        }
                    }
                )
                return
            }
        }

        @Suppress("DEPRECATION")
        val credentialIntent = keyguardManager?.createConfirmDeviceCredentialIntent(
            if (forPinReset) "Reset Vault PIN" else "Unlock Private Vault",
            if (forPinReset) "Confirm your device screen lock to set a new Vault PIN"
            else "Verify your device lock screen to unlock Vault"
        )
        if (credentialIntent != null) {
            recoveryForReset = forPinReset
            deviceCredentialLauncher.launch(credentialIntent)
        } else {
            errorMessage = "Set a device screen lock in Android Settings to use this option"
        }
    }

    val promptTitle = when (pinMode) {
        PinMode.SETUP -> if (firstSetupPin == null) "Create 4-Digit Vault PIN" else "Confirm Your Vault PIN"
        PinMode.UNLOCK -> "Enter Vault PIN"
        PinMode.CHANGE_CURRENT -> "Enter Current PIN"
        PinMode.CHANGE_NEW -> if (firstSetupPin == null) "Enter New 4-Digit PIN" else "Confirm New Vault PIN"
        PinMode.RECOVERY_NEW -> if (firstSetupPin == null) "Set New 4-Digit PIN" else "Confirm New Vault PIN"
    }

    fun onDigit(digit: Char) {
        val blockedByLockout = lockoutSeconds > 0L && (pinMode == PinMode.UNLOCK || pinMode == PinMode.CHANGE_CURRENT)
        if (blockedByLockout || pinInput.length >= 4) return
        val next = pinInput + digit
        pinInput = next
        errorMessage = null

        if (next.length == 4) {
            scope.launch {
                when (pinMode) {
                    PinMode.SETUP -> {
                        val first = firstSetupPin
                        if (first == null) {
                            firstSetupPin = next
                            pinInput = ""
                        } else if (first == next) {
                            vaultSecurity.setupPin(next)
                            pinInput = ""
                            onUnlocked()
                        } else {
                            firstSetupPin = null
                            pinInput = ""
                            errorMessage = "PINs did not match. Try again."
                        }
                    }

                    PinMode.UNLOCK -> {
                        when (val res = vaultSecurity.verifyPin(next)) {
                            VaultSecurityManager.PinVerifyResult.Success -> {
                                pinInput = ""
                                onUnlocked()
                            }
                            is VaultSecurityManager.PinVerifyResult.Invalid -> {
                                pinInput = ""
                                errorMessage = "Incorrect PIN (${res.remainingAttempts} tries left)"
                            }
                            is VaultSecurityManager.PinVerifyResult.LockedOut -> {
                                pinInput = ""
                                lockoutSeconds = res.remainingSeconds
                                errorMessage = "Too many attempts. Wait ${res.remainingSeconds}s"
                            }
                        }
                    }

                    PinMode.CHANGE_CURRENT -> {
                        when (val res = vaultSecurity.verifyPin(next)) {
                            VaultSecurityManager.PinVerifyResult.Success -> {
                                verifiedCurrentPin = next
                                firstSetupPin = null
                                pinInput = ""
                                pinMode = PinMode.CHANGE_NEW
                            }
                            is VaultSecurityManager.PinVerifyResult.Invalid -> {
                                pinInput = ""
                                errorMessage = "Incorrect PIN (${res.remainingAttempts} tries left)"
                            }
                            is VaultSecurityManager.PinVerifyResult.LockedOut -> {
                                pinInput = ""
                                lockoutSeconds = res.remainingSeconds
                                errorMessage = "Too many attempts. Wait ${res.remainingSeconds}s"
                            }
                        }
                    }

                    PinMode.CHANGE_NEW -> {
                        val first = firstSetupPin
                        if (first == null) {
                            firstSetupPin = next
                            pinInput = ""
                        } else if (first == next) {
                            val old = verifiedCurrentPin ?: ""
                            vaultSecurity.changePin(old, next)
                            pinInput = ""
                            onUnlocked()
                        } else {
                            firstSetupPin = null
                            pinInput = ""
                            errorMessage = "PINs did not match. Try again."
                        }
                    }

                    PinMode.RECOVERY_NEW -> {
                        val first = firstSetupPin
                        if (first == null) {
                            firstSetupPin = next
                            pinInput = ""
                        } else if (first == next) {
                            vaultSecurity.resetPinAfterDeviceAuth(next)
                            pinInput = ""
                            onUnlocked()
                        } else {
                            firstSetupPin = null
                            pinInput = ""
                            errorMessage = "PINs did not match. Try again."
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.5f))

        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = AppleBlue,
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(promptTitle, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Spacer(modifier = Modifier.height(22.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(4) { idx ->
                val filled = idx < pinInput.length
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (filled) AppleBlue else Color.Transparent)
                        .border(1.5.dp, if (filled) AppleBlue else TextSecondary, CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = when {
                lockoutSeconds > 0L && (pinMode == PinMode.UNLOCK || pinMode == PinMode.CHANGE_CURRENT) ->
                    "Locked for ${lockoutSeconds}s"
                errorMessage != null -> errorMessage!!
                else -> " "
            },
            color = AppleRed,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.weight(0.45f))

        val rows = listOf(
            listOf('1', '2', '3'),
            listOf('4', '5', '6'),
            listOf('7', '8', '9')
        )
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { digit ->
                        PinKeyButton(
                            label = digit.toString(),
                            onClick = { onDigit(digit) }
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pinMode == PinMode.UNLOCK && biometricEnabled && (canDeviceRecovery || Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .clickable { launchBiometricOrDeviceAuth(forPinReset = false) }
                            .testTag("vault_biometric_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fingerprint,
                            contentDescription = "Unlock with Biometrics",
                            tint = AppleBlue,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(70.dp))
                }
                PinKeyButton(label = "0", onClick = { onDigit('0') })
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (pinInput.isNotEmpty()) {
                                pinInput = pinInput.dropLast(1)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Backspace,
                        contentDescription = "Backspace",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (pinMode == PinMode.UNLOCK && canDeviceRecovery) {
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = { launchBiometricOrDeviceAuth(forPinReset = true) }) {
                Text("Forgot PIN? Verify device lock", color = AppleBlue, fontSize = 13.sp)
            }
        }

        Spacer(modifier = Modifier.weight(0.6f))
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(70.dp)
            .clip(CircleShape)
            .background(TactileCard)
            .clickable(onClick = onClick)
            .testTag("pin_key_$label"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
