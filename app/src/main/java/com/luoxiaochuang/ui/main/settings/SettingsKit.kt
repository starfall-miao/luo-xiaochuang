package com.luoxiaochuang.ui.main.settings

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.data.WindowAction
import com.luoxiaochuang.ui.components.IconBadge
import com.luoxiaochuang.ui.components.ScreenHeader
import com.luoxiaochuang.ui.components.SectionHeader

/**
 * Shared building blocks for the settings sub pages. These intentionally live outside
 * LuoComponents.kt so the settings redesign can evolve without touching shared components.
 */

/**
 * Responsive metrics for the settings pages. Phones keep the original spacing, while
 * tablets (>= 600dp) center the content at a readable width with tighter paddings,
 * smaller headings and a shorter window preview.
 */
data class SettingsLayout(
    val wide: Boolean,
    val maxContentWidth: Dp,
    val horizontalPadding: Dp,
    val topPadding: Dp,
    val bottomPadding: Dp,
    val sectionSpacing: Dp,
    val groupSpacing: Dp,
    val rowSpacing: Dp,
    val cardPadding: Dp,
    val previewHeight: Dp,
) {
    fun cardPaddingValues(): PaddingValues = PaddingValues(cardPadding)

    fun entryCardPadding(): PaddingValues = PaddingValues(
        horizontal = if (wide) 10.dp else 14.dp,
        vertical = if (wide) 2.dp else 4.dp,
    )

    fun actionCardPadding(): PaddingValues = PaddingValues(
        horizontal = cardPadding,
        vertical = if (wide) 4.dp else 6.dp,
    )
}

private val PhoneSettingsLayout = SettingsLayout(
    wide = false,
    maxContentWidth = 760.dp,
    horizontalPadding = 20.dp,
    topPadding = 8.dp,
    bottomPadding = 124.dp,
    sectionSpacing = 18.dp,
    groupSpacing = 10.dp,
    rowSpacing = 8.dp,
    cardPadding = 18.dp,
    previewHeight = 176.dp,
)

private val WideSettingsLayout = SettingsLayout(
    wide = true,
    maxContentWidth = 760.dp,
    horizontalPadding = 16.dp,
    topPadding = 4.dp,
    bottomPadding = 104.dp,
    sectionSpacing = 14.dp,
    groupSpacing = 8.dp,
    rowSpacing = 6.dp,
    cardPadding = 14.dp,
    previewHeight = 140.dp,
)

@Composable
fun rememberSettingsLayout(): SettingsLayout {
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    return if (wide) WideSettingsLayout else PhoneSettingsLayout
}

/**
 * Centers the page content and limits it to [SettingsLayout.maxContentWidth] on tablets.
 * The page background still spans the whole window.
 */
@Composable
fun SettingsAdaptivePage(content: @Composable (SettingsLayout) -> Unit) {
    val layout = rememberSettingsLayout()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        content(layout)
    }
}

/** Scrollable, width-limited column shared by the settings home and every sub page. */
@Composable
fun SettingsContentColumn(
    layout: SettingsLayout,
    topPadding: Dp = 0.dp,
    spacing: Dp = layout.sectionSpacing,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .widthIn(max = layout.maxContentWidth)
            .fillMaxSize(),
        contentPadding = PaddingValues(
            start = layout.horizontalPadding,
            end = layout.horizontalPadding,
            top = topPadding,
            bottom = layout.bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Home header: the shared ScreenHeader on phones, a denser variant on tablets. */
@Composable
fun SettingsPageHeader(
    title: String,
    subtitle: String,
    layout: SettingsLayout,
) {
    if (!layout.wide) {
        ScreenHeader(title = title, subtitle = subtitle)
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.size(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Section title: the shared SectionHeader on phones, a denser variant on tablets. */
@Composable
fun SettingsSectionHeader(
    title: String,
    layout: SettingsLayout,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    if (!layout.wide) {
        SectionHeader(title = title, actionLabel = actionLabel, onAction = onAction)
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsSubHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    compact: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (compact) 0.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 2.dp, end = 8.dp),
        ) {
            Text(
                text = title,
                style = if (compact) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                fontWeight = if (compact) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.size(if (compact) 1.dp else 3.dp))
                Text(
                    text = subtitle,
                    style = if (compact) {
                        MaterialTheme.typography.bodySmall
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A tappable entry with an icon badge, title, subtitle and trailing chevron. */
@Composable
fun SettingEntry(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = icon,
            size = 38.dp,
            container = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.size(2.dp))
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

/** A row that shows the action bound to a window button and opens a picker on tap. */
@Composable
fun ActionSettingRow(
    title: String,
    description: String,
    action: WindowAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = scheme.primaryContainer.copy(alpha = 0.72f),
        ) {
            Text(
                text = windowActionLabel(action),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SoftDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(vertical = 2.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
    )
}

@Composable
fun SettingNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
fun StatusDot(good: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (good) scheme.primary else scheme.error),
    )
}

fun windowActionLabel(action: WindowAction): String = when (action) {
    WindowAction.CLOSE -> "关闭"
    WindowAction.FULL_SCREEN -> "全屏"
    WindowAction.MINIMIZE -> "收起"
    WindowAction.BACK -> "返回"
    WindowAction.SCREENSHOT -> "截屏"
    WindowAction.ROTATE -> "旋转小窗"
    WindowAction.CENTER -> "移到屏幕中心"
    WindowAction.NONE -> "无"
}

/** Single-select dialog for the window button actions. */
@Composable
fun ActionPickerDialog(
    title: String,
    selected: WindowAction,
    onSelect: (WindowAction) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                WindowAction.values().forEach { action ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(action) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = action == selected, onClick = null)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = windowActionLabel(action),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

/** FlClash-style accent presets: red, blue, purple, pink, orange, yellow, green, grey, violet. */
val ThemeColorPresets: List<Int> = listOf(
    0xFFF44847.toInt(),
    0xFF007AFF.toInt(),
    0xFFCB30E0.toInt(),
    0xFFFF2D55.toInt(),
    0xFFFF8D28.toInt(),
    0xFFFFCC00.toInt(),
    0xFF34C759.toInt(),
    0xFF8E8E93.toInt(),
    0xFF6C5CE7.toInt(),
)

@Composable
fun ColorSwatchRow(
    selectedColor: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemeColorPresets.forEach { argb ->
            val selected = selectedColor == argb
            val swatch = Color(argb)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .then(
                        if (selected) {
                            Modifier.border(2.dp, scheme.primary, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(argb) }
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(swatch),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "已选择",
                        tint = if (swatch.luminance() > 0.55f) Color.Black else Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}
