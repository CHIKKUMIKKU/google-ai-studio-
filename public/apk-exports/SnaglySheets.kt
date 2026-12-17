package com.example.fastdownloader

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class QrShareTarget(
    val title: String,
    val uriStr: String
)

data class PendingDownloadRequest(
    val streamUrl: String,
    val height: Int,
    val title: String?,
    val agent: String,
    val referer: String,
    val knownSize: Long,
    val audioUrl: String?,
    val mediaList: String,
    val defaultPrivate: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadSaveLocationSheet(
    request: PendingDownloadRequest,
    accentColor: Color,
    activeContainer: Color,
    onDismiss: () -> Unit,
    onConfirmDownload: (isPrivate: Boolean, selectedFolder: String?) -> Unit
) {
    val context = LocalContext.current
    var saveToPrivate by remember(request) { mutableStateOf(request.defaultPrivate) }
    var selectedFolder by remember(request) { mutableStateOf<String?>(null) }
    var folderRefreshTick by remember { mutableIntStateOf(0) }
    var creatingNewFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val availableFolders = remember(saveToPrivate, folderRefreshTick) {
        VaultStorageManager.getFolders(context, isPrivate = saveToPrivate)
    }

    // FIX: Smooth ease-out slide-up / ease-in slide-down bottom sheet with Back & swipe reverse animation and Remove Animations support
    SnaglyAnimatedBottomSheetDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Save Location & Folder",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = request.title?.takeIf { it.isNotBlank() } ?: "Choose where to save this video",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 1. Storage Destination: Normal vs Private
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. Storage Destination",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (!saveToPrivate) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (!saveToPrivate) BorderStroke(1.5.dp, accentColor) else null,
                        modifier = Modifier
                            .weight(1f)
                            .snaglyClickable {
                                if (saveToPrivate) {
                                    saveToPrivate = false
                                    selectedFolder = null
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = if (!saveToPrivate) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Normal",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (!saveToPrivate) accentColor else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Browser storage",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val privatePurple = Color(0xFF8B5CF6)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (saveToPrivate) privatePurple.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (saveToPrivate) BorderStroke(1.5.dp, privatePurple) else null,
                        modifier = Modifier
                            .weight(1f)
                            .snaglyClickable {
                                if (!saveToPrivate) {
                                    saveToPrivate = true
                                    selectedFolder = null
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (saveToPrivate) Color(0xFFA78BFA) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Private",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (saveToPrivate) Color(0xFFA78BFA) else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Hidden behind PIN",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 2. Folder Picker + Inline Create New Folder
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "2. Folder",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.snaglyClickable {
                            creatingNewFolder = !creatingNewFolder
                            newFolderName = ""
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.CreateNewFolder, null, tint = accentColor, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Create New Folder",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                        }
                    }
                }

                if (creatingNewFolder) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            singleLine = true,
                            placeholder = { Text("Folder name (e.g. Movies)", fontSize = 14.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val created = VaultStorageManager.createFolder(context, newFolderName, isPrivate = saveToPrivate)
                                if (created != null) {
                                    selectedFolder = created
                                    folderRefreshTick++
                                    creatingNewFolder = false
                                    newFolderName = ""
                                    toast(context, "Folder \"$created\" created")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text("Create", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val folderOptions = listOf<String?>(null) + availableFolders
                    folderOptions.forEach { folder ->
                        val isSelected = selectedFolder == folder
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isSelected) BorderStroke(1.2.dp, accentColor) else null,
                            modifier = Modifier.snaglyClickable { selectedFolder = folder }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    if (isSelected) Icons.Default.Check else Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = folder ?: if (saveToPrivate) "Private Root" else "Default Downloads",
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onConfirmDownload(saveToPrivate, selectedFolder) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (saveToPrivate) Color(0xFF7C3AED) else accentColor,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                val destSummary = buildString {
                    append(if (saveToPrivate) "Save to Private" else "Save Video")
                    if (!selectedFolder.isNullOrBlank()) {
                        append(" · ")
                        append(selectedFolder)
                    }
                }
                Text(destSummary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrShareBottomSheet(
    target: QrShareTarget,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context.findFragmentActivity() ?: (context as? Activity)
    val clipboard = LocalClipboardManager.current
    val shareState by ShareService.progressState.collectAsState()

    // Full screen brightness while QR sheet is visible, restore on close
    DisposableEffect(target.uriStr) {
        val window = activity?.window
        val prevBrightness = window?.attributes?.screenBrightness ?: -1f
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = 1f
            window.attributes = lp
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val (rawName, rawSize) = VaultStorageManager.querySourceMeta(context, target.uriStr)
        val fileName = if (rawName.isNotBlank()) rawName else "${target.title}.mp4"
        val mime = VaultStorageManager.mimeTypeForName(fileName)
        ShareService.startSharing(context, target.uriStr, fileName, mime, rawSize)

        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = prevBrightness
                window.attributes = lp
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val current = ShareService.progressState.value
            if (current == null || current.activeClients == 0) {
                ShareService.stopIfRunning(context)
            }
        }
    }

    val shareUrl = shareState?.shareUrl.orEmpty()
    val qrBitmap by produceState<Bitmap?>(initialValue = null, key1 = shareUrl) {
        if (shareUrl.isNotBlank()) {
            value = withContext(Dispatchers.Default) {
                runCatching { QrShareUtils.generateQrBitmap(shareUrl, 768) }.getOrNull()
            }
        }
    }

    // FIX: Smooth ease-out slide-up / ease-in slide-down QR share bottom sheet with Back & swipe reverse animation
    SnaglyAnimatedBottomSheetDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) { dismissAnimated ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.QrCode2, null, tint = accentColor, modifier = Modifier.size(22.dp))
                Text("Share to Phone", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }

            val sizeTxt = formatHumanBytes(shareState?.totalBytes)
            Text(
                text = listOfNotNull(target.title, sizeTxt.takeIf { it.isNotEmpty() }).joinToString(" · "),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (shareState?.lanAvailable == false) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Wifi, null, tint = accentColor, modifier = Modifier.size(28.dp))
                        Text(
                            text = "Connect both phones to the same Wi-Fi or turn on your Hotspot.",
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Wi-Fi Settings", fontSize = 13.sp)
                            }
                            Button(
                                onClick = {
                                    val (rawName, rawSize) = VaultStorageManager.querySourceMeta(context, target.uriStr)
                                    val mime = VaultStorageManager.mimeTypeForName(rawName)
                                    ShareService.startSharing(context, target.uriStr, rawName, mime, rawSize)
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Retry", fontSize = 13.sp)
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.size(230.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = "Share QR Code",
                                modifier = Modifier.size(206.dp)
                            )
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }

                val pct = shareState?.progressPct ?: 0
                val statusLabel = when {
                    shareState?.completed == true -> "Done · 100% sent"
                    (shareState?.activeClients ?: 0) > 0 || (shareState?.hasStarted == true && pct > 0) ->
                        "Friend is downloading… $pct%"
                    else -> "Waiting for friend to scan…"
                }
                Text(
                    text = statusLabel,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (shareState?.completed == true) Color(0xFF10B981) else accentColor
                )

                if ((shareState?.hasStarted == true) && pct in 1..100) {
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                if (shareUrl.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                clipboard.setText(AnnotatedString(shareUrl))
                                toast(context, "Link copied")
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = shareUrl,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ContentCopy, "Copy link", tint = accentColor, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Text(
                    text = "No app needed on friend's phone. If it fails to connect, router AP isolation may be on—try Hotspot.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            OutlinedButton(
                onClick = {
                    ShareService.stopIfRunning(context)
                    dismissAnimated()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Stop Sharing & Close", fontSize = 14.sp)
            }
        }
    }
}
