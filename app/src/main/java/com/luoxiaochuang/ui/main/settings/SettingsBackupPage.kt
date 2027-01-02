package com.luoxiaochuang.ui.main.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.main.MainViewModel

@Composable
fun BackupPage(viewModel: MainViewModel, onBack: () -> Unit) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(viewModel::exportSettings) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::importSettings) }

    SettingsAdaptivePage { layout ->
        SettingsContentColumn(layout = layout) {
            item {
                SettingsSubHeader(
                    title = "备份与恢复",
                    onBack = onBack,
                    subtitle = "导出、导入或恢复默认设置",
                    compact = layout.wide,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "备份数据", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        SettingNote(
                            "备份文件包含主题、小窗、增强功能、全局侧边栏、通知接管设置和快捷应用列表；" +
                                "不包含每次小窗的位置记忆。",
                        )
                        Spacer(Modifier.height(14.dp))
                        FilledTonalButton(
                            onClick = { exportLauncher.launch("luo-xiaochuang-settings.json") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("导出设置")
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(
                                    arrayOf("application/json", "application/octet-stream", "*/*"),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("导入设置")
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingNote(
                            "导出时会建议文件名 luo-xiaochuang-settings.json；" +
                                "导入会覆盖当前设置并替换快捷应用列表。",
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "恢复默认", layout = layout)
                    LuoCard(padding = layout.cardPaddingValues()) {
                        SettingNote(
                            "恢复默认会重置全部设置并清除每次小窗的位置记忆；" +
                                "快捷应用列表会保留。此操作不可撤销。",
                        )
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = { confirmReset = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Text("恢复默认设置")
                        }
                    }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("恢复默认设置？") },
            text = {
                Text("将重置全部设置并清除每次小窗的位置记忆，快捷应用列表会保留。此操作不可撤销。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetAllSettings()
                        confirmReset = false
                    },
                ) {
                    Text(
                        text = "恢复默认",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("取消")
                }
            },
        )
    }
}
