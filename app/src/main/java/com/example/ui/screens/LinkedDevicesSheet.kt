package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LinkedDevice
import com.example.data.model.ScannedQrLink
import com.example.data.repository.LinkedDeviceRepository
import com.example.ui.components.ConfigureEdgeToEdgeDialogWindow
import com.example.ui.components.safeNavigationBarsPadding
import com.example.ui.components.safeStatusBarsPadding
import com.example.ui.theme.LocalUChatColors
import com.example.viewmodel.UChatViewModel
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val QR_TAG = "UChatQrScanner"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkedDevicesSheet(
    viewModel: UChatViewModel,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LinkedDevicesBody(
            viewModel = viewModel,
            topPadding = 4.dp,
            showHeader = true
        )
    }
}

@Composable
fun LinkedDevicesBody(
    viewModel: UChatViewModel,
    topPadding: androidx.compose.ui.unit.Dp = 4.dp,
    showHeader: Boolean = false
) {
    val context = LocalContext.current
    val devices by viewModel.linkedDevicesState.collectAsStateWithLifecycle()
    val loading by viewModel.linkedDevicesLoading.collectAsStateWithLifecycle()
    val historySync by viewModel.historySyncState.collectAsStateWithLifecycle()

    var showQrScanner by remember { mutableStateOf(false) }
    var showManualCodeDialog by remember { mutableStateOf(false) }
    var pendingScannedQr by remember { mutableStateOf<ScannedQrLink?>(null) }
    var approving by remember { mutableStateOf(false) }
    var approvalError by remember { mutableStateOf<String?>(null) }
    var confirmRevokeAll by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showQrScanner = true
        } else {
            viewModel.showStatus("Camera permission denied — you can still link with the 8-character code")
            showManualCodeDialog = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshLinkedDevices()
    }

    val webDevices = remember(devices) { devices.filter { it.deviceType == "web" } }

    LazyColumn(
        modifier = if (showHeader) {
            Modifier.fillMaxSize().safeNavigationBarsPadding()
        } else {
            Modifier.fillMaxSize().navigationBarsPadding()
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topPadding, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top bar (only shown inside ModalBottomSheet)
        if (showHeader) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Linked Devices",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { viewModel.refreshLinkedDevices() },
                        modifier = Modifier.testTag("linked_devices_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh linked devices")
                    }
                }
            }
        }

        // Hero Banner (WhatsApp Web style)
            item {
                val primary = MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.22f),
                                    Color(0xFF0B2416)
                                )
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .border(1.dp, primary.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = primary.copy(alpha = 0.18f),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.PhoneAndroid,
                                        contentDescription = null,
                                        tint = primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(22.dp)
                            )
                            Surface(
                                shape = CircleShape,
                                color = primary.copy(alpha = 0.18f),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.Computer,
                                        contentDescription = null,
                                        tint = primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Use UChat on Web & Desktop",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Open web-uchat.pages.dev on your computer and scan the QR code or enter the 8-character pairing code.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    showQrScanner = true
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("linked_devices_scan_qr_button")
                        ) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Link a Device (Scan QR)", fontWeight = FontWeight.Bold)
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                approvalError = null
                                showManualCodeDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("linked_devices_enter_code_button")
                        ) {
                            Icon(Icons.Filled.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Link with Pairing Code Instead")
                        }
                    }
                }
            }

            // Security assurance chip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Phone sends recent local chat history automatically on link, then deletes temporary chunks immediately after your browser saves them.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live Phone -> Web History Sync Progress Banner
            if (historySync.inProgress || !historySync.statusText.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                RoundedCornerShape(14.dp)
                            )
                            .testTag("linked_devices_sync_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Sync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = historySync.statusText.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            if (historySync.inProgress) {
                                if (historySync.totalBatches > 0) {
                                    LinearProgressIndicator(
                                        progress = {
                                            (historySync.sentBatches.toFloat() / historySync.totalBatches.toFloat()).coerceIn(0f, 1f)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }

            // Active sessions section header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ACTIVE DEVICES (${devices.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (webDevices.size >= 2) {
                        TextButton(
                            onClick = { confirmRevokeAll = true },
                            modifier = Modifier.testTag("linked_devices_logout_all_button")
                        ) {
                            Text("Log out all web", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (loading && devices.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else if (devices.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No linked web devices yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Run the updated supabase_schema.sql in Supabase SQL Editor, open UChat Web, and scan its QR code to connect.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(devices, key = { it.id }) { device ->
                    LinkedDeviceRow(
                        device = device,
                        syncing = historySync.inProgress && historySync.deviceName == device.deviceName,
                        onSyncHistory = { viewModel.syncHistoryToDevice(device) },
                        onRevoke = { viewModel.revokeLinkedDevice(device) }
                    )
            }
        }
    }

    // Live CameraX QR Scanner Dialog
    if (showQrScanner) {
        QrScannerDialog(
            onQrDetected = { scanned ->
                showQrScanner = false
                approvalError = null
                pendingScannedQr = scanned
            },
            onSwitchToManualCode = {
                showQrScanner = false
                approvalError = null
                showManualCodeDialog = true
            },
            onDismiss = { showQrScanner = false }
        )
    }

    // Explicit User Confirmation Dialog after scanning QR
    pendingScannedQr?.let { scanned ->
        AlertDialog(
            onDismissRequest = { if (!approving) pendingScannedQr = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            icon = {
                Icon(
                    Icons.Filled.Computer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Link this browser?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${scanned.deviceName} (${scanned.platform}) is requesting access to your UChat account.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Only approve this if you opened UChat Web yourself. You can log out this browser anytime from Linked Devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (approvalError != null) {
                        Text(
                            text = approvalError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        approving = true
                        approvalError = null
                        viewModel.approveQrLink(scanned.code, scanned.deviceName) { res ->
                            approving = false
                            res.onSuccess {
                                pendingScannedQr = null
                            }.onFailure { err ->
                                approvalError = err.message ?: "Could not link browser"
                            }
                        }
                    },
                    enabled = !approving,
                    modifier = Modifier.testTag("confirm_link_device_button")
                ) {
                    Text(if (approving) "Linking..." else "Link Device")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingScannedQr = null },
                    enabled = !approving
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Manual 8-Character Pairing Code Dialog
    if (showManualCodeDialog) {
        var rawCode by remember { mutableStateOf("") }
        var deviceLabel by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!approving) showManualCodeDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Enter Pairing Code") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Type the 8-character code displayed below the QR code on UChat Web (e.g. ABCD-2345).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = rawCode,
                        onValueChange = { input ->
                            val clean = input.uppercase().filter { it.isLetterOrDigit() || it == '-' }.take(64)
                            rawCode = clean
                        },
                        label = { Text("Pairing code") },
                        placeholder = { Text("XXXX-XXXX") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_pairing_code_input")
                    )
                    OutlinedTextField(
                        value = deviceLabel,
                        onValueChange = { deviceLabel = it.take(48) },
                        label = { Text("Browser label (optional)") },
                        placeholder = { Text("Work Laptop") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (approvalError != null) {
                        Text(
                            text = approvalError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        approving = true
                        approvalError = null
                        viewModel.approveQrLink(
                            code = rawCode,
                            customDeviceName = deviceLabel.trim().ifBlank { null }
                        ) { res ->
                            approving = false
                            res.onSuccess {
                                showManualCodeDialog = false
                            }.onFailure { err ->
                                approvalError = err.message ?: "Invalid or expired code"
                            }
                        }
                    },
                    enabled = !approving && rawCode.replace("-", "").length >= 8,
                    modifier = Modifier.testTag("manual_pairing_submit_button")
                ) {
                    Text(if (approving) "Linking..." else "Link")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showManualCodeDialog = false },
                    enabled = !approving
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Confirm Revoke All Web Devices
    if (confirmRevokeAll) {
        AlertDialog(
            onDismissRequest = { confirmRevokeAll = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Log out all web browsers?") },
            text = {
                Text("This will immediately disconnect all ${webDevices.size} linked web sessions. Your phone stays signed in.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRevokeAll = false
                        viewModel.revokeAllWebDevices()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Log Out All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevokeAll = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LinkedDeviceRow(
    device: LinkedDevice,
    syncing: Boolean,
    onSyncHistory: () -> Unit,
    onRevoke: () -> Unit
) {
    val isWeb = device.deviceType.equals("web", ignoreCase = true)
    val lastActiveText = remember(device.lastActiveAt) {
        val ms = device.lastActiveAt?.epochMillis ?: return@remember "Active recently"
        val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        "Last active ${fmt.format(Date(ms))}"
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LocalUChatColors.current.divider, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isWeb) Icons.Filled.Computer else Icons.Filled.PhoneAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = device.deviceName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (device.isCurrent) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "This device",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${device.platform} • $lastActiveText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!device.isCurrent && isWeb) {
                IconButton(
                    onClick = onSyncHistory,
                    enabled = !syncing,
                    modifier = Modifier.testTag("sync_device_${device.id}")
                ) {
                    Icon(
                        Icons.Filled.Sync,
                        contentDescription = "Sync local chat history to ${device.deviceName}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (!device.isCurrent) {
                IconButton(
                    onClick = onRevoke,
                    modifier = Modifier.testTag("revoke_device_${device.id}")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Log out ${device.deviceName}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun QrScannerDialog(
    onQrDetected: (ScannedQrLink) -> Unit,
    onSwitchToManualCode: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val primaryColor = MaterialTheme.colorScheme.primary

    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var invalidHint by remember { mutableStateOf<String?>(null) }
    val detectedOnce = remember { AtomicBoolean(false) }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { boundProvider?.unbindAll() }
            boundCamera = null
            boundProvider = null
            analyzerExecutor.shutdown()
        }
    }

    val scanTransition = rememberInfiniteTransition(label = "qr_laser")
    val laserProgress by scanTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qr_laser_pos"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ConfigureEdgeToEdgeDialogWindow(dimAmount = 0f, forceLightSystemBarIcons = false)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Live CameraX Preview + ZXing QR Analyzer
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener({
                        try {
                            val cameraProvider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val reader = MultiFormatReader().apply {
                                setHints(
                                    mapOf(
                                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                                        DecodeHintType.TRY_HARDER to true
                                    )
                                )
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                            analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                                decodeQrFromImageProxy(imageProxy, reader)?.let { rawText ->
                                    val parsed = LinkedDeviceRepository.parseScannedQr(rawText)
                                    if (parsed != null) {
                                        if (detectedOnce.compareAndSet(false, true)) {
                                            previewView.post { onQrDetected(parsed) }
                                        }
                                    } else {
                                        previewView.post {
                                            invalidHint = "Not a UChat Web QR code — scan the QR shown on UChat Web"
                                        }
                                    }
                                }
                            }
                            cameraProvider.unbindAll()
                            boundProvider = cameraProvider
                            boundCamera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        } catch (e: Exception) {
                            Log.w(QR_TAG, "Unable to start QR camera: ${e.message}")
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )

            // Scrim & Animated Reticle Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameSize = size.minDimension * 0.68f
                val left = (size.width - frameSize) / 2f
                val top = (size.height - frameSize) / 2f
                val cornerLen = 34.dp.toPx()
                val strokeW = 4.dp.toPx()

                // Dark scrim around reticle
                val scrim = Color.Black.copy(alpha = 0.58f)
                drawRect(scrim, Offset.Zero, Size(size.width, top))
                drawRect(scrim, Offset(0f, top + frameSize), Size(size.width, size.height - top - frameSize))
                drawRect(scrim, Offset(0f, top), Size(left, frameSize))
                drawRect(scrim, Offset(left + frameSize, top), Size(size.width - left - frameSize, frameSize))

                // Subtle frame border
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.25f),
                    topLeft = Offset(left, top),
                    size = Size(frameSize, frameSize),
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Four emerald corners
                val r = left + frameSize
                val b = top + frameSize
                // Top-left
                drawLine(primaryColor, Offset(left, top + cornerLen), Offset(left, top), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Round)
                // Top-right
                drawLine(primaryColor, Offset(r - cornerLen, top), Offset(r, top), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(r, top), Offset(r, top + cornerLen), strokeW, StrokeCap.Round)
                // Bottom-left
                drawLine(primaryColor, Offset(left, b - cornerLen), Offset(left, b), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(left, b), Offset(left + cornerLen, b), strokeW, StrokeCap.Round)
                // Bottom-right
                drawLine(primaryColor, Offset(r - cornerLen, b), Offset(r, b), strokeW, StrokeCap.Round)
                drawLine(primaryColor, Offset(r, b), Offset(r, b - cornerLen), strokeW, StrokeCap.Round)

                // Animated emerald scan line
                val laserY = top + 14.dp.toPx() + (frameSize - 28.dp.toPx()) * laserProgress
                drawLine(
                    color = primaryColor.copy(alpha = 0.85f),
                    start = Offset(left + 12.dp.toPx(), laserY),
                    end = Offset(r - 12.dp.toPx(), laserY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Top controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeStatusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("qr_scanner_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close scanner", tint = Color.White)
                }
                Text(
                    text = "Scan UChat Web QR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                IconButton(
                    onClick = {
                        torchEnabled = !torchEnabled
                        boundCamera?.cameraControl?.enableTorch(torchEnabled)
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("qr_scanner_torch_button")
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = "Toggle flashlight",
                        tint = if (torchEnabled) primaryColor else Color.White
                    )
                }
            }

            // Bottom instructions & manual fallback
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .safeNavigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = invalidHint ?: "Point your camera at the QR code on UChat Web",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (invalidHint != null) MaterialTheme.colorScheme.error else Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                OutlinedButton(
                    onClick = onSwitchToManualCode,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.testTag("qr_scanner_manual_code_button")
                ) {
                    Icon(Icons.Filled.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Enter Pairing Code Manually", fontFamily = FontFamily.SansSerif)
                }
            }
        }
    }
}

private fun decodeQrFromImageProxy(
    imageProxy: ImageProxy,
    reader: MultiFormatReader
): String? {
    return try {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride

        // Copy contiguous Y luminance plane if rowStride has padding
        val yBytes = if (rowStride == width) {
            data
        } else {
            ByteArray(width * height).also { out ->
                for (row in 0 until height) {
                    val srcOffset = row * rowStride
                    if (srcOffset + width <= data.size) {
                        System.arraycopy(data, srcOffset, out, row * width, width)
                    }
                }
            }
        }
        val source = PlanarYUVLuminanceSource(
            yBytes,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap)?.text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
        imageProxy.close()
    }
}
