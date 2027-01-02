package com.luoxiaochuang.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.LuoBreakpoints
import com.luoxiaochuang.ui.components.LuoCircleButton
import com.luoxiaochuang.ui.components.PillButton
import com.luoxiaochuang.ui.components.ScreenHeader
import com.luoxiaochuang.ui.theme.LuoSuccess

private val LogErrorMarkers = listOf("error", "exception", "failed", "failure", "失败", "错误")
private val LogWarningMarkers = listOf("warn", "warning", "警告")

/**
 * FlClash-style log viewer: title bar with a round refresh action, capsule
 * export/clear actions and a rounded terminal card with monospaced, selectable
 * output. Errors are tinted so failures stand out without losing plain text.
 * On tablets the page is centred, limited in width and tightened up.
 */
@Composable
fun LogsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }
    val logs = viewModel.logs
    val lineCount = remember(logs) {
        if (logs.isBlank()) 0 else logs.count { it == '\n' } + 1
    }
    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) viewModel.exportLogs(context, uri)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val expanded = maxWidth >= LuoBreakpoints.EXPANDED_MIN_WIDTH_DP.dp
        val tablet = maxWidth >= LuoBreakpoints.MEDIUM_MIN_WIDTH_DP.dp
        val contentModifier = when {
            expanded -> Modifier
                .widthIn(max = LuoBreakpoints.LOGS_MAX_WIDTH_DP.dp)
                .fillMaxSize()
            tablet -> Modifier
                .widthIn(max = LuoBreakpoints.LOGS_MEDIUM_MAX_WIDTH_DP.dp)
                .fillMaxSize()
            else -> Modifier.fillMaxSize()
        }

        Column(
            modifier = contentModifier.padding(horizontal = if (tablet) 24.dp else 20.dp),
        ) {
            ScreenHeader(
                title = "运行日志",
                subtitle = "免root 引擎的启动命令与运行输出",
                trailing = {
                    LuoCircleButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新日志",
                        onClick = { viewModel.refreshLogs() },
                        size = if (tablet) 38.dp else 44.dp,
                    )
                },
            )

            Spacer(Modifier.height(if (tablet) 10.dp else 14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (tablet) 6.dp else 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (logs.isNotBlank()) {
                                    LuoSuccess
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                            ),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (logs.isBlank()) "暂无输出" else "$lineCount 行",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                PillButton(
                    text = "导出",
                    onClick = { saveLauncher.launch("luo-xiaochuang-log.txt") },
                    icon = Icons.Rounded.Save,
                    enabled = logs.isNotBlank(),
                    tonal = true,
                )
                PillButton(
                    text = "清空",
                    onClick = { showClearDialog = true },
                    icon = Icons.Rounded.DeleteOutline,
                    enabled = logs.isNotBlank(),
                    tonal = true,
                )
            }

            Spacer(Modifier.height(if (tablet) 8.dp else 12.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = if (tablet) 108.dp else 116.dp),
                shape = RoundedCornerShape(if (tablet) 22.dp else 26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (tablet) 14.dp else 16.dp,
                                vertical = if (tablet) 10.dp else 12.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.Terminal,
                            size = if (tablet) 28.dp else 30.dp,
                            container = MaterialTheme.colorScheme.surfaceContainer,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(if (tablet) 6.dp else 8.dp))
                        Text(
                            text = "引擎输出",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "$lineCount 行",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    when {
                        logs.isBlank() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(if (tablet) 24.dp else 28.dp),
                                ) {
                                    IconBadge(
                                        icon = Icons.Rounded.Terminal,
                                        size = if (tablet) 46.dp else 52.dp,
                                        container = MaterialTheme.colorScheme.surfaceContainer,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(if (tablet) 10.dp else 12.dp))
                                    Text("暂无日志", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "完成 Shizuku 授权或打开小窗后，命令与输出会出现在这里。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        else -> {
                            SelectionContainer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(if (tablet) 14.dp else 16.dp),
                                ) {
                                    Text(
                                        text = rememberLogText(logs),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = if (tablet) 11.sp else 11.5.sp,
                                        lineHeight = if (tablet) 16.sp else 17.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text("清空运行日志？") },
            text = { Text("清空后无法恢复，当前免root 引擎日志会被全部删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        viewModel.clearLogs()
                    },
                ) {
                    Text("清空")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            },
        )
    }
}

/** Builds the selectable log text, tinting lines that look like errors/warnings. */
@Composable
private fun rememberLogText(logs: String): AnnotatedString {
    val scheme = MaterialTheme.colorScheme
    val errorColor = scheme.error
    val warningColor = scheme.tertiary
    val normalColor = scheme.onSurfaceVariant
    return remember(logs, errorColor, warningColor, normalColor) {
        buildAnnotatedString {
            logs.lines().forEach { line ->
                val lower = line.lowercase()
                val color = when {
                    LogErrorMarkers.any { lower.contains(it) } -> errorColor
                    LogWarningMarkers.any { lower.contains(it) } -> warningColor
                    else -> normalColor
                }
                withStyle(SpanStyle(color = color)) { append(line) }
                append('\n')
            }
        }
    }
}
