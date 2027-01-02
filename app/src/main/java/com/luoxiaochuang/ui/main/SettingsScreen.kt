package com.luoxiaochuang.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.BuildConfig
import com.luoxiaochuang.rootless.RootlessState
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.main.settings.AboutPage
import com.luoxiaochuang.ui.main.settings.BackupPage
import com.luoxiaochuang.ui.main.settings.EnhancementsPage
import com.luoxiaochuang.ui.main.settings.NotifyAppsPage
import com.luoxiaochuang.ui.main.settings.PersonalizationPage
import com.luoxiaochuang.ui.main.settings.SettingEntry
import com.luoxiaochuang.ui.main.settings.SettingsAdaptivePage
import com.luoxiaochuang.ui.main.settings.SettingsContentColumn
import com.luoxiaochuang.ui.main.settings.SettingsLayout
import com.luoxiaochuang.ui.main.settings.SettingsPageHeader
import com.luoxiaochuang.ui.main.settings.SettingsSectionHeader
import com.luoxiaochuang.ui.main.settings.SoftDivider
import com.luoxiaochuang.ui.main.settings.WindowPage

/** The sub pages reachable from the settings home. */
private enum class SettingsPage {
    ROOT,
    PERSONALIZATION,
    ENHANCEMENTS,
    WINDOW,
    NOTIFY_APPS,
    BACKUP,
    ABOUT,
}

@Composable
fun SettingsScreen(viewModel: MainViewModel, onOpenPanel: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.ROOT) }
    val goRoot: () -> Unit = { page = SettingsPage.ROOT }

    BackHandler(enabled = page != SettingsPage.ROOT) {
        page = SettingsPage.ROOT
    }

    when (page) {
        SettingsPage.ROOT -> SettingsHomePage(
            viewModel = viewModel,
            onOpenPanel = onOpenPanel,
            onNavigate = { page = it },
        )

        SettingsPage.PERSONALIZATION -> PersonalizationPage(
            viewModel = viewModel,
            onBack = goRoot,
        )

        SettingsPage.ENHANCEMENTS -> EnhancementsPage(
            viewModel = viewModel,
            onBack = goRoot,
            onManageNotifyApps = { page = SettingsPage.NOTIFY_APPS },
        )

        SettingsPage.WINDOW -> WindowPage(
            viewModel = viewModel,
            onBack = goRoot,
        )

        SettingsPage.NOTIFY_APPS -> NotifyAppsPage(
            viewModel = viewModel,
            onBack = goRoot,
        )

        SettingsPage.BACKUP -> BackupPage(
            viewModel = viewModel,
            onBack = goRoot,
        )

        SettingsPage.ABOUT -> AboutPage(onBack = goRoot)
    }
}

@Composable
private fun SettingsHomePage(
    viewModel: MainViewModel,
    onOpenPanel: () -> Unit,
    onNavigate: (SettingsPage) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    SettingsAdaptivePage { layout ->
        SettingsContentColumn(layout = layout, topPadding = layout.topPadding) {
            item {
                SettingsPageHeader(
                    title = "设置",
                    subtitle = "把小窗调成顺手的样子",
                    layout = layout,
                )
            }

            item {
                EngineStatusCard(
                    viewModel = viewModel,
                    onOpenPanel = onOpenPanel,
                    layout = layout,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "偏好与功能", layout = layout)
                    LuoCard(padding = layout.entryCardPadding()) {
                        SettingEntry(
                            icon = Icons.Rounded.Palette,
                            title = "个性化设置",
                            subtitle = "主题色、深浅色、底部导航、窗口圆角与透明度",
                            onClick = { onNavigate(SettingsPage.PERSONALIZATION) },
                        )
                        SoftDivider()
                        SettingEntry(
                            icon = Icons.Rounded.Tune,
                            title = "增强功能",
                            subtitle = "全局侧边栏、后台自启、悬浮球、通知接管与窗口手势",
                            onClick = { onNavigate(SettingsPage.ENHANCEMENTS) },
                        )
                        SoftDivider()
                        SettingEntry(
                            icon = Icons.Rounded.Settings,
                            title = "小窗参数",
                            subtitle = "尺寸、DPI 与窗口预览",
                            onClick = { onNavigate(SettingsPage.WINDOW) },
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "数据与关于", layout = layout)
                    LuoCard(padding = layout.entryCardPadding()) {
                        SettingEntry(
                            icon = Icons.Rounded.Restore,
                            title = "备份与恢复",
                            subtitle = "导出 / 导入设置，或恢复默认",
                            onClick = { onNavigate(SettingsPage.BACKUP) },
                        )
                        SoftDivider()
                        SettingEntry(
                            icon = Icons.Rounded.Info,
                            title = "关于",
                            subtitle = "版本 ${BuildConfig.VERSION_NAME}、免root 说明与链接",
                            onClick = { onNavigate(SettingsPage.ABOUT) },
                        )
                    }
                }
            }

            item {
                Text(
                    text = "落·小窗 · 基于 Shizuku 的免 root 小窗工具，设置会自动保存。",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = if (layout.wide) 4.dp else 8.dp),
                )
            }
        }
    }
}

@Composable
private fun EngineStatusCard(
    viewModel: MainViewModel,
    onOpenPanel: () -> Unit,
    layout: SettingsLayout,
) {
    val scheme = MaterialTheme.colorScheme
    val copy = engineCopy(viewModel.rootlessState, viewModel.overlayGranted)
    LuoCard(
        color = if (copy.active) scheme.primaryContainer.copy(alpha = 0.72f) else scheme.surfaceContainerLow,
        padding = layout.cardPaddingValues(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = if (copy.active) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                size = 42.dp,
                container = if (copy.active) scheme.surface.copy(alpha = 0.6f) else scheme.surfaceContainerHigh,
                tint = if (copy.active) scheme.primary else scheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("免root 引擎", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = copy.headline,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        EngineStatusLine(
            label = "Shizuku 服务",
            value = shizukuStatusLabel(viewModel.rootlessState),
            good = viewModel.rootlessState == RootlessState.READY,
        )
        Spacer(Modifier.height(6.dp))
        EngineStatusLine(
            label = "悬浮窗权限",
            value = if (viewModel.overlayGranted) "已授予" else "未授予",
            good = viewModel.overlayGranted,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = copy.description,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { viewModel.refreshEngine() }) {
                Text("重新检测")
            }
            if (copy.primaryAction != EngineAction.NONE) {
                Spacer(Modifier.width(4.dp))
                FilledTonalButton(
                    onClick = { viewModel.performEngineAction(copy.primaryAction, onOpenPanel) },
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(copy.primaryLabel)
                }
            }
        }
    }
}

@Composable
private fun EngineStatusLine(label: String, value: String, good: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (good) scheme.primary else scheme.error),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (good) scheme.primary else scheme.error,
        )
    }
}
