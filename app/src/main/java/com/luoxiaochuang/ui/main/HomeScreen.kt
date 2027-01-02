package com.luoxiaochuang.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luoxiaochuang.data.MiniApp
import com.luoxiaochuang.data.WindowPlacement
import com.luoxiaochuang.data.WindowSummary
import com.luoxiaochuang.rootless.RootlessState
import com.luoxiaochuang.rootless.RootlessWindowManager
import com.luoxiaochuang.ui.components.AppIcon
import com.luoxiaochuang.ui.components.DashboardCard
import com.luoxiaochuang.ui.components.GUIDE_URL
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.InfoTile
import com.luoxiaochuang.ui.components.LuoCircleButton
import com.luoxiaochuang.ui.components.LuoSwitch
import com.luoxiaochuang.ui.components.PillButton
import com.luoxiaochuang.ui.components.SHIZUKU_URL
import com.luoxiaochuang.ui.components.ScreenHeader
import com.luoxiaochuang.ui.components.SectionHeader
import com.luoxiaochuang.ui.components.SegmentedControl
import com.luoxiaochuang.ui.components.StatTile
import com.luoxiaochuang.ui.components.StatusPill
import com.luoxiaochuang.ui.components.openExternalUrl
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * FlClash-style dashboard: big page title, a status hero card with a cookie
 * backdrop and circular primary action, quick toggles, statistic tiles, window
 * placement, live windows, quick apps and small entry cards.
 */
@Composable
fun HomeScreen(viewModel: MainViewModel, onOpenPanel: () -> Unit) {
    val copy = engineCopy(viewModel.rootlessState, viewModel.overlayGranted)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                title = "仪表盘",
                subtitle = "落·小窗 · 轻落一方，自在多窗",
                trailing = {
                    LuoCircleButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新引擎状态",
                        onClick = { viewModel.refreshEngine() },
                    )
                },
            )
        }

        item { StatusHeroCard(viewModel = viewModel, copy = copy, onOpenPanel = onOpenPanel) }

        if (!copy.active) {
            item { SetupGuideCard(viewModel = viewModel) }
        }

        item { QuickControlsCard(viewModel) }

        item { StatsRow(viewModel) }

        item { PlacementCard(viewModel) }

        if (viewModel.runningWindows.isNotEmpty()) {
            item { RunningWindowsSection(viewModel) }
        }

        item { QuickAppsSection(viewModel) }

        item { MiniCardsRow(viewModel) }

        item { TipFooter() }
    }
}

private fun actionIcon(action: EngineAction): ImageVector = when (action) {
    EngineAction.OPEN_PANEL -> Icons.Rounded.Window
    EngineAction.REQUEST_OVERLAY -> Icons.Rounded.CheckCircle
    EngineAction.REQUEST_SHIZUKU -> Icons.Rounded.Lock
    EngineAction.OPEN_SHIZUKU, EngineAction.GET_SHIZUKU -> Icons.Rounded.OpenInNew
    EngineAction.REFRESH, EngineAction.NONE -> Icons.Rounded.Refresh
}

/** Twelve-lobed cookie blob, FlClash's signature status-card backdrop. */
private fun DrawScope.drawCookie(center: Offset, radius: Float, fill: Color, ring: Color) {
    if (radius <= 0f) return
    val lobes = 12
    val steps = lobes * 12
    val bulge = radius * 0.055f
    val base = radius - bulge
    val path = Path()
    for (i in 0..steps) {
        val angle = (i.toFloat() / steps) * (2f * PI.toFloat())
        val r = base + bulge * cos(lobes * angle)
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = fill)
    if (ring.alpha > 0f) {
        drawPath(path, color = ring, style = Stroke(width = 1.5.dp.toPx()))
    }
}

// ---------------------------------------------------------------------------
// Status hero card
// ---------------------------------------------------------------------------

@Composable
private fun StatusHeroCard(viewModel: MainViewModel, copy: EngineCopy, onOpenPanel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val active = copy.active
    val shape = RoundedCornerShape(28.dp)
    val background = Brush.verticalGradient(
        colors = listOf(
            scheme.surfaceContainerLow,
            lerp(scheme.surfaceContainerLow, scheme.primary, if (active) 0.06f else 0.02f),
        ),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.5f), shape),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCookie(
                center = Offset(size.width * 0.86f, size.height * 0.30f),
                radius = size.height * 0.62f,
                fill = if (active) {
                    scheme.primary.copy(alpha = 0.16f)
                } else {
                    scheme.onSurface.copy(alpha = 0.045f)
                },
                ring = if (active) {
                    scheme.primary.copy(alpha = 0.26f)
                } else {
                    scheme.outlineVariant.copy(alpha = 0.5f)
                },
            )
            drawCookie(
                center = Offset(size.width * 0.08f, size.height * 1.04f),
                radius = size.height * 0.40f,
                fill = if (active) {
                    scheme.primary.copy(alpha = 0.06f)
                } else {
                    scheme.onSurface.copy(alpha = 0.025f)
                },
                ring = Color.Transparent,
            )
        }

        Column(modifier = Modifier.padding(20.dp)) {
            StatusPill(text = copy.status, active = active)
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = copy.headline,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = copy.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PrimaryActionButton(
                        action = copy.primaryAction,
                        label = copy.primaryLabel,
                        onClick = { viewModel.performEngineAction(copy.primaryAction, onOpenPanel) },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = copy.primaryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (copy.primaryAction != EngineAction.NONE) {
                            scheme.primary
                        } else {
                            scheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 88.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoTile(
                    label = "Shizuku 服务",
                    value = shizukuStatusLabel(viewModel.rootlessState),
                    good = viewModel.rootlessState == RootlessState.READY,
                    modifier = Modifier.weight(1f),
                )
                InfoTile(
                    label = "悬浮窗权限",
                    value = if (viewModel.overlayGranted) "已授予" else "未授予",
                    good = viewModel.overlayGranted,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PrimaryActionButton(action: EngineAction, label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val enabled = action != EngineAction.NONE
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(84.dp),
        shape = CircleShape,
        color = if (enabled) scheme.primary else scheme.surfaceContainerHigh,
        contentColor = if (enabled) scheme.onPrimary else scheme.onSurfaceVariant,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (enabled) {
                Icon(
                    imageVector = actionIcon(action),
                    contentDescription = label,
                    modifier = Modifier.size(34.dp),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = scheme.onSurfaceVariant,
                    strokeWidth = 2.5.dp,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Setup guide (shown while the engine is not ready)
// ---------------------------------------------------------------------------

@Composable
private fun SetupGuideCard(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val shizukuRunning = viewModel.rootlessState == RootlessState.READY ||
        viewModel.rootlessState == RootlessState.PERMISSION_REQUIRED ||
        viewModel.rootlessState == RootlessState.BINDING ||
        viewModel.rootlessState == RootlessState.BIND_FAILED
    DashboardCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Info,
                container = scheme.primaryContainer,
                tint = scheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("三步开启免root小窗", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Shizuku + 虚拟显示 · 不需要 root",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SetupStep(
            index = 1,
            title = "安装并启动 Shizuku",
            text = "Android 11 及以上可在 Shizuku 内用「无线调试」启动；重启设备后通常需要重新启动。",
            done = shizukuRunning,
        )
        SetupStep(
            index = 2,
            title = "授权并允许悬浮窗",
            text = "回到这里点「授权 Shizuku」，再允许「显示在其他应用上层」。",
            done = viewModel.rootlessState == RootlessState.READY && viewModel.overlayGranted,
        )
        SetupStep(
            index = 3,
            title = "挑选快捷应用",
            text = "在应用库加入常用应用，点「打开」即可用免root 小窗启动。",
            done = viewModel.enabledApps.isNotEmpty(),
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                text = "Shizuku 下载与启动说明",
                onClick = { openExternalUrl(context, SHIZUKU_URL) },
                icon = Icons.Rounded.OpenInNew,
                tonal = true,
                modifier = Modifier.fillMaxWidth(),
            )
            PillButton(
                text = "安装与使用说明",
                onClick = { openExternalUrl(context, GUIDE_URL) },
                icon = Icons.Rounded.Description,
                tonal = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SetupStep(index: Int, title: String, text: String, done: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (done) scheme.primary else scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "已完成",
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            } else {
                Text(
                    text = index.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------
// Quick controls
// ---------------------------------------------------------------------------

@Composable
private fun QuickControlsCard(viewModel: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    DashboardCard(padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        QuickToggleRow(
            icon = Icons.Rounded.MenuOpen,
            title = "全局侧边栏",
            description = if (viewModel.sidebarEnabled) {
                "已开启 · 屏幕边缘悬浮手柄随时呼出小窗面板"
            } else {
                "在屏幕边缘显示快捷手柄，随时呼出小窗面板"
            },
            checked = viewModel.sidebarEnabled,
            onCheckedChange = { viewModel.updateSidebarEnabled(it) },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 2.dp),
            color = scheme.outlineVariant.copy(alpha = 0.55f),
        )
        QuickToggleRow(
            icon = Icons.Rounded.NotificationsActive,
            title = "通知接管",
            description = if (viewModel.notifyTakeover) {
                "已开启 · 被接管应用的通知可一键转成小窗"
            } else {
                "把应用通知转成小窗入口，点击即可打开"
            },
            checked = viewModel.notifyTakeover,
            onCheckedChange = { viewModel.setNotifyTakeoverEnabled(it) },
        )
    }
}

@Composable
private fun QuickToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = icon,
            size = 40.dp,
            container = if (checked) scheme.primaryContainer else scheme.surfaceContainer,
            tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (checked) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "已开启",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        LuoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// ---------------------------------------------------------------------------
// Statistics
// ---------------------------------------------------------------------------

/** Deterministic decorative trend line that still reacts to the current count. */
private fun decorativeSparkline(count: Int, salt: Int): List<Float> {
    val base = (count + 1).coerceAtLeast(1).toFloat()
    return List(14) { index ->
        val progress = index / 13f
        val wave = sin((index + salt) * 0.85f) * 0.28f
        base * (0.55f + progress * 0.7f + wave)
    }
}

@Composable
private fun StatsRow(viewModel: MainViewModel) {
    val runningCount = viewModel.runningWindowCount
    val enabledCount = viewModel.enabledApps.size
    val runningTrend = remember(runningCount) { decorativeSparkline(runningCount, 1) }
    val enabledTrend = remember(enabledCount) { decorativeSparkline(enabledCount, 3) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatTile(
            label = "运行中小窗",
            value = runningCount.toString(),
            unit = "个",
            caption = if (runningCount == 0) "暂时没有打开的小窗" else "点击下方卡片可唤起或关闭",
            icon = Icons.Rounded.Window,
            sparkline = runningTrend,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        StatTile(
            label = "快捷应用",
            value = enabledCount.toString(),
            unit = "个",
            caption = if (enabledCount == 0) "去应用库加入常用应用" else "已加入快捷小窗",
            icon = Icons.Rounded.Apps,
            sparkline = enabledTrend,
            accent = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

// ---------------------------------------------------------------------------
// Window placement
// ---------------------------------------------------------------------------

@Composable
private fun PlacementCard(viewModel: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    val placement = viewModel.windowPlacement
    DashboardCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Layers,
                size = 34.dp,
                container = scheme.surfaceContainer,
                tint = scheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("新窗口位置", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "新打开的小窗会放在哪里",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SegmentedControl(
            options = listOf("记忆窗位", "错位", "居中"),
            selectedIndex = placement.ordinal,
            onSelected = { viewModel.updateWindowPlacement(WindowPlacement.values()[it]) },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = placementDescription(placement),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

private fun placementDescription(placement: WindowPlacement): String = when (placement) {
    WindowPlacement.MEMORY -> "每个应用恢复上次的位置和大小；没有记录时错位排列。"
    WindowPlacement.CASCADE -> "每次打开都向右下错开一点，方便同时照看多个窗口。"
    WindowPlacement.CENTER -> "每次都在屏幕中央打开，适合专注一个窗口。"
}

// ---------------------------------------------------------------------------
// Running windows
// ---------------------------------------------------------------------------

@Composable
private fun RunningWindowsSection(viewModel: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    val windows = viewModel.runningWindows
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title = "运行中的小窗 · ${windows.size}")
        DashboardCard(padding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
            windows.forEachIndexed { index, window ->
                val app = viewModel.apps.firstOrNull { candidate ->
                    candidate.key.packageName == window.packageName &&
                        candidate.key.activityName == window.activityName &&
                        candidate.key.userId == window.userId
                }
                RunningWindowRow(
                    window = window,
                    app = app,
                    onRestore = { RootlessWindowManager.restore(window.key) },
                    onClose = { RootlessWindowManager.close(window.key) },
                )
                if (index < windows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        color = scheme.outlineVariant.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}

@Composable
private fun RunningWindowRow(
    window: WindowSummary,
    app: MiniApp?,
    onRestore: () -> Unit,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onRestore)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (app != null) {
            AppIcon(app = app, size = 40.dp)
        } else {
            IconBadge(
                icon = Icons.Rounded.Window,
                size = 40.dp,
                container = scheme.surfaceContainer,
                tint = scheme.primary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = window.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (window.collapsed) "已收起 · 点击唤起" else "显示中 · 点击唤起",
                style = MaterialTheme.typography.labelSmall,
                color = if (window.collapsed) scheme.primary else scheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "关闭 ${window.label}",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Quick apps
// ---------------------------------------------------------------------------

@Composable
private fun QuickAppsSection(viewModel: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            title = "快捷应用",
            actionLabel = "管理",
            onAction = { viewModel.selectTab(MainActivity.TAB_APPS) },
        )
        DashboardCard(padding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) {
            when {
                viewModel.enabledApps.isEmpty() && viewModel.appsLoading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "正在整理应用列表…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                viewModel.enabledApps.isEmpty() -> {
                    EmptyQuickApps(onManage = { viewModel.selectTab(MainActivity.TAB_APPS) })
                }
                else -> {
                    val quickApps = viewModel.enabledApps.take(4)
                    quickApps.forEachIndexed { index, app ->
                        QuickAppRow(app = app, onOpen = { viewModel.openApp(app) })
                        if (index < quickApps.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                color = scheme.outlineVariant.copy(alpha = 0.55f),
                            )
                        }
                    }
                    val remaining = viewModel.enabledApps.size - quickApps.size
                    if (remaining > 0) {
                        Text(
                            text = "还有 $remaining 个快捷应用，去应用库查看全部",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAppRow(app: MiniApp, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app = app, size = 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = app.key.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        PillButton(
            text = "打开",
            onClick = onOpen,
            icon = Icons.Rounded.OpenInNew,
            tonal = true,
        )
    }
}

@Composable
private fun EmptyQuickApps(onManage: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Window,
                size = 42.dp,
                container = scheme.surfaceContainer,
                tint = scheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("还没有快捷应用", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "挑几个常一起用的应用放进来，之后一点就能开。",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        PillButton(
            text = "去应用库挑选",
            onClick = onManage,
            icon = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------------------
// Small entry cards
// ---------------------------------------------------------------------------

@Composable
private fun MiniCardsRow(viewModel: MainViewModel) {
    val scheme = MaterialTheme.colorScheme
    val config = viewModel.windowConfig
    val logLines = remember(viewModel.logs) {
        if (viewModel.logs.isBlank()) 0 else viewModel.logs.count { it == '\n' } + 1
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DashboardCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            padding = PaddingValues(16.dp),
            onClick = { viewModel.selectTab(MainActivity.TAB_SETTINGS) },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Rounded.Straighten,
                    size = 32.dp,
                    container = scheme.surfaceContainer,
                    tint = scheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "窗口参数",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${config.widthPx} × ${config.heightPx}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${config.densityDpi} DPI · 点击调整",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DashboardCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            padding = PaddingValues(16.dp),
            onClick = { viewModel.selectTab(MainActivity.TAB_LOGS) },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = Icons.Rounded.Description,
                    size = 32.dp,
                    container = scheme.surfaceContainer,
                    tint = scheme.tertiary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "引擎日志",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = shizukuStatusLabel(viewModel.rootlessState),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$logLines 行输出 · 点击查看",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TipFooter() {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "小提示：在系统快捷设置中加入「落·小窗」磁贴，也能随时呼出小窗面板。",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}
