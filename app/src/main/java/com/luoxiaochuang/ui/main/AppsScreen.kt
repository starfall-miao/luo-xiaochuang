package com.luoxiaochuang.ui.main

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.data.AppKey
import com.luoxiaochuang.data.MiniApp
import com.luoxiaochuang.ui.components.AppIcon
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.LuoCircleButton
import com.luoxiaochuang.ui.components.PillButton
import com.luoxiaochuang.ui.components.ScreenHeader
import com.luoxiaochuang.ui.components.SegmentedControl
import com.luoxiaochuang.ui.components.TogglePill

/**
 * FlClash-style app library: big title, borderless filled search field, a
 * capsule filter and rounded app cards. Tapping an already-added card opens the
 * app in a freeform window; the trailing pill adds or removes it.
 */
@Composable
fun AppsScreen(viewModel: MainViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlySelected by rememberSaveable { mutableStateOf(false) }
    val trimmedQuery = query.trim()
    val selectedKeys: Set<AppKey> = viewModel.selectedKeys
    val apps = viewModel.apps

    val selectedCount = remember(apps, selectedKeys) {
        apps.count { it.key in selectedKeys }
    }
    val filtered = remember(apps, selectedKeys, trimmedQuery, onlySelected) {
        apps.filter { app ->
            val matchesQuery = trimmedQuery.isEmpty() ||
                app.label.contains(trimmedQuery, ignoreCase = true) ||
                app.key.packageName.contains(trimmedQuery, ignoreCase = true)
            val matchesFilter = !onlySelected || app.key in selectedKeys
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        ScreenHeader(
            title = "应用库",
            subtitle = "挑选愿意放进小窗的应用 · 已加入 $selectedCount 个",
            trailing = {
                LuoCircleButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "刷新应用列表",
                    onClick = { viewModel.loadApps() },
                    enabled = !viewModel.appsLoading,
                )
            },
        )

        Spacer(Modifier.height(14.dp))

        AppSearchField(
            query = query,
            onQueryChange = { query = it },
        )

        Spacer(Modifier.height(10.dp))

        SegmentedControl(
            options = listOf("全部 ${apps.size}", "已加入 $selectedCount"),
            selectedIndex = if (onlySelected) 1 else 0,
            onSelected = { onlySelected = it == 1 },
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "共 ${filtered.size} 个应用",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Text(
                text = "点击已加入卡片直接打开小窗",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(6.dp))

        val emptyTitle: String
        val emptyBody: String
        val emptyActionLabel: String?
        val emptyAction: (() -> Unit)?
        when {
            trimmedQuery.isNotEmpty() -> {
                emptyTitle = "没有找到匹配的应用"
                emptyBody = "换个关键词试试，或检查输入是否完整。"
                emptyActionLabel = "清空搜索"
                emptyAction = { query = "" }
            }
            onlySelected -> {
                emptyTitle = "还没有快捷应用"
                emptyBody = "在全部应用里点「加入」，常用应用就会出现在首页。"
                emptyActionLabel = "查看全部"
                emptyAction = { onlySelected = false }
            }
            else -> {
                emptyTitle = "没有可启动的应用"
                emptyBody = "请确认设备中已经安装了可以从桌面启动的应用。"
                emptyActionLabel = null
                emptyAction = null
            }
        }

        when {
            viewModel.appsLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "正在整理应用列表…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            filtered.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.SearchOff,
                            size = 54.dp,
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(emptyTitle, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = emptyBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (emptyActionLabel != null && emptyAction != null) {
                            Spacer(Modifier.height(10.dp))
                            PillButton(
                                text = emptyActionLabel,
                                onClick = emptyAction,
                                tonal = true,
                            )
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = filtered,
                        key = { "${it.key.packageName}#${it.key.userId}#${it.key.activityName}" },
                    ) { app ->
                        AppRow(
                            app = app,
                            selected = app.key in selectedKeys,
                            onToggle = { viewModel.toggleApp(app) },
                            onOpen = { viewModel.openApp(app) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSearchField(query: String, onQueryChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = "搜索应用或包名",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清空搜索",
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = scheme.surfaceContainerLow,
            unfocusedContainerColor = scheme.surfaceContainerLow,
            disabledContainerColor = scheme.surfaceContainerLow,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = scheme.primary,
            focusedTextColor = scheme.onSurface,
            unfocusedTextColor = scheme.onSurface,
            focusedLeadingIconColor = scheme.onSurfaceVariant,
            unfocusedLeadingIconColor = scheme.onSurfaceVariant,
            focusedTrailingIconColor = scheme.onSurfaceVariant,
            unfocusedTrailingIconColor = scheme.onSurfaceVariant,
            focusedPlaceholderColor = scheme.onSurfaceVariant.copy(alpha = 0.72f),
            unfocusedPlaceholderColor = scheme.onSurfaceVariant.copy(alpha = 0.72f),
        ),
    )
}

@Composable
private fun AppRow(
    app: MiniApp,
    selected: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (selected) {
        lerp(scheme.surfaceContainerLow, scheme.primaryContainer, 0.8f)
    } else {
        scheme.surfaceContainerLow
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = container,
        border = BorderStroke(
            1.dp,
            if (selected) {
                scheme.primary.copy(alpha = 0.28f)
            } else {
                scheme.outlineVariant.copy(alpha = 0.45f)
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { if (selected) onOpen() else onToggle() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app = app, size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (selected) "点击打开免root 小窗" else app.key.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (selected) {
                Surface(
                    onClick = onOpen,
                    modifier = Modifier.size(34.dp),
                    shape = CircleShape,
                    color = scheme.primary,
                    contentColor = scheme.onPrimary,
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "打开 ${app.label}",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            TogglePill(selected = selected, onClick = onToggle)
        }
    }
}
