package com.luoxiaochuang.ui.main.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.data.MiniApp
import com.luoxiaochuang.ui.components.AppIcon
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.main.MainViewModel

@Composable
fun NotifyAppsPage(viewModel: MainViewModel, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val apps = viewModel.apps
    val selectedCount = viewModel.notifyPackages.size

    SettingsAdaptivePage { layout ->
        SettingsContentColumn(layout = layout, spacing = layout.rowSpacing) {
            item {
                SettingsSubHeader(
                    title = "通知接管应用",
                    onBack = onBack,
                    subtitle = "哪些应用的通知可以唤起小窗",
                    compact = layout.wide,
                )
            }

            item {
                LuoCard(
                    modifier = Modifier.padding(bottom = if (layout.wide) 4.dp else 6.dp),
                    padding = layout.cardPaddingValues(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            icon = Icons.Rounded.Notifications,
                            size = if (layout.wide) 36.dp else 40.dp,
                            container = scheme.primaryContainer,
                        )
                        Spacer(Modifier.width(if (layout.wide) 10.dp else 12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "已选择 $selectedCount 个应用",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(2.dp))
                            SettingNote("选中的应用收到通知时会打开悬浮小窗；需要先开启通知接管并授予通知使用权。")
                        }
                    }
                }
            }

            if (viewModel.appsLoading && apps.isEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (layout.wide) 20.dp else 28.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "正在读取应用列表…",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (apps.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (layout.wide) 24.dp else 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "没有可以接管的应用",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(
                    items = apps,
                    key = { app -> "${app.key.packageName}#${app.key.userId}" },
                ) { app ->
                    NotifyAppRow(
                        app = app,
                        checked = app.key.packageName in viewModel.notifyPackages,
                        onCheckedChange = { viewModel.toggleNotifyPackage(app.key.packageName) },
                        compact = layout.wide,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotifyAppRow(
    app: MiniApp,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    compact: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 20.dp else 22.dp))
            .clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(if (compact) 20.dp else 22.dp),
        color = if (checked) scheme.primaryContainer.copy(alpha = 0.42f) else scheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 10.dp else 12.dp,
                    vertical = if (compact) 8.dp else 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app = app, size = if (compact) 40.dp else 44.dp)
            Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = app.key.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}
