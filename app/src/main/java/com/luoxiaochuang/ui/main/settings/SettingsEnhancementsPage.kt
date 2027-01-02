package com.luoxiaochuang.ui.main.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.data.MinimizeMode
import com.luoxiaochuang.data.ScaleMode
import com.luoxiaochuang.data.WindowAction
import com.luoxiaochuang.data.WindowPlacement
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.components.SegmentedControl
import com.luoxiaochuang.ui.components.SliderRow
import com.luoxiaochuang.ui.components.SwitchRow
import com.luoxiaochuang.ui.main.MainViewModel
import kotlin.math.roundToInt

@Composable
fun EnhancementsPage(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onManageNotifyApps: () -> Unit,
) {
    var editingSlot by rememberSaveable { mutableStateOf(-1) }
    var editingBottomDoubleTap by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshNotificationAccess()
        viewModel.refreshBatteryOptimizationStatus()
    }

    SettingsAdaptivePage { layout ->
        SettingsContentColumn(layout = layout) {
            item {
                SettingsSubHeader(
                    title = "增强功能",
                    onBack = onBack,
                    subtitle = "侧边栏、后台保活、通知接管与窗口手势",
                    compact = layout.wide,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "全局侧边栏", layout = layout)
                    SidebarCard(viewModel = viewModel, layout = layout)
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "后台与自启", layout = layout)
                    BackgroundCard(viewModel = viewModel, layout = layout)
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "收起方式", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        SegmentedControl(
                            options = listOf("收起到侧边栏", "变成悬浮球"),
                            selectedIndex = if (viewModel.minimizeMode == MinimizeMode.SIDEBAR) 0 else 1,
                            onSelected = { index ->
                                viewModel.updateMinimizeMode(
                                    if (index == 0) MinimizeMode.SIDEBAR else MinimizeMode.MINI_BALL,
                                )
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        SettingNote(
                            "收起到侧边栏：窗口隐藏但继续运行，可从全局面板重新打开。\n" +
                                "变成悬浮球：窗口收起为可拖动的应用图标球，点击即可恢复。",
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "悬浮球", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        SliderRow(
                            title = "大小",
                            valueLabel = "${viewModel.miniBallSizeDp} dp",
                            value = viewModel.miniBallSizeDp.toFloat(),
                            valueRange = 32f..96f,
                            steps = 15,
                            onValueChange = { viewModel.updateMiniBallSizeDp(it.roundToInt()) },
                        )
                        SliderRow(
                            title = "透明度",
                            valueLabel = "${viewModel.miniBallTransparency} / 10",
                            value = viewModel.miniBallTransparency.toFloat(),
                            valueRange = 0f..10f,
                            steps = 9,
                            onValueChange = { viewModel.updateMiniBallTransparency(it.roundToInt()) },
                        )
                        SettingNote("仅在收起方式为「变成悬浮球」时生效；透明度数值越大越透明。")
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "通知接管", layout = layout)
                    NotificationCard(
                        viewModel = viewModel,
                        onManageNotifyApps = onManageNotifyApps,
                        layout = layout,
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "新窗口位置", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        SegmentedControl(
                            options = listOf("记忆", "错位", "居中"),
                            selectedIndex = when (viewModel.windowPlacement) {
                                WindowPlacement.MEMORY -> 0
                                WindowPlacement.CASCADE -> 1
                                WindowPlacement.CENTER -> 2
                            },
                            onSelected = { index ->
                                viewModel.updateWindowPlacement(
                                    when (index) {
                                        0 -> WindowPlacement.MEMORY
                                        1 -> WindowPlacement.CASCADE
                                        else -> WindowPlacement.CENTER
                                    },
                                )
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        SettingNote(
                            "记忆：优先恢复每个应用上次的位置与大小，第一次打开时错位排列。\n" +
                                "错位：新窗口逐个向右下错开，沿用旧版行为。\n" +
                                "居中：每个新窗口都出现在屏幕中央。",
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "拖拽缩放", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        Text(
                            text = "底栏左点（窗口缩放）",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        SegmentedControl(
                            options = listOf("等比例", "自由"),
                            selectedIndex = if (viewModel.dotScaleMode == ScaleMode.PROPORTIONAL) 0 else 1,
                            onSelected = { index ->
                                viewModel.updateDotScaleMode(
                                    if (index == 0) ScaleMode.PROPORTIONAL else ScaleMode.FREE,
                                )
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                        SettingNote("等比例会锁定宽高比；自由缩放会分别跟随横向与纵向拖动。")
                        Spacer(Modifier.height(4.dp))
                        SettingNote("右点为内容缩放滑杆：上滑放大内容、下滑缩小内容。")
                        Spacer(Modifier.height(10.dp))
                        SoftDivider()
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "侧边角柄",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        SegmentedControl(
                            options = listOf("等比例", "自由"),
                            selectedIndex = if (viewModel.cornerScaleMode == ScaleMode.PROPORTIONAL) 0 else 1,
                            onSelected = { index ->
                                viewModel.updateCornerScaleMode(
                                    if (index == 0) ScaleMode.PROPORTIONAL else ScaleMode.FREE,
                                )
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                        SettingNote("侧边与角落手柄的缩放方式，可与底栏左点分别设置。")
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "窗口手势", layout = layout)
                    LuoCard(padding = layout.actionCardPadding()) {
                        ActionSettingRow(
                            title = "顶栏第一个按钮",
                            description = "小窗顶栏左侧的按钮，点击可更换动作。",
                            action = viewModel.topBarActions.getOrElse(0) { WindowAction.NONE },
                            onClick = { editingSlot = 0 },
                        )
                        SoftDivider()
                        ActionSettingRow(
                            title = "顶栏第二个按钮",
                            description = "小窗顶栏中间的按钮，点击可更换动作。",
                            action = viewModel.topBarActions.getOrElse(1) { WindowAction.NONE },
                            onClick = { editingSlot = 1 },
                        )
                        SoftDivider()
                        ActionSettingRow(
                            title = "顶栏第三个按钮",
                            description = "小窗顶栏右侧的按钮，点击可更换动作。",
                            action = viewModel.topBarActions.getOrElse(2) { WindowAction.NONE },
                            onClick = { editingSlot = 2 },
                        )
                        SoftDivider()
                        ActionSettingRow(
                            title = "底栏双击",
                            description = "双击小窗底栏空白区域时执行的动作。",
                            action = viewModel.bottomDoubleTap,
                            onClick = { editingBottomDoubleTap = true },
                        )
                    }
                }
            }
        }
    }

    if (editingSlot in 0..2) {
        val slot = editingSlot
        ActionPickerDialog(
            title = when (slot) {
                0 -> "顶栏第一个按钮"
                1 -> "顶栏第二个按钮"
                else -> "顶栏第三个按钮"
            },
            selected = viewModel.topBarActions.getOrElse(slot) { WindowAction.NONE },
            onSelect = { action ->
                viewModel.setTopBarAction(slot, action)
                editingSlot = -1
            },
            onDismiss = { editingSlot = -1 },
        )
    }

    if (editingBottomDoubleTap) {
        ActionPickerDialog(
            title = "底栏双击动作",
            selected = viewModel.bottomDoubleTap,
            onSelect = { action ->
                viewModel.setBottomDoubleTapAction(action)
                editingBottomDoubleTap = false
            },
            onDismiss = { editingBottomDoubleTap = false },
        )
    }
}

@Composable
private fun SidebarCard(viewModel: MainViewModel, layout: SettingsLayout) {
    LuoCard(padding = layout.cardPaddingValues()) {
        SwitchRow(
            title = "全局侧边栏",
            description = "在所有应用上方显示一根贴边手柄，随时呼出小窗面板。",
            checked = viewModel.sidebarEnabled,
            onCheckedChange = { viewModel.updateSidebarEnabled(it) },
        )
        SettingNote("手柄贴边吸附；未授予悬浮窗权限时不会显示。")
        if (!viewModel.overlayGranted) {
            Spacer(Modifier.height(10.dp))
            OverlayPermissionNotice(onRequest = { viewModel.requestOverlayPermission() })
        }
        if (viewModel.sidebarEnabled) {
            Spacer(Modifier.height(10.dp))
            SoftDivider()
            Spacer(Modifier.height(10.dp))
            Text(
                text = "侧边位置",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(8.dp))
            SegmentedControl(
                options = listOf("左侧", "右侧"),
                selectedIndex = if (viewModel.sidebarSide < 0) 0 else 1,
                onSelected = { index -> viewModel.updateSidebarSide(if (index == 0) -1 else 1) },
            )
            Spacer(Modifier.height(10.dp))
            SliderRow(
                title = "长度",
                valueLabel = "${viewModel.sidebarLengthDp} dp",
                value = viewModel.sidebarLengthDp.toFloat(),
                valueRange = 24f..480f,
                onValueChange = { viewModel.updateSidebarLengthDp(it.roundToInt()) },
            )
            SliderRow(
                title = "宽度",
                valueLabel = "${viewModel.sidebarWidthDp} dp",
                value = viewModel.sidebarWidthDp.toFloat(),
                valueRange = 2f..48f,
                onValueChange = { viewModel.updateSidebarWidthDp(it.roundToInt()) },
            )
            SliderRow(
                title = "X偏移",
                valueLabel = "${viewModel.sidebarPosXDp} dp",
                value = viewModel.sidebarPosXDp.toFloat(),
                valueRange = 0f..240f,
                onValueChange = { viewModel.updateSidebarPosXDp(it.roundToInt()) },
            )
            SliderRow(
                title = "Y偏移",
                valueLabel = "${viewModel.sidebarPosYDp} dp",
                value = viewModel.sidebarPosYDp.toFloat(),
                valueRange = -480f..480f,
                onValueChange = { viewModel.updateSidebarPosYDp(it.roundToInt()) },
            )
            SliderRow(
                title = "透明度",
                valueLabel = "${viewModel.sidebarTransparency} / 10",
                value = viewModel.sidebarTransparency.toFloat(),
                valueRange = 0f..10f,
                steps = 9,
                onValueChange = { viewModel.updateSidebarTransparency(it.roundToInt()) },
            )
            SettingNote("透明度数值越大，手柄越透明。")
            Spacer(Modifier.height(8.dp))
            SoftDivider()
            SwitchRow(
                title = "锁定X",
                description = "锁定水平位置，避免横向误拖动。",
                checked = viewModel.sidebarLockX,
                onCheckedChange = { viewModel.updateSidebarLockX(it) },
            )
            SwitchRow(
                title = "锁定Y",
                description = "锁定垂直位置，避免上下误拖动。",
                checked = viewModel.sidebarLockY,
                onCheckedChange = { viewModel.updateSidebarLockY(it) },
            )
        }
    }
}

@Composable
private fun BackgroundCard(viewModel: MainViewModel, layout: SettingsLayout) {
    val scheme = MaterialTheme.colorScheme
    val batteryIgnored = viewModel.batteryOptimizationIgnored
    LuoCard(padding = layout.cardPaddingValues()) {
        SwitchRow(
            title = "开机自启动",
            description = "设备重启后自动恢复后台服务（需要系统允许自启动）。",
            checked = viewModel.bootAutoStart,
            onCheckedChange = { viewModel.updateBootAutoStart(it) },
        )
        SoftDivider()
        SwitchRow(
            title = "后台保持运行",
            description = "用前台服务保持侧边栏与通知接管存活，降低被系统清理的概率。",
            checked = viewModel.keepAlive,
            onCheckedChange = { viewModel.updateKeepAlive(it) },
        )
        SettingNote("开启后会显示常驻通知；Android 13 及以上需要允许通知权限。")
        SoftDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(good = batteryIgnored)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "电池优化",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(2.dp))
                SettingNote(
                    if (batteryIgnored) {
                        "已加入电池优化白名单，系统不会因为省电策略限制后台服务。"
                    } else {
                        "未加入白名单：系统可能在息屏或后台时暂停侧边栏与通知接管。"
                    },
                )
            }
            Text(
                text = if (batteryIgnored) "已忽略" else "未设置",
                style = MaterialTheme.typography.labelMedium,
                color = if (batteryIgnored) scheme.primary else scheme.error,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = { viewModel.requestIgnoreBatteryOptimization() },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("忽略电池优化")
            }
            TextButton(onClick = { viewModel.refreshBatteryOptimizationStatus() }) {
                Text("重新检测")
            }
        }
        SoftDivider()
        SettingNote(
            "开机自启与后台保活都受系统策略限制：需要允许常驻通知（Android 13+ 通知权限），" +
                "部分 ROM（如 MIUI、ColorOS、OriginOS）还要求在系统「自启动管理」中手动放行落·小窗，" +
                "否则重启后可能不会自动启动。",
        )
    }
}

@Composable
private fun NotificationCard(
    viewModel: MainViewModel,
    onManageNotifyApps: () -> Unit,
    layout: SettingsLayout,
) {
    val scheme = MaterialTheme.colorScheme
    val granted = viewModel.notificationAccessGranted
    LuoCard(padding = layout.cardPaddingValues()) {
        SwitchRow(
            title = "通知接管",
            description = "收到选定应用的通知时，自动把对应应用打开成小窗。",
            checked = viewModel.notifyTakeover,
            onCheckedChange = { viewModel.setNotifyTakeoverEnabled(it) },
        )
        SoftDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(good = granted)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "通知使用权",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(2.dp))
                SettingNote(if (granted) "已授权，通知接管可以生效。" else "未授权，通知接管不会生效。")
            }
            Text(
                text = if (granted) "已授权" else "未授权",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) scheme.primary else scheme.error,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = { viewModel.openNotificationAccessSettings() },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("打开通知使用权")
            }
            TextButton(onClick = { viewModel.refreshNotificationAccess() }) {
                Text("重新检测")
            }
        }
        SoftDivider()
        SettingEntry(
            icon = Icons.Rounded.Notifications,
            title = "管理接管应用",
            subtitle = "已选择 ${viewModel.notifyPackages.size} 个应用",
            onClick = onManageNotifyApps,
        )
    }
}

@Composable
private fun OverlayPermissionNotice(onRequest: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = scheme.errorContainer.copy(alpha = 0.6f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = scheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "尚未授予悬浮窗权限",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onErrorContainer,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "全局侧边栏与悬浮小窗都需要「显示在其他应用上层」权限。",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onErrorContainer.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(
                onClick = onRequest,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("授予悬浮窗权限")
            }
        }
    }
}
