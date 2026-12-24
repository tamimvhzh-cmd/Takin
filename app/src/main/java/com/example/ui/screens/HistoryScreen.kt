package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivityEventEntity
import com.example.data.ActivityEventType
import com.example.data.HistoryFilter
import com.example.data.HistoryStats
import com.example.data.LinkStatus
import com.example.data.SharedLinkEntity
import com.example.data.SortOption
import com.example.data.computeStatus
import com.example.data.dayGroupLabel
import com.example.data.formatBytes
import com.example.data.formatCountdown
import com.example.data.formatRelativeTime
import com.example.ui.components.CategoryBadgeBox
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LinkOriginBadge
import com.example.ui.components.MiniKpiTile
import com.example.ui.components.MonospaceUrlStrip
import com.example.ui.components.ObsidianCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberExpire
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPulse
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.SurfaceLayer1
import com.example.ui.theme.SurfaceLayer2
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HistoryScreen(
    stats: HistoryStats,
    filteredLinks: List<SharedLinkEntity>,
    events: List<ActivityEventEntity>,
    query: String,
    activeFilter: HistoryFilter,
    activeSort: SortOption,
    compactView: Boolean,
    nowTick: Long,
    urlProvider: (SharedLinkEntity) -> String,
    onQueryChange: (String) -> Unit,
    onFilterChange: (HistoryFilter) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleCompact: () -> Unit,
    onPurgeExpired: () -> Unit,
    onClearTimeline: () -> Unit,
    onTogglePin: (SharedLinkEntity) -> Unit,
    onTogglePause: (SharedLinkEntity) -> Unit,
    onExtend24h: (SharedLinkEntity) -> Unit,
    onExpireNow: (SharedLinkEntity) -> Unit,
    onCopyLink: (SharedLinkEntity) -> Unit,
    onShareLink: (SharedLinkEntity) -> Unit,
    onShowQr: (SharedLinkEntity) -> Unit,
    onOpenBrowser: (SharedLinkEntity) -> Unit,
    onDeleteLink: (SharedLinkEntity) -> Unit,
    onOpenDetail: (SharedLinkEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var modeIndex by remember { mutableIntStateOf(0) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "হিস্ট্রি স্টুডিও",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${stats.totalLinks}টি লিংক · ${stats.cloudLinks}টি ইন্টারনেট · ${stats.pinnedCount}টি পিন করা",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (modeIndex == 0) {
                            IconButton(
                                onClick = onToggleCompact,
                                modifier = Modifier.testTag("history_compact_toggle")
                            ) {
                                Icon(
                                    imageVector = if (compactView) Icons.Rounded.ViewAgenda else Icons.Rounded.ViewStream,
                                    contentDescription = "ভিউ পরিবর্তন",
                                    tint = TextSecondary
                                )
                            }
                            IconButton(
                                onClick = onPurgeExpired,
                                modifier = Modifier.testTag("history_purge_expired_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoDelete,
                                    contentDescription = "মেয়াদোত্তীর্ণ লিংক মুছুন",
                                    tint = AmberExpire
                                )
                            }
                        } else if (events.isNotEmpty()) {
                            TextButton(
                                onClick = onClearTimeline,
                                modifier = Modifier.testTag("history_clear_timeline_button")
                            ) {
                                Text("পরিষ্কার করুন", color = RoseAlert)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniKpiTile("মোট", stats.totalLinks.toString(), ElectricCyan, Modifier.weight(1f))
                    MiniKpiTile("ক্লাউড", stats.cloudLinks.toString(), EmeraldLive, Modifier.weight(1f))
                    MiniKpiTile("ডাউনলোড", stats.totalDownloads.toString(), IndigoPulse, Modifier.weight(1f))
                    MiniKpiTile("সাইজ", formatBytes(stats.totalBytesServed), AmberExpire, Modifier.weight(1f))
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = modeIndex == 0,
                        onClick = { modeIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = CyanContainer,
                            activeContentColor = ElectricCyan,
                            inactiveContainerColor = SurfaceLayer1,
                            inactiveContentColor = TextSecondary,
                            activeBorderColor = ElectricCyan.copy(alpha = 0.5f),
                            inactiveBorderColor = HairlineBorder
                        ),
                        icon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("history_tab_links")
                    ) {
                        Text("লিংক (${filteredLinks.size})")
                    }
                    SegmentedButton(
                        selected = modeIndex == 1,
                        onClick = { modeIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = CyanContainer,
                            activeContentColor = ElectricCyan,
                            inactiveContainerColor = SurfaceLayer1,
                            inactiveContentColor = TextSecondary,
                            activeBorderColor = ElectricCyan.copy(alpha = 0.5f),
                            inactiveBorderColor = HairlineBorder
                        ),
                        icon = { Icon(Icons.Rounded.Timeline, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("history_tab_timeline")
                    ) {
                        Text("টাইমলাইন (${events.size})")
                    }
                }
            }

            AnimatedContent(
                targetState = modeIndex,
                label = "history_mode_switch",
                modifier = Modifier.weight(1f)
            ) { currentMode ->
                if (currentMode == 0) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                placeholder = { Text("নাম, ফাইল বা লিংক খুঁজুন...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = { onQueryChange("") }) {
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
                                    .weight(1f)
                                    .testTag("history_search_input")
                            )

                            Box {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = SurfaceLayer1,
                                    border = BorderStroke(1.dp, HairlineBorder)
                                ) {
                                    IconButton(
                                        onClick = { sortMenuOpen = true },
                                        modifier = Modifier.testTag("history_sort_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Sort,
                                            contentDescription = "সর্ট করুন",
                                            tint = ElectricCyan
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = sortMenuOpen,
                                    onDismissRequest = { sortMenuOpen = false },
                                    containerColor = SurfaceLayer2
                                ) {
                                    SortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label,
                                                    color = if (option == activeSort) ElectricCyan else TextPrimary,
                                                    fontWeight = if (option == activeSort) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                sortMenuOpen = false
                                                onSortChange(option)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(HistoryFilter.entries) { chip ->
                                FilterChip(
                                    selected = chip == activeFilter,
                                    onClick = { onFilterChange(chip) },
                                    label = { Text(chip.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SurfaceLayer1,
                                        labelColor = TextSecondary,
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = chip == activeFilter,
                                        borderColor = HairlineBorder,
                                        selectedBorderColor = ElectricCyan.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier.testTag("history_filter_${chip.name.lowercase()}")
                                )
                            }
                        }

                        if (filteredLinks.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Rounded.History,
                                title = "এই ফিল্টারে কোনো লিংক নেই",
                                subtitle = if (query.isNotEmpty() || activeFilter != HistoryFilter.ALL) {
                                    "সার্চ লেখা মুছে দিন অথবা \"সব\" চিপে ক্লিক করুন।"
                                } else {
                                    "আপনার তৈরি করা প্রতিটি পাবলিক ডাউনলোড লিংক, QR কোড, পিন ও মেয়াদের তথ্য এখানে সাজানো থাকবে।"
                                },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(if (compactView) 8.dp else 12.dp)
                            ) {
                                items(filteredLinks, key = { it.id }) { link ->
                                    HistoryLinkItem(
                                        link = link,
                                        url = urlProvider(link),
                                        compact = compactView,
                                        nowTick = nowTick,
                                        onTogglePin = { onTogglePin(link) },
                                        onTogglePause = { onTogglePause(link) },
                                        onExtend24h = { onExtend24h(link) },
                                        onExpireNow = { onExpireNow(link) },
                                        onCopy = { onCopyLink(link) },
                                        onShare = { onShareLink(link) },
                                        onQr = { onShowQr(link) },
                                        onOpenBrowser = { onOpenBrowser(link) },
                                        onDelete = { onDeleteLink(link) },
                                        onOpenDetail = { onOpenDetail(link) }
                                    )
                                }
                                item { Spacer(Modifier.height(92.dp)) }
                            }
                        }
                    }
                } else {
                    ActivityTimelineView(
                        events = events,
                        nowTick = nowTick,
                        onOpenLinkById = { linkId ->
                            filteredLinks.firstOrNull { it.id == linkId }?.let(onOpenDetail)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryLinkItem(
    link: SharedLinkEntity,
    url: String,
    compact: Boolean,
    nowTick: Long,
    onTogglePin: () -> Unit,
    onTogglePause: () -> Unit,
    onExtend24h: () -> Unit,
    onExpireNow: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onQr: () -> Unit,
    onOpenBrowser: () -> Unit,
    onDelete: () -> Unit,
    onOpenDetail: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val status = link.computeStatus(nowTick)

    ObsidianCard(
        borderColor = if (link.isPinned) ElectricCyan.copy(alpha = 0.45f) else HairlineBorder,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDetail)
            .testTag("history_item_${link.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategoryBadgeBox(category = link.fileCategory(), size = if (compact) 38.dp else 44.dp)

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (link.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "পিন করা",
                                tint = ElectricCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = link.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${link.originalFileName} · ${formatBytes(link.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.cd_pin_link),
                        tint = if (link.isPinned) ElectricCyan else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = TextSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = SurfaceLayer2
                    ) {
                        DropdownMenuItem(
                            text = { Text("ব্রাউজারে খুলুন", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, null, tint = ElectricCyan) },
                            onClick = { menuOpen = false; onOpenBrowser() }
                        )
                        if (!link.isCloudLink) {
                            DropdownMenuItem(
                                text = { Text(if (link.isPaused) "চালু করুন" else "পজ করুন", color = TextPrimary) },
                                leadingIcon = {
                                    Icon(
                                        if (link.isPaused) Icons.Rounded.PlayCircleOutline else Icons.Rounded.PauseCircleOutline,
                                        null, tint = IndigoPulse
                                    )
                                },
                                onClick = { menuOpen = false; onTogglePause() }
                            )
                            DropdownMenuItem(
                                text = { Text("মেয়াদ +২৪ ঘণ্টা বাড়ান", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Schedule, null, tint = EmeraldLive) },
                                onClick = { menuOpen = false; onExtend24h() }
                            )
                        }
                        if (status != LinkStatus.EXPIRED) {
                            DropdownMenuItem(
                                text = { Text("মেয়াদ শেষ করুন", color = AmberExpire) },
                                leadingIcon = { Icon(Icons.Rounded.AutoDelete, null, tint = AmberExpire) },
                                onClick = { menuOpen = false; onExpireNow() }
                            )
                        }
                        HorizontalDivider(color = HairlineBorder)
                        DropdownMenuItem(
                            text = { Text("মুছে ফেলুন", color = RoseAlert) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = RoseAlert) },
                            onClick = { menuOpen = false; onDelete() }
                        )
                    }
                }
            }

            if (!compact) {
                LinkOriginBadge(isCloudLink = link.isCloudLink, providerLabel = link.hostProvider)
                MonospaceUrlStrip(url = url)
            }

            if (link.maxDownloads != null && link.maxDownloads > 0 && !compact) {
                val progress = (link.downloadCount.toFloat() / link.maxDownloads.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (progress >= 1f) RoseAlert else ElectricCyan,
                    trackColor = SurfaceLayer2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(status = status)
                    Text(
                        text = "${link.downloadCount} বার · ${formatCountdown(link.expiresAt, nowTick)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_link),
                            tint = ElectricCyan,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onQr) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = stringResource(R.string.cd_qr_code),
                            tint = TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share_link),
                            tint = TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityTimelineView(
    events: List<ActivityEventEntity>,
    nowTick: Long,
    onOpenLinkById: (Long) -> Unit
) {
    if (events.isEmpty()) {
        EmptyStatePanel(
            icon = Icons.Rounded.Timeline,
            title = "এখনো কোনো অ্যাক্টিভিটি নেই",
            subtitle = "আপলোড, ডাউনলোড, কপি, পিন ও শেয়ার করার সব রেকর্ড এখানে সময়ের ক্রম অনুযায়ী থাকবে।"
        )
        return
    }

    val grouped = remember(events, nowTick) {
        events.groupBy { dayGroupLabel(it.timestamp, nowTick) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        grouped.forEach { (dayLabel, dayEvents) ->
            item(key = "header_$dayLabel") {
                Text(
                    text = dayLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }
            items(dayEvents, key = { it.id }) { event ->
                TimelineEventCard(
                    event = event,
                    nowTick = nowTick,
                    onClick = { event.linkId?.let(onOpenLinkById) }
                )
            }
        }
        item { Spacer(Modifier.height(92.dp)) }
    }
}

@Composable
private fun TimelineEventCard(
    event: ActivityEventEntity,
    nowTick: Long,
    onClick: () -> Unit
) {
    val type = event.type()
    val (tint, bg) = eventColorPair(type)
    val icon = when (type) {
        ActivityEventType.CREATED -> Icons.Rounded.AddLink
        ActivityEventType.UPLOADED -> Icons.Rounded.CloudUpload
        ActivityEventType.DOWNLOADED -> Icons.Rounded.Download
        ActivityEventType.COPIED -> Icons.Rounded.ContentCopy
        ActivityEventType.SHARED -> Icons.Rounded.Share
        ActivityEventType.PAUSED -> Icons.Rounded.PauseCircleOutline
        ActivityEventType.RESUMED -> Icons.Rounded.PlayCircleOutline
        ActivityEventType.PINNED, ActivityEventType.UNPINNED -> Icons.Rounded.PushPin
        ActivityEventType.EXTENDED -> Icons.Rounded.Schedule
        ActivityEventType.EXPIRED -> Icons.Rounded.AutoDelete
        ActivityEventType.DELETED -> Icons.Rounded.DeleteOutline
        ActivityEventType.SERVER_STARTED -> Icons.Rounded.PlayCircleOutline
        ActivityEventType.SERVER_STOPPED -> Icons.Rounded.PauseCircleOutline
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = event.linkId != null, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceLayer1,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = type.label, tint = tint, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = type.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = tint
                    )
                    Text(
                        text = formatRelativeTime(event.timestamp, nowTick),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                if (!event.linkTitle.isNullOrBlank()) {
                    Text(
                        text = event.linkTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = event.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun eventColorPair(type: ActivityEventType): Pair<Color, Color> = when (type) {
    ActivityEventType.UPLOADED, ActivityEventType.DOWNLOADED -> EmeraldLive to EmeraldContainer
    ActivityEventType.CREATED -> ElectricCyan to CyanContainer
    ActivityEventType.COPIED, ActivityEventType.SHARED -> IndigoPulse to IndigoContainer
    ActivityEventType.PINNED -> ElectricCyan to CyanContainer
    ActivityEventType.UNPINNED -> TextSecondary to SurfaceLayer2
    ActivityEventType.PAUSED, ActivityEventType.EXPIRED -> AmberExpire to AmberContainer
    ActivityEventType.RESUMED, ActivityEventType.EXTENDED -> EmeraldLive to EmeraldContainer
    ActivityEventType.DELETED -> RoseAlert to RoseContainer
    ActivityEventType.SERVER_STARTED -> EmeraldLive to EmeraldContainer
    ActivityEventType.SERVER_STOPPED -> AmberExpire to AmberContainer
}
