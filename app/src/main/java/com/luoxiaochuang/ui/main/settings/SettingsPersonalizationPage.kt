package com.luoxiaochuang.ui.main.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.data.ThemeMode
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.components.SegmentedControl
import com.luoxiaochuang.ui.components.SliderRow
import com.luoxiaochuang.ui.components.SwitchRow
import com.luoxiaochuang.ui.main.MainViewModel
import kotlin.math.roundToInt

@Composable
fun PersonalizationPage(viewModel: MainViewModel, onBack: () -> Unit) {
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val themeModeIndex = when (viewModel.themeMode) {
        ThemeMode.SYSTEM -> 0
        ThemeMode.LIGHT -> 1
        ThemeMode.DARK -> 2
    }
    val aspectRatio = (viewModel.windowConfig.widthPx.toFloat() /
        viewModel.windowConfig.heightPx.toFloat()).coerceIn(0.35f, 1f)

    SettingsAdaptivePage { layout ->
        SettingsContentColumn(layout = layout) {
            item {
                SettingsSubHeader(
                    title = "个性化设置",
                    onBack = onBack,
                    subtitle = "主题、导航与小窗外观",
                    compact = layout.wide,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "预览", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        SettingsWindowPreview(
                            aspectRatio = aspectRatio,
                            cornerRadiusDp = viewModel.windowCornerRadiusDp,
                            opacity = viewModel.windowOpacity,
                            layout = layout,
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingNote("预览会随小窗圆角与不透明度实时变化。")
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "主题", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        Text(
                            text = "主题模式",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        SegmentedControl(
                            options = listOf("跟随系统", "浅色", "深色"),
                            selectedIndex = themeModeIndex,
                            onSelected = { index ->
                                viewModel.changeThemeMode(
                                    when (index) {
                                        0 -> ThemeMode.SYSTEM
                                        1 -> ThemeMode.LIGHT
                                        else -> ThemeMode.DARK
                                    },
                                )
                            },
                        )
                        Spacer(Modifier.height(4.dp))
                        SoftDivider()
                        SwitchRow(
                            title = "动态取色",
                            description = if (dynamicSupported) {
                                if (viewModel.dynamicColor) {
                                    "正在使用壁纸取色，自定义主题色暂不生效。"
                                } else {
                                    "跟随壁纸取色，让界面和系统更搭。"
                                }
                            } else {
                                "动态取色需要 Android 12 及以上，当前系统不支持。"
                            },
                            checked = viewModel.dynamicColor,
                            enabled = dynamicSupported,
                            onCheckedChange = { viewModel.changeDynamicColor(it) },
                        )
                        SoftDivider()
                        Text(
                            text = "主题色",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(10.dp))
                        ColorSwatchRow(
                            selectedColor = viewModel.themeColor,
                            onSelect = { viewModel.changeThemeColor(it) },
                        )
                        Spacer(Modifier.height(8.dp))
                        SettingNote(
                            if (viewModel.dynamicColor && dynamicSupported) {
                                "已开启动态取色，自定义主题色暂不生效；点选任一色点会关闭动态取色。"
                            } else {
                                "选择一款喜欢的强调色，按钮与高亮会跟随变化。"
                            },
                        )
                        SoftDivider()
                        SwitchRow(
                            title = "纯黑模式",
                            description = "深色模式下使用纯黑背景，OLED 屏幕更省电。",
                            checked = viewModel.pureBlack,
                            onCheckedChange = { viewModel.changePureBlack(it) },
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "导航与窗口", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        Text(
                            text = "底部导航样式",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        SegmentedControl(
                            options = listOf("悬浮", "贴底"),
                            selectedIndex = if (viewModel.floatingNavBar) 0 else 1,
                            onSelected = { viewModel.changeFloatingNavBar(it == 0) },
                        )
                        Spacer(Modifier.height(8.dp))
                        SettingNote("悬浮：底部导航以悬浮胶囊显示；贴底：导航栏贴合屏幕底部。")
                        Spacer(Modifier.height(10.dp))
                        SoftDivider()
                        Spacer(Modifier.height(8.dp))
                        SliderRow(
                            title = "小窗圆角",
                            valueLabel = "${viewModel.windowCornerRadiusDp} dp",
                            value = viewModel.windowCornerRadiusDp.toFloat(),
                            valueRange = 0f..36f,
                            onValueChange = { viewModel.updateWindowCornerRadiusDp(it.roundToInt()) },
                        )
                        Spacer(Modifier.height(4.dp))
                        SliderRow(
                            title = "小窗不透明度",
                            valueLabel = "${(viewModel.windowOpacity * 100f).roundToInt()}%",
                            value = viewModel.windowOpacity,
                            valueRange = 0.4f..1f,
                            onValueChange = { viewModel.updateWindowOpacity(it) },
                        )
                        Spacer(Modifier.height(2.dp))
                        SettingNote("不透明度越低，小窗越通透；40% 是当前允许的最小值。")
                    }
                }
            }
        }
    }
}
