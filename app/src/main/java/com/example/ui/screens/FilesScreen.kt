package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InstalledAppInfo
import com.example.data.formatBytes
import com.example.ui.components.DrawableAppIcon
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPulse
import com.example.ui.theme.InkOnCyan
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SurfaceLayer1
import com.example.ui.theme.SurfaceLayer2
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletMedia

@Composable
fun FilesScreen(
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    appSearchQuery: String,
    includeSystemApps: Boolean,
    onLoadApps: () -> Unit,
    onRefreshApps: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    onPickPhotos: () -> Unit,
    onPickVideos: () -> Unit,
    onPickVisualAny: () -> Unit,
    onPickDocuments: () -> Unit,
    onPickApkFiles: () -> Unit,
    onShareSelectedApps: (List<InstalledAppInfo>) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedPackages = remember { mutableStateListOf<String>() }

    LaunchedEffect(Unit) {
        onLoadApps()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "সবকিছু সিলেক্ট ও শেয়ার",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "ছবি, ভিডিও, APK ফাইল, ডকুমেন্ট বা ফোনে ইনস্টল থাকা যেকোনো অ্যাপ বেছে নিয়ে পাবলিক ডাউনলোড লিংক তৈরি করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PickerActionRow(
                        title = "ছবি ও গ্যালারি",
                        subtitle = "ফুল কোয়ালিটি এক বা একাধিক ছবি সিলেক্ট করুন",
                        icon = Icons.Rounded.Image,
                        accent = ElectricCyan,
                        container = CyanContainer,
                        onClick = onPickPhotos,
                        modifier = Modifier.testTag("files_pick_photos")
                    )
                    PickerActionRow(
                        title = "ভিডিও ও ক্লিপ",
                        subtitle = "কম্প্রেস ছাড়াই আসল ভিডিও আপলোড করুন",
                        icon = Icons.Rounded.VideoLibrary,
                        accent = VioletMedia,
                        container = VioletContainer,
                        onClick = onPickVideos,
                        modifier = Modifier.testTag("files_pick_videos")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompactPickerCard(
                            title = "ছবি + ভিডিও",
                            icon = Icons.Rounded.PhotoLibrary,
                            accent = ElectricCyan,
                            container = CyanContainer,
                            onClick = onPickVisualAny,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("files_pick_mixed_media")
                        )
                        CompactPickerCard(
                            title = "APK ফাইল",
                            icon = Icons.Rounded.Android,
                            accent = EmeraldLive,
                            container = EmeraldContainer,
                            onClick = onPickApkFiles,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("files_pick_apk")
                        )
                    }
                    PickerActionRow(
                        title = "যেকোনো ফাইল বা ডকুমেন্ট",
                        subtitle = "PDF, ZIP, MP3, DOCX ও অন্যান্য সব ফাইল",
                        icon = Icons.Rounded.Description,
                        accent = IndigoPulse,
                        container = IndigoContainer,
                        onClick = onPickDocuments,
                        modifier = Modifier.testTag("files_pick_documents")
                    )
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                SectionHeaderRow(
                    title = "ইনস্টল থাকা অ্যাপ (${installedApps.size})",
                    trailing = {
                        IconButton(
                            onClick = onRefreshApps,
                            modifier = Modifier.testTag("files_refresh_apps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "রিফ্রেশ",
                                tint = ElectricCyan
                            )
                        }
                    }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = appSearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("অ্যাপের নাম দিয়ে খুঁজুন...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (appSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = HairlineBorder,
                            focusedContainerColor = SurfaceLayer1,
                            unfocusedContainerColor = SurfaceLayer1,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("files_apps_search_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !includeSystemApps,
                            onClick = { onToggleSystemApps(false) },
                            label = { Text("ইউজার অ্যাপ") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            )
                        )
                        FilterChip(
                            selected = includeSystemApps,
                            onClick = { onToggleSystemApps(true) },
                            label = { Text("সিস্টেমসহ সব") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }
            }

            if (isLoadingApps) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = ElectricCyan)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "ইনস্টল থাকা অ্যাপ খোঁজা হচ্ছে...",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else if (installedApps.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Android,
                        title = "কোনো অ্যাপ পাওয়া যায়নি",
                        subtitle = "সার্চ লেখা মুছে দিন অথবা \"সিস্টেমসহ সব\" টগল করুন।"
                    )
                }
            } else {
                items(installedApps, key = { it.packageName }) { app ->
                    val isSelected = selectedPackages.contains(app.packageName)
                    InstalledAppRow(
                        app = app,
                        isSelected = isSelected,
                        onToggleSelect = {
                            if (isSelected) selectedPackages.remove(app.packageName)
                            else selectedPackages.add(app.packageName)
                        },
                        onQuickShare = { onShareSelectedApps(listOf(app)) }
                    )
                }
            }

            item { Spacer(Modifier.height(120.dp)) }
        }

        AnimatedVisibility(
            visible = selectedPackages.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 92.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp),
                shape = RoundedCornerShape(20.dp),
                color = SurfaceLayer2,
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${selectedPackages.size}টি সিলেক্ট",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { selectedPackages.clear() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "বাদ দিন", tint = TextSecondary)
                        }
                    }
                    Button(
                        onClick = {
                            val chosen = installedApps.filter { selectedPackages.contains(it.packageName) }
                            selectedPackages.clear()
                            onShareSelectedApps(chosen)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = InkOnCyan
                        ),
                        modifier = Modifier.testTag("files_batch_generate_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("লিংক তৈরি করুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceLayer1,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CompactPickerCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceLayer1,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InstalledAppRow(
    app: InstalledAppInfo,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onQuickShare: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggleSelect),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) CyanContainer.copy(alpha = 0.55f) else SurfaceLayer1,
        border = BorderStroke(
            1.dp,
            if (isSelected) ElectricCyan.copy(alpha = 0.6f) else HairlineBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DrawableAppIcon(
                drawable = app.icon,
                contentDescription = app.appName,
                size = 44.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "v${app.versionName} · ${formatBytes(app.apkSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onQuickShare) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = "${app.appName} এর লিংক তৈরি করুন",
                    tint = ElectricCyan
                )
            }
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (isSelected) "সিলেক্ট করা" else "সিলেক্ট করুন",
                tint = if (isSelected) ElectricCyan else TextMuted,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
