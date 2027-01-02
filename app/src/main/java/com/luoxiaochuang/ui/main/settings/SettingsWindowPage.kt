package com.luoxiaochuang.ui.main.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.components.SliderRow
import com.luoxiaochuang.ui.main.MainViewModel
import kotlin.math.roundToInt

@Composable
fun WindowPage(viewModel: MainViewModel, onBack: () -> Unit) {
    val aspectRatio = (viewModel.windowConfig.widthPx.toFloat() /
        viewModel.windowConfig.heightPx.toFloat()).coerceIn(0.35f, 1f)

    SettingsAdaptivePage { layout ->
        SettingsContentColumn(layout = layout) {
            item {
                SettingsSubHeader(
                    title = "小窗参数",
                    onBack = onBack,
                    subtitle = "尺寸、DPI 与窗口预览",
                    compact = layout.wide,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "窗口预览", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        SettingsWindowPreview(
                            aspectRatio = aspectRatio,
                            cornerRadiusDp = viewModel.windowCornerRadiusDp,
                            opacity = viewModel.windowOpacity,
                            layout = layout,
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingNote("预览按当前宽高比例绘制，圆角与不透明度同样会应用到实际小窗。")
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(
                        title = "窗口参数",
                        layout = layout,
                        actionLabel = "恢复默认",
                        onAction = { viewModel.resetWindowPreferences() },
                    )
                    LuoCard(padding = layout.cardPaddingValues()) {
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
                        SettingNote(
                            "尺寸与 DPI 应用于之后打开的小窗，窗口内拖拽缩放会优先使用每应用记忆；" +
                                "高度会自动保持在宽度之上。",
                        )
                    }
                }
            }
        }
    }
}
