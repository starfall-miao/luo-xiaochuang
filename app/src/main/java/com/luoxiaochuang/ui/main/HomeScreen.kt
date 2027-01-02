package com.luoxiaochuang.ui.main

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.data.MiniApp
import com.luoxiaochuang.ui.components.AppIcon
import com.luoxiaochuang.ui.components.BrandMark
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.components.MetricCard
import com.luoxiaochuang.ui.components.SHIZUKU_URL
import com.luoxiaochuang.ui.components.SectionHeader
import com.luoxiaochuang.ui.components.StatusPill
import com.luoxiaochuang.ui.components.WindowStackIllustration
import com.luoxiaochuang.ui.components.openExternalUrl
import kotlin.math.roundToInt

@Composable
fun HomeScreen(viewModel: MainViewModel, onOpenPanel: () -> Unit) {
    val copy = engineCopy(viewModel.rootlessState, viewModel.overlayGranted)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "落·小窗",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "轻落一方，自在多窗",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { viewModel.refreshEngine() }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "刷新引擎状态",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { HeroCard(viewModel = viewModel, copy = copy, onOpenPanel = onOpenPanel) }

        if (!copy.active) {
            item { SetupGuideCard() }
        }

        item { StatsRow(viewModel) }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "快捷小窗",
                    actionLabel = "管理",
                    onAction = { viewModel.selectTab(MainActivity.TAB_APPS) },
                )
                QuickAppsContent(viewModel)
            }
        }

        item {
            LuoCard(padding = PaddingValues(vertical = 4.dp)) {
                HomeLinkRow(
                    icon = Icons.Rounded.Tune,
                    title = "小窗参数",
                    subtitle = "尺寸、DPI 与渲染预览",
                    onClick = { viewModel.selectTab(MainActivity.TAB_SETTINGS) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                HomeLinkRow(
                    icon = Icons.Rounded.Description,
                    title = "运行日志",
                    subtitle = "免root 启动命令与错误输出",
                    onClick = { viewModel.selectTab(MainActivity.TAB_LOGS) },
                )
            }
        }

        item {
            Text(
                text = "小提示：在系统快捷设置中加入「落·小窗」磁贴，也能随时呼出小窗面板。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

private fun actionIcon(action: EngineAction): ImageVector = when (action) {
    EngineAction.OPEN_PANEL -> Icons.Rounded.Window
    EngineAction.REQUEST_OVERLAY -> Icons.Rounded.CheckCircle
    EngineAction.REQUEST_SHIZUKU -> Icons.Rounded.Lock
    EngineAction.OPEN_SHIZUKU, EngineAction.GET_SHIZUKU -> Icons.Rounded.OpenInNew
    EngineAction.REFRESH, EngineAction.NONE -> Icons.Rounded.Refresh
}

@Composable
private fun HeroCard(viewModel: MainViewModel, copy: EngineCopy, onOpenPanel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val gradient = Brush.linearGradient(
        colors = listOf(scheme.primaryContainer, scheme.tertiaryContainer),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(gradient),
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    StatusPill(text = copy.status, active = copy.active)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = copy.headline,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = copy.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                WindowStackIllustration(modifier = Modifier.size(92.dp))
            }

            Spacer(Modifier.height(20.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { viewModel.performEngineAction(copy.primaryAction, onOpenPanel) },
                    enabled = copy.primaryAction != EngineAction.NONE,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = actionIcon(copy.primaryAction),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(copy.primaryLabel, style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = { viewModel.refreshEngine() },
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("刷新", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SetupGuideCard() {
    val context = LocalContext.current
    LuoCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Info,
                container = MaterialTheme.colorScheme.secondaryContainer,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("三步开启免root小窗", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Shizuku + 虚拟显示 · 不需要 root",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        SetupStep(
            1,
            "安装 Shizuku（Android 11+ 可在 Shizuku 内用「无线调试」启动服务；重启设备后通常需要重新启动）。",
        )
        SetupStep(2, "回到这里点「授权 Shizuku」，再允许「显示在其他应用上层」。")
        SetupStep(3, "在应用库挑选常用应用，点快捷应用即可用免root小窗打开。")
        Spacer(Modifier.height(6.dp))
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
private fun SetupStep(index: Int, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = index.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatsRow(viewModel: MainViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MetricCard(
            label = "快捷应用",
            value = "${viewModel.enabledApps.size} 个",
            caption = "已加入小窗",
            modifier = Modifier.weight(1f),
        )
        MetricCard(
            label = "默认窗口",
            value = "${viewModel.widthPercent.roundToInt()}×${viewModel.heightPercent.roundToInt()}%",
            caption = "短边 × 长边",
            modifier = Modifier.weight(1.15f),
        )
        MetricCard(
            label = "渲染密度",
            value = "${viewModel.windowConfig.densityDpi}",
            caption = "dpi",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun QuickAppsContent(viewModel: MainViewModel) {
    when {
        viewModel.appsLoading -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "正在整理应用列表…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        viewModel.enabledApps.isEmpty() -> {
            LuoCard(padding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        icon = Icons.Rounded.Window,
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("还没有快捷应用", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "挑几个常一起用的应用放进来，之后一点就能开。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = { viewModel.selectTab(MainActivity.TAB_APPS) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("去应用库挑选")
                }
            }
        }
        else -> {
            LazyRow(
                contentPadding = PaddingValues(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(
                    items = viewModel.enabledApps,
                    key = { "${it.key.packageName}#${it.key.userId}#${it.key.activityName}" },
                ) { app ->
                    QuickAppTile(app = app, onClick = { viewModel.openApp(app) })
                }
            }
        }
    }
}

@Composable
private fun QuickAppTile(app: MiniApp, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(app = app, size = 50.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun HomeLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = icon, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
