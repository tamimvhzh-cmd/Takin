package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ExpiryPreset
import com.example.data.LinkMode
import com.example.data.ServerSettings
import com.example.data.ServerState
import com.example.data.formatBytes
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PulsingLiveDot
import com.example.ui.components.TamimBrandAvatar
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IndigoPulse
import com.example.ui.theme.InkOnCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.SurfaceLayer2
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    serverState: ServerState,
    settings: ServerSettings,
    cacheSizeBytes: Long,
    onRefreshCache: () -> Unit,
    onClearCache: () -> Unit,
    onToggleServer: () -> Unit,
    onUpdateDefaultLinkMode: (LinkMode) -> Unit,
    onUpdatePort: (Int) -> Unit,
    onUpdateDefaultExpiry: (ExpiryPreset) -> Unit,
    onUpdateAutoStart: (Boolean) -> Unit,
    onUpdateCompactHistory: (Boolean) -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    var portInput by remember(settings.preferredPort) {
        mutableStateOf(settings.preferredPort.toString())
    }
    var portError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onRefreshCache()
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
                .widthIn(max = 780.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "সেটিংস",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "ডিফল্ট লিংক ধরন, মেয়াদ, ক্যাশ ও হিস্ট্রি এক্সপোর্ট নিয়ন্ত্রণ করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // ডিফল্ট লিংক মোড
            item {
                ObsidianCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = ElectricCyan)
                            Text("ডিফল্ট ডাউনলোড লিংক মোড", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text(
                            text = "\"ইন্টারনেট লিংক\" সিলেক্ট করা থাকলে যে কাউকে লিংক পাঠালে পৃথিবীর যেকোনো নেটওয়ার্ক থেকে ডাউনলোড করতে পারবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinkMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.defaultLinkMode == mode,
                                    onClick = { onUpdateDefaultLinkMode(mode) },
                                    label = { Text(mode.label) },
                                    leadingIcon = {
                                        Icon(
                                            if (mode == LinkMode.PUBLIC_CLOUD) Icons.Rounded.Public else Icons.Rounded.Wifi,
                                            null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // ডিফল্ট মেয়াদ ও টগল
            item {
                ObsidianCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = EmeraldLive)
                            Text("ডিফল্ট লিংকের মেয়াদ", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ExpiryPreset.entries) { preset ->
                                FilterChip(
                                    selected = settings.defaultExpiry == preset,
                                    onClick = { onUpdateDefaultExpiry(preset) },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    )
                                )
                            }
                        }

                        HorizontalDivider(color = HairlineBorder)

                        ToggleRow(
                            title = "হিস্ট্রিতে কমপ্যাক্ট ভিউ",
                            subtitle = "এক সাথে বেশি লিংক দেখার জন্য ছোট কার্ড দেখাবে",
                            checked = settings.compactHistory,
                            onCheckedChange = onUpdateCompactHistory,
                            testTag = "settings_compact_switch"
                        )
                    }
                }
            }

            // ক্যাশ ও এক্সপোর্ট
            item {
                ObsidianCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column {
                            Text("অ্যাপ ক্যাশ", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "বর্তমানে ব্যবহৃত: ${formatBytes(cacheSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = onClearCache,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_clear_cache_button")
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("অব্যবহৃত ক্যাশ পরিষ্কার করুন", color = TextPrimary)
                        }

                        HorizontalDivider(color = HairlineBorder)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = ElectricCyan)
                            Text("হিস্ট্রি এক্সপোর্ট", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExportJson,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_export_json_button")
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("JSON", color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = onExportCsv,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_export_csv_button")
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("CSV", color = TextPrimary)
                            }
                        }
                    }
                }
            }

            // ঐচ্ছিক লোকাল Wi-Fi সার্ভার
            item {
                ObsidianCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PulsingLiveDot(isLive = serverState.isRunning, size = 8.dp)
                                Text(
                                    text = "ঐচ্ছিক অফলাইন Wi-Fi সার্ভার",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                        Text(
                            text = "শুধুমাত্র ইন্টারনেট ছাড়া একই Wi-Fi তে বড় ফাইল পাঠানোর প্রয়োজন হলে এটি ব্যবহার করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (serverState.isRunning) {
                            Text(
                                text = serverState.baseUrl(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ElectricCyan
                            )
                        }
                        Button(
                            onClick = onToggleServer,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (serverState.isRunning) SurfaceLayer2 else CyanContainer,
                                contentColor = if (serverState.isRunning) RoseAlert else ElectricCyan
                            ),
                            border = if (serverState.isRunning) BorderStroke(1.dp, RoseAlert.copy(alpha = 0.4f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_server_toggle_button")
                        ) {
                            Icon(
                                if (serverState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (serverState.isRunning) "Wi-Fi সার্ভার বন্ধ করুন" else "Wi-Fi সার্ভার চালু করুন")
                        }

                        HorizontalDivider(color = HairlineBorder)

                        ToggleRow(
                            title = "অ্যাপ চালু হলে Wi-Fi সার্ভার অটো চালু",
                            subtitle = "ডিফল্টভাবে বন্ধ থাকে (ইন্টারনেট মোডের জন্য প্রয়োজন নেই)",
                            checked = settings.autoStartServer,
                            onCheckedChange = onUpdateAutoStart,
                            testTag = "settings_autostart_switch"
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Dns, contentDescription = null, tint = IndigoPulse, modifier = Modifier.size(18.dp))
                            Text("লোকাল পোর্ট", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = {
                                    portInput = it.filter(Char::isDigit).take(5)
                                    portError = null
                                },
                                singleLine = true,
                                isError = portError != null,
                                supportingText = portError?.let { msg -> { Text(msg) } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                                    .weight(1f)
                                    .testTag("settings_port_input")
                            )
                            Button(
                                onClick = {
                                    val parsed = portInput.toIntOrNull()
                                    if (parsed == null || parsed !in 1024..65535) {
                                        portError = "1024–65535"
                                    } else {
                                        onUpdatePort(parsed)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanContainer,
                                    contentColor = ElectricCyan
                                ),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("settings_port_apply_button")
                            ) {
                                Text("সেভ")
                            }
                        }
                    }
                }
            }

            // ব্র্যান্ড তথ্য
            item {
                ObsidianCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TamimBrandAvatar(size = 52.dp)
                        Column {
                            Text(
                                text = "Tamim Downloader",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "ভার্সন 1.0 · পাবলিক ইন্টারনেট ডাউনলোড লিংক অ্যাপ",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "ছবি, ভিডিও, APK ও যেকোনো ফাইল শেয়ার করুন • যেকোনো নেটওয়ার্কে চলে",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(92.dp)) }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = InkOnCyan,
                checkedTrackColor = ElectricCyan,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceLayer2
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
