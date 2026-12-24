package com.example.ui.sheets

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.cloud.CloudUploadProgress
import com.example.data.ActivityEventEntity
import com.example.data.ExpiryPreset
import com.example.data.FileCategory
import com.example.data.LinkMode
import com.example.data.PendingSelection
import com.example.data.SharedLinkEntity
import com.example.data.computeStatus
import com.example.data.formatBytes
import com.example.data.formatCountdown
import com.example.data.formatRelativeTime
import com.example.data.formatTimestamp
import com.example.ui.components.CategoryBadgeBox
import com.example.ui.components.DrawableAppIcon
import com.example.ui.components.LinkOriginBadge
import com.example.ui.components.MonospaceUrlStrip
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberExpire
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IndigoPulse
import com.example.ui.theme.InkOnCyan
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.SurfaceLayer1
import com.example.ui.theme.SurfaceLayer2
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerateLinkSheet(
    items: List<PendingSelection>,
    defaultLinkMode: LinkMode,
    defaultExpiry: ExpiryPreset,
    isGenerating: Boolean,
    uploadProgress: CloudUploadProgress?,
    uploadError: String?,
    onDismiss: () -> Unit,
    onConfirmGenerate: (
        customTitle: String?,
        linkMode: LinkMode,
        expiry: ExpiryPreset,
        maxDownloads: Int?,
        cacheCopy: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleText by remember(items) {
        mutableStateOf(if (items.size == 1) items.first().displayName else "")
    }
    var selectedMode by remember(defaultLinkMode) { mutableStateOf(defaultLinkMode) }
    var selectedExpiry by remember(defaultExpiry) { mutableStateOf(defaultExpiry) }
    val totalSize = items.sumOf { it.sizeBytes }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceLayer1
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (items.size == 1) "ডাউনলোড লিংক তৈরি" else "${items.size}টি ফাইলের লিংক",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = formatBytes(totalSize),
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
            }

            // ফাইল প্রিভিউ
            if (items.size == 1) {
                val single = items.first()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceLayer2,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when {
                            single.category == FileCategory.PHOTO && single.sourceUri != null -> {
                                AsyncImage(
                                    model = single.sourceUri,
                                    contentDescription = single.originalFileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            single.appIcon != null -> {
                                DrawableAppIcon(single.appIcon, single.displayName, size = 52.dp)
                            }
                            else -> {
                                CategoryBadgeBox(single.category, size = 52.dp)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = single.originalFileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${single.category.label} · ${formatBytes(single.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    enabled = !isGenerating,
                    label = { Text("লিংকের নাম (ঐচ্ছিক)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedContainerColor = SurfaceLayer2,
                        unfocusedContainerColor = SurfaceLayer2,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_title_input")
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceLayer2,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 130.dp)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (item.appIcon != null) {
                                    DrawableAppIcon(item.appIcon, item.displayName, size = 34.dp)
                                } else {
                                    CategoryBadgeBox(item.category, size = 34.dp)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatBytes(item.sizeBytes), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // লিংকের ধরন (পাবলিক ইন্টারনেট ডিফল্ট)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("লিংকের ধরন", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinkMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            enabled = !isGenerating,
                            onClick = { selectedMode = mode },
                            leadingIcon = {
                                Icon(
                                    if (mode == LinkMode.PUBLIC_CLOUD) Icons.Rounded.Public else Icons.Rounded.Wifi,
                                    null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }
                Text(
                    text = if (selectedMode == LinkMode.PUBLIC_CLOUD) {
                        "যেকোনো নেটওয়ার্ক (মোবাইল ডেটা বা Wi-Fi) থেকে যে কেউ লিংকে ক্লিক করে ডাউনলোড দিতে পারবে।"
                    } else {
                        "শুধুমাত্র একই Wi-Fi বা হটস্পটে থাকা ডিভাইসের জন্য (অফলাইন মোড)।"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            // মেয়াদ নির্বাচন
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("লিংকের মেয়াদ", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ExpiryPreset.entries) { preset ->
                        FilterChip(
                            selected = selectedExpiry == preset,
                            enabled = !isGenerating,
                            onClick = { selectedExpiry = preset },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }
            }

            // লাইভ আপলোড প্রগ্রেস বার
            AnimatedVisibility(visible = isGenerating && uploadProgress != null) {
                val p = uploadProgress
                if (p != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CyanContainer,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "আপলোড হচ্ছে (${p.itemIndex}/${p.totalItems}): ${p.providerLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(p.fraction * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { p.fraction },
                                color = ElectricCyan,
                                trackColor = SurfaceLayer1,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Text(
                                text = "${formatBytes(p.bytesUploaded)} / ${formatBytes(p.totalBytes)} · ${p.fileName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // এরর বার্তা
            AnimatedVisibility(visible = uploadError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoseContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uploadError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseAlert,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    onConfirmGenerate(
                        titleText.takeIf { it.isNotBlank() },
                        selectedMode,
                        selectedExpiry,
                        null,
                        true
                    )
                },
                enabled = !isGenerating,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = InkOnCyan
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_link_confirm_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = InkOnCyan,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (selectedMode == LinkMode.PUBLIC_CLOUD) "ক্লাউডে আপলোড হচ্ছে..." else "লিংক তৈরি হচ্ছে..."
                    )
                } else {
                    Icon(
                        if (selectedMode == LinkMode.PUBLIC_CLOUD) Icons.Rounded.CloudUpload else Icons.Rounded.Wifi,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selectedMode == LinkMode.PUBLIC_CLOUD) {
                            "আপলোড করে পাবলিক লিংক নিন"
                        } else {
                            "Wi-Fi লিংক তৈরি করুন"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkReadySheet(
    links: List<SharedLinkEntity>,
    urlProvider: (SharedLinkEntity) -> String,
    onDismiss: () -> Unit,
    onCopy: (SharedLinkEntity) -> Unit,
    onShare: (SharedLinkEntity) -> Unit,
    onOpenBrowser: (SharedLinkEntity) -> Unit,
    onShowQr: (SharedLinkEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceLayer1
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(26.dp))
                Text(
                    text = if (links.size == 1) "ডাউনলোড লিংক প্রস্তুত!" else "${links.size}টি লিংক প্রস্তুত!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
            }

            if (links.size == 1) {
                val link = links.first()
                val url = urlProvider(link)
                var qrBitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(url) {
                    qrBitmap = QrCodeGenerator.generate(url, 420)
                }

                LinkOriginBadge(isCloudLink = link.isCloudLink, providerLabel = link.hostProvider)

                qrBitmap?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        modifier = Modifier.size(180.dp)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "QR কোড",
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text(
                    text = link.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                MonospaceUrlStrip(url = url)

                Text(
                    text = if (link.isCloudLink) {
                        "এই লিংকটি কপি করে যে কাউকে পাঠান—মোবাইল ডেটা বা Wi-Fi যেকোনো জায়গা থেকে ডাউনলোড করা যাবে!"
                    } else {
                        "একই Wi-Fi বা হটস্পটে থাকা যে কেউ এই লিংকে ক্লিক করে ডাউনলোড করতে পারবে।"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onCopy(link) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = InkOnCyan),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ready_copy_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("লিংক কপি")
                    }
                    OutlinedButton(
                        onClick = { onShare(link) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ready_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("শেয়ার", color = TextPrimary)
                    }
                }

                OutlinedButton(
                    onClick = { onOpenBrowser(link) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ready_open_browser_button")
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ব্রাউজারে ডাউনলোড টেস্ট করুন", color = ElectricCyan)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(links, key = { it.id }) { link ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SurfaceLayer2,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(link.displayTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                LinkOriginBadge(isCloudLink = link.isCloudLink, providerLabel = link.hostProvider)
                                MonospaceUrlStrip(url = urlProvider(link))
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    IconButton(onClick = { onCopy(link) }) {
                                        Icon(Icons.Rounded.ContentCopy, stringResource(R.string.cd_copy_link), tint = ElectricCyan)
                                    }
                                    IconButton(onClick = { onShowQr(link) }) {
                                        Icon(Icons.Rounded.QrCode2, stringResource(R.string.cd_qr_code), tint = TextPrimary)
                                    }
                                    IconButton(onClick = { onShare(link) }) {
                                        Icon(Icons.Rounded.Share, stringResource(R.string.cd_share_link), tint = TextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = InkOnCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ঠিক আছে")
                }
            }
        }
    }
}

@Composable
fun QrCodeDialog(
    link: SharedLinkEntity,
    url: String,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    var qrBitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        qrBitmap = QrCodeGenerator.generate(url, 512)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceLayer1,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("স্ক্যান করে ডাউনলোড", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), tint = TextSecondary)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = qrBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "QR কোড",
                            modifier = Modifier
                                .size(204.dp)
                                .padding(4.dp)
                        )
                    } else {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }

                Text(
                    text = link.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                LinkOriginBadge(isCloudLink = link.isCloudLink, providerLabel = link.hostProvider)
                MonospaceUrlStrip(url = url)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCopy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = InkOnCyan),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("কপি")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("শেয়ার", color = TextPrimary)
                    }
                }
                TextButton(onClick = onOpenBrowser) {
                    Icon(Icons.Rounded.OpenInBrowser, null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ব্রাউজারে খুলুন", color = ElectricCyan)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkDetailSheet(
    link: SharedLinkEntity,
    events: List<ActivityEventEntity>,
    url: String,
    nowTick: Long,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShowQr: () -> Unit,
    onOpenBrowser: () -> Unit,
    onTogglePin: () -> Unit,
    onTogglePause: () -> Unit,
    onSetExpiry: (ExpiryPreset) -> Unit,
    onExpireNow: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val status = link.computeStatus(nowTick)
    var showRenameDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceLayer1
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryBadgeBox(link.fileCategory(), size = 50.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = link.displayTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = link.originalFileName,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "নাম বদলান", tint = ElectricCyan)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(status = status)
                    LinkOriginBadge(isCloudLink = link.isCloudLink, providerLabel = link.hostProvider)
                }
            }

            item {
                Text(
                    text = "${formatBytes(link.sizeBytes)} · ${formatCountdown(link.expiresAt, nowTick)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            item { MonospaceUrlStrip(url = url) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCopy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = InkOnCyan),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("কপি")
                    }
                    OutlinedButton(
                        onClick = onShowQr,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.QrCode2, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("QR", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = onShare,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("শেয়ার", color = TextPrimary)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenBrowser,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.OpenInBrowser, null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ডাউনলোড", color = TextPrimary, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onTogglePin,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (link.isPinned) ElectricCyan else HairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PushPin, null, tint = if (link.isPinned) ElectricCyan else TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (link.isPinned) "পিন করা" else "পিন", color = TextPrimary, maxLines = 1)
                    }
                    if (!link.isCloudLink) {
                        OutlinedButton(
                            onClick = onTogglePause,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (link.isPaused) Icons.Rounded.PlayCircleOutline else Icons.Rounded.PauseCircleOutline,
                                null, tint = IndigoPulse, modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (link.isPaused) "চালু" else "পজ", color = TextPrimary, maxLines = 1)
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceLayer2,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("ওপেন / ডাউনলোড", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("${link.downloadCount} বার", style = MaterialTheme.typography.titleSmall, color = EmeraldLive)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("তৈরির সময়", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text(formatTimestamp(link.createdAt), style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        link.lastDownloadedAt?.let { last ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("শেষ ডাউনলোড", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text(formatRelativeTime(last, nowTick), style = MaterialTheme.typography.bodySmall, color = EmeraldLive)
                            }
                        }
                    }
                }
            }

            if (!link.isCloudLink) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Schedule, null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Text("মেয়াদ পরিবর্তন", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ExpiryPreset.entries) { preset ->
                                FilterChip(selected = false, onClick = { onSetExpiry(preset) }, label = { Text(preset.label) })
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = onExpireNow,
                                    label = { Text("মেয়াদ শেষ", color = AmberExpire) },
                                    leadingIcon = { Icon(Icons.Rounded.AutoDelete, null, tint = AmberExpire, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }
            }

            item { HorizontalDivider(color = HairlineBorder) }

            item {
                Text(
                    text = "লিংক অ্যাক্টিভিটি (${events.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricCyan
                )
            }
            if (events.isEmpty()) {
                item {
                    Text(
                        text = "এই লিংকের কোনো অ্যাক্টিভিটি এখনো নেই।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            } else {
                items(events, key = { it.id }) { event ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(event.type().label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = TextPrimary)
                            Text(event.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(formatRelativeTime(event.timestamp, nowTick), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = RoseAlert, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("হিস্ট্রি থেকে মুছে ফেলুন", color = RoseAlert)
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (showRenameDialog) {
        var newName by remember { mutableStateOf(link.displayTitle) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = SurfaceLayer2,
            title = { Text("লিংকের নাম পরিবর্তন", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { onRename(newName); showRenameDialog = false }) {
                    Text("সেভ", color = ElectricCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("বাতিল", color = TextSecondary)
                }
            }
        )
    }
}
