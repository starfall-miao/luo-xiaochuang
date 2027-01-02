package com.luoxiaochuang.ui.main.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.BuildConfig
import com.luoxiaochuang.ui.components.BrandMark
import com.luoxiaochuang.ui.components.GUIDE_URL
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.LuoCard
import com.luoxiaochuang.ui.components.REPOSITORY_URL
import com.luoxiaochuang.ui.components.SHIZUKU_URL
import com.luoxiaochuang.ui.components.openExternalUrl
import com.luoxiaochuang.ui.theme.LuoCoral
import com.luoxiaochuang.ui.theme.LuoIris

@Composable
fun AboutPage(onBack: () -> Unit) {
    SettingsAdaptivePage { layout ->
        SettingsContentColumn(layout = layout) {
            item {
                SettingsSubHeader(
                    title = "关于",
                    onBack = onBack,
                    subtitle = "版本与免root 说明",
                    compact = layout.wide,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "应用信息", layout = layout)
                    AboutCard(layout = layout)
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.groupSpacing)) {
                    SettingsSectionHeader(title = "免root 说明", layout = layout)
                    RootlessNotesCard(layout = layout)
                }
            }
        }
    }
}

@Composable
private fun RootlessNotesCard(layout: SettingsLayout) {
    val context = LocalContext.current
    LuoCard(padding = layout.cardPaddingValues()) {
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
private fun AboutCard(layout: SettingsLayout) {
    val context = LocalContext.current
    LuoCard(padding = layout.cardPaddingValues()) {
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
