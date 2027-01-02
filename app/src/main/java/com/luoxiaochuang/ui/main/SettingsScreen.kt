package com.luoxiaochuang.ui.main

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.BuildConfig
import com.luoxiaochuang.data.ThemeMode
import com.luoxiaochuang.rootless.RootlessState
import com.luoxiaochuang.ui.components.BrandMark
import com.luoxiaochuang.ui.components.GUIDE_URL
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.components.REPOSITORY_URL
import com.luoxiaochuang.ui.components.SHIZUKU_URL
import com.luoxiaochuang.ui.components.ScreenHeader
import com.luoxiaochuang.ui.components.SectionHeader
import com.luoxiaochuang.ui.components.SegmentedControl
import com.luoxiaochuang.ui.components.SliderRow
import com.luoxiaochuang.ui.components.SwitchRow
import com.luoxiaochuang.ui.components.openExternalUrl
import com.luoxiaochuang.ui.theme.LuoCoral
import com.luoxiaochuang.ui.theme.LuoIris
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(viewModel: MainViewModel, onOpenPanel: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            ScreenHeader(title = "设置", subtitle = "把小窗调成顺手的样子")
        }

        item { EngineStatusCard(viewModel = viewModel, onOpenPanel = onOpenPanel) }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "外观")
                AppearanceCard(viewModel)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "窗口外观",
                    actionLabel = "恢复默认",
                    onAction = { viewModel.resetWindowPreferences() },
                )
                WindowCard(viewModel)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "免root 说明")
                RootlessNotesCard()
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "关于")
                AboutCard()
            }
        }
    }
}

@Composable
private fun EngineStatusCard(viewModel: MainViewModel, onOpenPanel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val copy = engineCopy(viewModel.rootlessState, viewModel.overlayGranted)
    LuoCard(color = if (copy.active) scheme.primaryContainer.copy(alpha = 0.72f) else scheme.surfaceContainerLow) {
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

@Composable
private fun AppearanceCard(viewModel: MainViewModel) {
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val selected = when (viewModel.themeMode) {
        ThemeMode.SYSTEM -> 0
        ThemeMode.LIGHT -> 1
        ThemeMode.DARK -> 2
    }
    LuoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Palette,
                size = 36.dp,
                container = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            Spacer(Modifier.width(10.dp))
            Text("主题", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(12.dp))
        SegmentedControl(
            options = listOf("跟随系统", "浅色", "深色"),
            selectedIndex = selected,
            onSelected = { viewModel.changeThemeMode(ThemeMode.values()[it]) },
        )
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SwitchRow(
            title = "动态取色",
            description = if (dynamicSupported) {
                "跟随壁纸取色，让界面和系统更搭。"
            } else {
                "动态取色需要 Android 12 及以上。"
            },
            checked = viewModel.dynamicColor,
            enabled = dynamicSupported,
            onCheckedChange = { viewModel.changeDynamicColor(it) },
        )
    }
}

@Composable
private fun WindowCard(viewModel: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    LuoCard {
        WindowPreview(
            aspectRatio = (viewModel.windowConfig.widthPx.toFloat() /
                viewModel.windowConfig.heightPx.toFloat()).coerceIn(0.35f, 1f),
        )
        Spacer(Modifier.height(10.dp))
        SliderRow(
            title = "宽度",
            valueLabel = "${viewModel.widthPercent.roundToInt()}% · ${viewModel.windowConfig.widthPx}px",
            value = viewModel.widthPercent,
            valueRange = 40f..95f,
            onValueChange = { viewModel.setWidthPercent(it) },
        )
        SliderRow(
            title = "高度",
            valueLabel = "${viewModel.heightPercent.roundToInt()}% · ${viewModel.windowConfig.heightPx}px",
            value = viewModel.heightPercent,
            valueRange = 35f..95f,
            onValueChange = { viewModel.setHeightPercent(it) },
        )
        SliderRow(
            title = "渲染密度",
            valueLabel = "${viewModel.windowConfig.densityDpi} dpi",
            value = viewModel.windowConfig.densityDpi.toFloat(),
            valueRange = 160f..640f,
            steps = 23,
            onValueChange = { viewModel.setDensityDpi(it) },
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "高度会自动保持在宽度之上；尺寸和 DPI 会应用到下一次打开的免root 小窗。",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WindowPreview(aspectRatio: Float) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        scheme.primaryContainer.copy(alpha = 0.6f),
                        scheme.tertiaryContainer.copy(alpha = 0.6f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .height(128.dp)
                .aspectRatio(aspectRatio)
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.surface)
                .border(
                    width = 1.dp,
                    color = scheme.outlineVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(18.dp),
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .background(scheme.primary.copy(alpha = 0.16f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                scheme.surface,
                                scheme.primaryContainer.copy(alpha = 0.38f),
                            ),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun RootlessNotesCard() {
    val context = LocalContext.current
    LuoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Info,
                size = 38.dp,
                container = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            Spacer(Modifier.width(10.dp))
            Text("免root 是怎么工作的", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "落·小窗通过 Shizuku 控制服务创建虚拟显示，再把显示内容放进可拖动的悬浮窗；触摸和返回也由 Shizuku 注入，不需要 root 或 Zygisk 模块。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Shizuku 启动提示：Android 11 及以上可在 Shizuku 内用无线调试启动；重启设备后通常需要重新启动 Shizuku。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { openExternalUrl(context, SHIZUKU_URL) }) {
                Text("Shizuku 下载与启动说明")
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    LuoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("落·小窗", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "版本 ${BuildConfig.VERSION_NAME} · GPL-3.0",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(LuoIris),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(LuoCoral),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "以 Mi-Freeform 为技术骨架，界面设计参考 FlClash。免root 模式通过 Shizuku 在虚拟显示中运行应用，再以悬浮窗呈现；Zygisk 模块作为旧版兼容保留。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        AboutLinkRow(
            icon = Icons.Rounded.OpenInNew,
            title = "GitHub 仓库",
            onClick = { openExternalUrl(context, REPOSITORY_URL) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        AboutLinkRow(
            icon = Icons.Rounded.Description,
            title = "安装与使用说明",
            onClick = { openExternalUrl(context, GUIDE_URL) },
        )
    }
}

@Composable
private fun AboutLinkRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
