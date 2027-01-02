package com.luoxiaochuang.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.ui.unit.Dp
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
import com.luoxiaochuang.ui.components.LuoBreakpoints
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
 * FlClash-style dashboard.
 *
 * Phones (< 600dp) keep the original single-column layout. On tablets the
 * content is centred, limited in width and tightened up; from 840dp the cards
 * flow into a two-column grid (status hero and setup guide stay full-width).
 */
@Composable
fun HomeScreen(viewModel: MainViewModel, onOpenPanel: () -> Unit) {
    val copy = engineCopy(viewModel.rootlessState, viewModel.overlayGranted)
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val expanded = maxWidth >= LuoBreakpoints.EXPANDED_MIN_WIDTH_DP.dp
        val tablet = maxWidth >= LuoBreakpoints.MEDIUM_MIN_WIDTH_DP.dp
        val inlineHero = maxWidth >= LuoBreakpoints.TABLET_INLINE_MIN_WIDTH_DP.dp
        val contentModifier = when {
            expanded -> Modifier
                .widthIn(max = LuoBreakpoints.HOME_MAX_WIDTH_DP.dp)
                .fillMaxSize()
            tablet -> Modifier
                .widthIn(max = LuoBreakpoints.HOME_MEDIUM_MAX_WIDTH_DP.dp)
                .fillMaxSize()
            else -> Modifier.fillMaxSize()
        }
        val horizontalPadding = if (tablet) 24.dp else 20.dp
        val hasRunning = viewModel.runningWindows.isNotEmpty()

        LazyVerticalGrid(
            columns = GridCells.Fixed(if (expanded) 2 else 1),
            modifier = contentModifier,
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 8.dp,
                bottom = 120.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (tablet) 12.dp else 14.dp),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                ScreenHeader(
                    title = "仪表盘",
                    subtitle = "落·小窗 · 轻落一方，自在多窗",
                    trailing = {
                        LuoCircleButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "刷新引擎状态",
                            onClick = { viewModel.refreshEngine() },
                            size = if (tablet) 38.dp else 44.dp,
                        )
                    },
                )
            }

            item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                StatusHeroCard(
                    viewModel = viewModel,
                    copy = copy,
                    onOpenPanel = onOpenPanel,
                    // The horizontal hero needs enough width for text, tiles and
                    // button; below 720dp it keeps the stacked phone layout.
                    compact = inlineHero,
                )
            }

            if (!copy.active) {
                item(key = "guide", span = { GridItemSpan(maxLineSpan) }) {
                    SetupGuideCard(viewModel = viewModel, compact = tablet, wide = expanded)
                }
            }

            if (expanded) {
                // Two-column card grid. Items are emitted in pairs so every row
                // stays complete whether or not live windows are present.
                item(key = "controls") { QuickControlsCard(viewModel = viewModel, compact = true) }
                item(key = "placement") { PlacementCard(viewModel = viewModel, compact = true) }

                item(key = "stat_running") {
                    RunningStatTile(viewModel = viewModel, modifier = Modifier.fillMaxWidth())
                }
                item(key = "stat_apps") {
                    EnabledStatTile(viewModel = viewModel, modifier = Modifier.fillMaxWidth())
                }

                item(
                    key = "quick_apps",
                    span = { GridItemSpan(if (hasRunning) 1 else maxLineSpan) },
                ) {
                    QuickAppsSection(
                        viewModel = viewModel,
                        compact = true,
                        twoColumns = !hasRunning,
                    )
                }
                if (hasRunning) {
                    item(key = "running") {
                        RunningWindowsSection(viewModel = viewModel, compact = true)
                    }
                }

                item(key = "window_params") {
                    WindowParamsCard(
                        viewModel = viewModel,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item(key = "engine_logs") {
                    EngineLogsCard(
                        viewModel = viewModel,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                item(key = "controls") { QuickControlsCard(viewModel = viewModel, compact = tablet) }
                item(key = "stats") { StatsRow(viewModel = viewModel) }
                item(key = "placement") { PlacementCard(viewModel = viewModel, compact = tablet) }
                if (hasRunning) {
                    item(key = "running") {
                        RunningWindowsSection(viewModel = viewModel, compact = tablet)
                    }
                }
                item(key = "quick_apps") {
                    QuickAppsSection(viewModel = viewModel, compact = tablet, twoColumns = false)
                }
                item(key = "mini_cards") { MiniCardsRow(viewModel = viewModel, compact = tablet) }
            }

            item(key = "tip", span = { GridItemSpan(maxLineSpan) }) {
                TipFooter(compact = tablet)
            }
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
private fun StatusHeroCard(
    viewModel: MainViewModel,
    copy: EngineCopy,
    onOpenPanel: () -> Unit,
    compact: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val active = copy.active
    val shape = RoundedCornerShape(if (compact) 24.dp else 28.dp)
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
            if (compact) {
                drawCookie(
                    center = Offset(size.width * 0.88f, size.height * 0.55f),
                    radius = size.height * 0.95f,
                    fill = if (active) {
                        scheme.primary.copy(alpha = 0.13f)
                    } else {
                        scheme.onSurface.copy(alpha = 0.04f)
                    },
                    ring = if (active) {
                        scheme.primary.copy(alpha = 0.22f)
                    } else {
                        scheme.outlineVariant.copy(alpha = 0.45f)
                    },
                )
                drawCookie(
                    center = Offset(size.width * 0.05f, size.height * 1.05f),
                    radius = size.height * 0.48f,
                    fill = if (active) {
                        scheme.primary.copy(alpha = 0.05f)
                    } else {
                        scheme.onSurface.copy(alpha = 0.02f)
                    },
                    ring = Color.Transparent,
                )
            } else {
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
        }

        if (compact) {
            // Wide layout: text on the left, the two status tiles and the round
            // action share the same row, keeping the card short and dense.
            Column(modifier = Modifier.padding(16.dp)) {
                StatusPill(text = copy.status, active = active)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = copy.headline,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = copy.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            lineHeight = 17.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoTile(
                            label = "Shizuku 服务",
                            value = shizukuStatusLabel(viewModel.rootlessState),
                            good = viewModel.rootlessState == RootlessState.READY,
                            modifier = Modifier.width(124.dp),
                        )
                        InfoTile(
                            label = "悬浮窗权限",
                            value = if (viewModel.overlayGranted) "已授予" else "未授予",
                            good = viewModel.overlayGranted,
                            modifier = Modifier.width(124.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    HeroAction(
                        action = copy.primaryAction,
                        label = copy.primaryLabel,
                        onClick = { viewModel.performEngineAction(copy.primaryAction, onOpenPanel) },
                        buttonSize = 64.dp,
                        labelMaxWidth = 84.dp,
                    )
                }
            }
        } else {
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
                    HeroAction(
                        action = copy.primaryAction,
                        label = copy.primaryLabel,
                        onClick = { viewModel.performEngineAction(copy.primaryAction, onOpenPanel) },
                        buttonSize = 84.dp,
                        labelMaxWidth = 88.dp,
                    )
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
}

@Composable
private fun HeroAction(
    action: EngineAction,
    label: String,
    onClick: () -> Unit,
    buttonSize: Dp,
    labelMaxWidth: Dp,
) {
    val scheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PrimaryActionButton(
            action = action,
            label = label,
            onClick = onClick,
            size = buttonSize,
        )
        Spacer(Modifier.height(if (buttonSize < 80.dp) 5.dp else 8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (action != EngineAction.NONE) scheme.primary else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = labelMaxWidth),
        )
    }
}

@Composable
private fun PrimaryActionButton(
    action: EngineAction,
    label: String,
    onClick: () -> Unit,
    size: Dp = 84.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val enabled = action != EngineAction.NONE
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = if (enabled) scheme.primary else scheme.surfaceContainerHigh,
        contentColor = if (enabled) scheme.onPrimary else scheme.onSurfaceVariant,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (enabled) {
                Icon(
                    imageVector = actionIcon(action),
                    contentDescription = label,
                    modifier = Modifier.size(size * 0.40f),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(size * 0.33f),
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
private fun SetupGuideCard(viewModel: MainViewModel, compact: Boolean, wide: Boolean) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val shizukuRunning = viewModel.rootlessState == RootlessState.READY ||
        viewModel.rootlessState == RootlessState.PERMISSION_REQUIRED ||
        viewModel.rootlessState == RootlessState.BINDING ||
        viewModel.rootlessState == RootlessState.BIND_FAILED
    val overlayReady = viewModel.rootlessState == RootlessState.READY && viewModel.overlayGranted
    val appsReady = viewModel.enabledApps.isNotEmpty()
    DashboardCard(padding = if (compact) PaddingValues(16.dp) else PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Info,
                size = if (compact) 36.dp else 40.dp,
                container = scheme.primaryContainer,
                tint = scheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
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
        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
        if (wide) {
            // Large screens have room for the three steps side by side.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SetupStep(
                    index = 1,
                    title = "安装并启动 Shizuku",
                    text = "Android 11 及以上可在 Shizuku 内用「无线调试」启动；重启设备后通常需要重新启动。",
                    done = shizukuRunning,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
                SetupStep(
                    index = 2,
                    title = "授权并允许悬浮窗",
                    text = "回到这里点「授权 Shizuku」，再允许「显示在其他应用上层」。",
                    done = overlayReady,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
                SetupStep(
                    index = 3,
                    title = "挑选快捷应用",
                    text = "在应用库加入常用应用，点「打开」即可用免root 小窗启动。",
                    done = appsReady,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            SetupStep(
                index = 1,
                title = "安装并启动 Shizuku",
                text = "Android 11 及以上可在 Shizuku 内用「无线调试」启动；重启设备后通常需要重新启动。",
                done = shizukuRunning,
                compact = compact,
                modifier = Modifier.fillMaxWidth(),
            )
            SetupStep(
                index = 2,
                title = "授权并允许悬浮窗",
                text = "回到这里点「授权 Shizuku」，再允许「显示在其他应用上层」。",
                done = overlayReady,
                compact = compact,
                modifier = Modifier.fillMaxWidth(),
            )
            SetupStep(
                index = 3,
                title = "挑选快捷应用",
                text = "在应用库加入常用应用，点「打开」即可用免root 小窗启动。",
                done = appsReady,
                compact = compact,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(if (compact) 8.dp else 10.dp))
        if (compact) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    text = "Shizuku 下载与启动说明",
                    onClick = { openExternalUrl(context, SHIZUKU_URL) },
                    icon = Icons.Rounded.OpenInNew,
                    tonal = true,
                )
                PillButton(
                    text = "安装与使用说明",
                    onClick = { openExternalUrl(context, GUIDE_URL) },
                    icon = Icons.Rounded.Description,
                    tonal = true,
                )
            }
        } else {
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
}

@Composable
private fun SetupStep(
    index: Int,
    title: String,
    text: String,
    done: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val stepSize = if (compact) 22.dp else 24.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(stepSize)
                .clip(CircleShape)
                .background(if (done) scheme.primary else scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "已完成",
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(stepSize * 0.58f),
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
        Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Quick controls
// ---------------------------------------------------------------------------

@Composable
private fun QuickControlsCard(viewModel: MainViewModel, compact: Boolean) {
    val scheme = MaterialTheme.colorScheme
    DashboardCard(
        padding = if (compact) {
            PaddingValues(horizontal = 12.dp, vertical = 2.dp)
        } else {
            PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        },
    ) {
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
            compact = compact,
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = if (compact) 1.dp else 2.dp),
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
            compact = compact,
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
    compact: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = if (compact) 9.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = icon,
            size = if (compact) 34.dp else 40.dp,
            container = if (checked) scheme.primaryContainer else scheme.surfaceContainer,
            tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = if (compact) {
                        MaterialTheme.typography.titleSmall
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                )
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
private fun RunningStatTile(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val count = viewModel.runningWindowCount
    val trend = remember(count) { decorativeSparkline(count, 1) }
    StatTile(
        label = "运行中小窗",
        value = count.toString(),
        unit = "个",
        caption = if (count == 0) "暂时没有打开的小窗" else "点击下方卡片可唤起或关闭",
        icon = Icons.Rounded.Window,
        sparkline = trend,
        modifier = modifier,
    )
}

@Composable
private fun EnabledStatTile(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val count = viewModel.enabledApps.size
    val trend = remember(count) { decorativeSparkline(count, 3) }
    StatTile(
        label = "快捷应用",
        value = count.toString(),
        unit = "个",
        caption = if (count == 0) "去应用库加入常用应用" else "已加入快捷小窗",
        icon = Icons.Rounded.Apps,
        sparkline = trend,
        accent = MaterialTheme.colorScheme.tertiary,
        modifier = modifier,
    )
}

@Composable
private fun StatsRow(viewModel: MainViewModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RunningStatTile(
            viewModel = viewModel,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        EnabledStatTile(
            viewModel = viewModel,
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
private fun PlacementCard(viewModel: MainViewModel, compact: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val placement = viewModel.windowPlacement
    DashboardCard(padding = if (compact) PaddingValues(14.dp) else PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Layers,
                size = if (compact) 30.dp else 34.dp,
                container = scheme.surfaceContainer,
                tint = scheme.primary,
            )
            Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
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
        Spacer(Modifier.height(if (compact) 10.dp else 12.dp))
        SegmentedControl(
            options = listOf("记忆窗位", "错位", "居中"),
            selectedIndex = placement.ordinal,
            onSelected = { viewModel.updateWindowPlacement(WindowPlacement.values()[it]) },
        )
        Spacer(Modifier.height(if (compact) 8.dp else 10.dp))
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
private fun RunningWindowsSection(viewModel: MainViewModel, compact: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val windows = viewModel.runningWindows
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
        SectionHeader(title = "运行中的小窗 · ${windows.size}")
        DashboardCard(
            padding = if (compact) {
                PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            } else {
                PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            },
        ) {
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
                    compact = compact,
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
    compact: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val iconSize = if (compact) 36.dp else 40.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .clickable(onClick = onRestore)
            .padding(horizontal = 8.dp, vertical = if (compact) 7.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (app != null) {
            AppIcon(app = app, size = iconSize)
        } else {
            IconBadge(
                icon = Icons.Rounded.Window,
                size = iconSize,
                container = scheme.surfaceContainer,
                tint = scheme.primary,
            )
        }
        Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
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
            modifier = Modifier.size(if (compact) 32.dp else 36.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "关闭 ${window.label}",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(if (compact) 16.dp else 18.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Quick apps
// ---------------------------------------------------------------------------

@Composable
private fun QuickAppsSection(
    viewModel: MainViewModel,
    compact: Boolean,
    twoColumns: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val enabledApps = viewModel.enabledApps
    val loading = enabledApps.isEmpty() && viewModel.appsLoading
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
        SectionHeader(
            title = "快捷应用",
            actionLabel = "管理",
            onAction = { viewModel.selectTab(MainActivity.TAB_APPS) },
        )
        DashboardCard(
            padding = if (compact) {
                PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            } else {
                PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            },
        ) {
            when {
                loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = if (compact) 10.dp else 14.dp),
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
                enabledApps.isEmpty() -> {
                    EmptyQuickApps(
                        onManage = { viewModel.selectTab(MainActivity.TAB_APPS) },
                        compact = compact,
                    )
                }
                else -> {
                    val quickApps = enabledApps.take(4)
                    if (twoColumns) {
                        // A full-width card on large screens lists quick apps in two columns.
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            quickApps.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    pair.forEach { app ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            QuickAppRow(
                                                app = app,
                                                onOpen = { viewModel.openApp(app) },
                                                compact = compact,
                                            )
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        quickApps.forEachIndexed { index, app ->
                            QuickAppRow(
                                app = app,
                                onOpen = { viewModel.openApp(app) },
                                compact = compact,
                            )
                            if (index < quickApps.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    color = scheme.outlineVariant.copy(alpha = 0.55f),
                                )
                            }
                        }
                    }
                    val remaining = enabledApps.size - quickApps.size
                    if (remaining > 0) {
                        Text(
                            text = "还有 $remaining 个快捷应用，去应用库查看全部",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                horizontal = 8.dp,
                                vertical = if (compact) 6.dp else 8.dp,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAppRow(app: MiniApp, onOpen: () -> Unit, compact: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 16.dp else 18.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 8.dp, vertical = if (compact) 7.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app = app, size = if (compact) 38.dp else 42.dp)
        Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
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
private fun EmptyQuickApps(onManage: () -> Unit, compact: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = if (compact) 6.dp else 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Window,
                size = if (compact) 38.dp else 42.dp,
                container = scheme.surfaceContainer,
                tint = scheme.primary,
            )
            Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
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
        Spacer(Modifier.height(if (compact) 10.dp else 12.dp))
        PillButton(
            text = "去应用库挑选",
            onClick = onManage,
            icon = Icons.Rounded.Add,
            modifier = if (compact) {
                Modifier.widthIn(max = 240.dp)
            } else {
                Modifier.fillMaxWidth()
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Small entry cards
// ---------------------------------------------------------------------------

@Composable
private fun WindowParamsCard(
    viewModel: MainViewModel,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val config = viewModel.windowConfig
    DashboardCard(
        modifier = modifier,
        padding = if (compact) PaddingValues(12.dp) else PaddingValues(16.dp),
        onClick = { viewModel.selectTab(MainActivity.TAB_SETTINGS) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Straighten,
                size = if (compact) 28.dp else 32.dp,
                container = scheme.surfaceContainer,
                tint = scheme.primary,
            )
            Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
            Text(
                text = "窗口参数",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(if (compact) 8.dp else 10.dp))
        Text(
            text = "${config.widthPx} × ${config.heightPx}",
            style = if (compact) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.titleMedium
            },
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
}

@Composable
private fun EngineLogsCard(
    viewModel: MainViewModel,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val logLines = remember(viewModel.logs) {
        if (viewModel.logs.isBlank()) 0 else viewModel.logs.count { it == '\n' } + 1
    }
    DashboardCard(
        modifier = modifier,
        padding = if (compact) PaddingValues(12.dp) else PaddingValues(16.dp),
        onClick = { viewModel.selectTab(MainActivity.TAB_LOGS) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Description,
                size = if (compact) 28.dp else 32.dp,
                container = scheme.surfaceContainer,
                tint = scheme.tertiary,
            )
            Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
            Text(
                text = "引擎日志",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(if (compact) 8.dp else 10.dp))
        Text(
            text = shizukuStatusLabel(viewModel.rootlessState),
            style = if (compact) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.titleMedium
            },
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

@Composable
private fun MiniCardsRow(viewModel: MainViewModel, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
    ) {
        WindowParamsCard(
            viewModel = viewModel,
            compact = compact,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        EngineLogsCard(
            viewModel = viewModel,
            compact = compact,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun TipFooter(compact: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = if (compact) 2.dp else 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(if (compact) 14.dp else 15.dp),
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
