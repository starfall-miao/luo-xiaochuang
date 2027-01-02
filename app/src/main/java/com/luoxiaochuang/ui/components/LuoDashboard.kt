package com.luoxiaochuang.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luoxiaochuang.ui.theme.LuoSuccess

/**
 * FlClash-style dashboard widgets layered on top of [LuoComponents].
 * They only depend on the Material 3 theme, so they follow light/dark,
 * seed-colour, dynamic-colour and pure-black modes automatically.
 */

/**
 * Large rounded card used across the dashboard, app library and logs.
 * When [onClick] is set the whole card becomes clickable.
 */
@Composable
fun DashboardCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    padding: PaddingValues = luoDashboardCardPadding(),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tablet = isLuoTabletWindow()
    val shape = RoundedCornerShape(if (tablet) 20.dp else 24.dp)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color,
            border = border,
        ) {
            Column(modifier = Modifier.padding(padding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            border = border,
        ) {
            Column(modifier = Modifier.padding(padding), content = content)
        }
    }
}

/** A [DashboardCard] with an optional title row and a "管理"-style text action. */
@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tablet = isLuoTabletWindow()
    DashboardCard(modifier = modifier) {
        if (title != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (actionLabel != null && onAction != null) {
                    TextButton(
                        onClick = onAction,
                        contentPadding = PaddingValues(
                            horizontal = if (tablet) 6.dp else 8.dp,
                            vertical = 2.dp,
                        ),
                    ) {
                        Text(
                            text = actionLabel,
                            style = if (tablet) {
                                MaterialTheme.typography.labelMedium
                            } else {
                                MaterialTheme.typography.labelLarge
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(if (tablet) 8.dp else 10.dp))
        }
        content()
    }
}

/**
 * A settings / navigation entry: icon badge, title, optional subtitle and a
 * trailing chevron (or custom trailing content).
 */
@Composable
fun SettingEntryRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val tablet = isLuoTabletWindow()
    val alpha = if (enabled) 1f else 0.45f
    val base = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }
    Row(
        modifier = base.padding(
            horizontal = if (tablet) 12.dp else 14.dp,
            vertical = if (tablet) 10.dp else 12.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = icon,
            size = if (tablet) 34.dp else 38.dp,
            container = container,
            tint = tint.copy(alpha = alpha),
        )
        Spacer(Modifier.width(if (tablet) 10.dp else 12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface.copy(alpha = alpha),
            )
            if (subtitle != null) {
                Spacer(Modifier.height(if (tablet) 1.dp else 2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant.copy(alpha = alpha),
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = alpha),
                modifier = Modifier.size(if (tablet) 18.dp else 20.dp),
            )
        }
    }
}

/** Filled or tonal capsule button used for primary actions in cards. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    tonal: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val tablet = isLuoTabletWindow()
    val container = when {
        !enabled -> scheme.surfaceContainerHigh
        tonal -> scheme.primaryContainer
        else -> scheme.primary
    }
    val content = when {
        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.6f)
        tonal -> scheme.onPrimaryContainer
        else -> scheme.onPrimary
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = CircleShape,
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (tablet) 12.dp else 14.dp,
                vertical = if (tablet) 7.dp else 8.dp,
            ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(if (tablet) 15.dp else 16.dp),
                )
                Spacer(Modifier.width(if (tablet) 5.dp else 6.dp))
            }
            Text(
                text = text,
                style = if (tablet) {
                    MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                } else {
                    MaterialTheme.typography.labelLarge
                },
                color = content,
                maxLines = 1,
            )
        }
    }
}

/** Round accent button used in the page headers. */
@Composable
fun LuoCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    size: Dp = 44.dp,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (enabled) {
            contentColor
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(size * 0.46f),
            )
        }
    }
}

/** Selectable colour swatch used by the personalisation settings. */
@Composable
fun ColorDot(
    color: Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    size: Dp = 34.dp,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val base = modifier
        .size(size)
        .clip(CircleShape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    Box(modifier = base, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .border(
                    width = 2.dp,
                    color = if (selected) scheme.primary else Color.Transparent,
                    shape = CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .size(size - 8.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "已选择",
                    tint = if (color.luminance() > 0.5f) Color(0xFF1B1B1F) else Color.White,
                    modifier = Modifier.size(size * 0.36f),
                )
            }
        }
    }
}

/**
 * Lightweight decorative sparkline (or real trend line) for statistic tiles.
 * [values] must contain at least two points to draw anything.
 */
@Composable
fun MiniSparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    fill: Boolean = true,
    strokeWidth: Dp = 1.6.dp,
) {
    val fillBrush = Brush.verticalGradient(
        listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0f)),
    )
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minValue = values.minOrNull() ?: 0f
        val maxValue = values.maxOrNull() ?: 1f
        val span = (maxValue - minValue).takeIf { it > 0.0001f } ?: 1f
        val width = size.width
        val height = size.height
        val pad = strokeWidth.toPx()
        val usable = (height - pad * 2f).coerceAtLeast(1f)
        val points = values.mapIndexed { index, value ->
            val x = width * index / (values.size - 1).toFloat()
            val y = pad + usable * (1f - (value - minValue) / span)
            Offset(x, y)
        }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val previous = points[i - 1]
                val current = points[i]
                val midX = (previous.x + current.x) / 2f
                cubicTo(midX, previous.y, midX, current.y, current.x, current.y)
            }
        }
        if (fill) {
            val area = Path().apply {
                addPath(line)
                lineTo(width, height)
                lineTo(0f, height)
                close()
            }
            drawPath(area, brush = fillBrush)
        }
        drawPath(
            path = line,
            color = color,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/** Small nested block showing a label and a value (optionally with a status dot). */
@Composable
fun InfoTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    good: Boolean? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val scheme = MaterialTheme.colorScheme
    val tablet = isLuoTabletWindow()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (tablet) 14.dp else 16.dp))
            .background(container)
            .padding(
                horizontal = if (tablet) 10.dp else 12.dp,
                vertical = if (tablet) 8.dp else 10.dp,
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(if (tablet) 13.dp else 14.dp),
                )
                Spacer(Modifier.width(if (tablet) 4.dp else 5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(if (tablet) 3.dp else 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (good != null) {
                Box(
                    modifier = Modifier
                        .size(if (tablet) 5.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (good) LuoSuccess else scheme.error),
                )
                Spacer(Modifier.width(if (tablet) 5.dp else 6.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (caption != null) {
            Spacer(Modifier.height(if (tablet) 1.dp else 2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Rounded linear progress bar. */
@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    height: Dp = 6.dp,
) {
    val fraction = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/** Material switch with one consistent FlClash-like look across the app. */
@Composable
fun LuoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = scheme.onPrimary,
            checkedTrackColor = scheme.primary,
            checkedBorderColor = Color.Transparent,
            checkedIconColor = scheme.primary,
            uncheckedThumbColor = scheme.outline,
            uncheckedTrackColor = scheme.surfaceContainerHighest,
            uncheckedBorderColor = Color.Transparent,
            uncheckedIconColor = Color.Transparent,
            disabledCheckedThumbColor = scheme.onSurface.copy(alpha = 0.38f),
            disabledCheckedTrackColor = scheme.surfaceContainerHighest,
            disabledCheckedBorderColor = Color.Transparent,
            disabledCheckedIconColor = scheme.onSurface.copy(alpha = 0.38f),
            disabledUncheckedThumbColor = scheme.outline.copy(alpha = 0.4f),
            disabledUncheckedTrackColor = scheme.surfaceContainerHigh,
            disabledUncheckedBorderColor = Color.Transparent,
            disabledUncheckedIconColor = Color.Transparent,
        ),
    )
}

/**
 * Statistic card: small label row, big bold value with optional unit, an
 * optional sparkline and a caption. Pair two of these in a weighted row.
 */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    caption: String? = null,
    icon: ImageVector? = null,
    sparkline: List<Float> = emptyList(),
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val scheme = MaterialTheme.colorScheme
    val tablet = isLuoTabletWindow()
    DashboardCard(
        modifier = modifier,
        padding = if (tablet) PaddingValues(12.dp) else PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                IconBadge(
                    icon = icon,
                    size = if (tablet) 26.dp else 30.dp,
                    container = scheme.surfaceContainer,
                    tint = accent,
                )
                Spacer(Modifier.width(if (tablet) 7.dp else 8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(if (tablet) 8.dp else 10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = if (tablet) {
                    MaterialTheme.typography.headlineSmall
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1,
            )
            if (unit != null) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = if (tablet) 3.dp else 4.dp),
                )
            }
        }
        if (sparkline.size >= 2) {
            Spacer(Modifier.height(if (tablet) 6.dp else 8.dp))
            MiniSparkline(
                values = sparkline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (tablet) 22.dp else 26.dp),
                color = accent,
            )
        }
        if (caption != null) {
            Spacer(Modifier.height(if (tablet) 4.dp else 6.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
