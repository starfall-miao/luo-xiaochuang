package com.luoxiaochuang.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import com.luoxiaochuang.data.MiniApp
import com.luoxiaochuang.ui.theme.LuoSuccess

/**
 * Shared building blocks of the FlClash-style UI. The public signatures here are
 * relied on by the settings screen as well, so new behaviour is only ever added
 * through new parameters with defaults.
 */

@Composable
fun LuoCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    padding: PaddingValues = luoCardPadding(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val tablet = isLuoTabletWindow()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (tablet) 22.dp else 26.dp),
        color = color,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val scheme = MaterialTheme.colorScheme
    val accent = Brush.linearGradient(
        listOf(scheme.primary, scheme.tertiary.copy(alpha = 0.92f)),
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(accent),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Window,
            contentDescription = null,
            tint = scheme.onPrimary,
            modifier = Modifier.size(size * 0.54f),
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val tablet = isLuoTabletWindow()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = if (tablet) 6.dp else 12.dp,
                bottom = if (tablet) 0.dp else 2.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (tablet) {
                    MaterialTheme.typography.headlineMedium
                } else {
                    MaterialTheme.typography.headlineLarge
                },
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.size(if (tablet) 1.dp else 3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing()
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val tablet = isLuoTabletWindow()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (tablet) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = if (tablet) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.titleLarge
            },
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(
                    horizontal = if (tablet) 8.dp else 10.dp,
                    vertical = if (tablet) 2.dp else 4.dp,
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
}

@Composable
fun StatusPill(text: String, active: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val tablet = isLuoTabletWindow()
    val dark = scheme.background.luminance() < 0.5f
    val container = if (active) {
        LuoSuccess.copy(alpha = if (dark) 0.20f else 0.16f)
    } else {
        scheme.surfaceContainerHigh
    }
    val content = if (active) {
        if (dark) Color(0xFF7BE397) else Color(0xFF177A34)
    } else {
        scheme.onSurfaceVariant
    }
    val dot = if (active) LuoSuccess else scheme.outline
    Surface(modifier = modifier, shape = CircleShape, color = container) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (tablet) 9.dp else 10.dp,
                vertical = if (tablet) 4.dp else 5.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(if (tablet) 5.dp else 6.dp)
                    .clip(CircleShape)
                    .background(dot),
            )
            Spacer(Modifier.width(if (tablet) 5.dp else 6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = content,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.48f),
        )
    }
}

@Composable
fun AppIcon(app: MiniApp, modifier: Modifier = Modifier, size: Dp = 46.dp) {
    Image(
        painter = rememberDrawablePainter(drawable = app.icon),
        contentDescription = app.label,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.27f)),
    )
}

@Composable
fun WindowStackIllustration(modifier: Modifier = Modifier) {
    val panel = MaterialTheme.colorScheme.surface.copy(alpha = 0.58f)
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val radius = CornerRadius(w * 0.10f, w * 0.10f)
        drawRoundRect(
            color = line,
            topLeft = Offset(w * 0.06f, h * 0.08f),
            size = Size(w * 0.64f, h * 0.58f),
            cornerRadius = radius,
            style = Stroke(width = 1.6.dp.toPx()),
        )
        drawRoundRect(
            color = panel,
            topLeft = Offset(w * 0.28f, h * 0.32f),
            size = Size(w * 0.66f, h * 0.58f),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.82f),
            topLeft = Offset(w * 0.39f, h * 0.44f),
            size = Size(w * 0.20f, h * 0.055f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
        )
        drawCircle(
            color = accent.copy(alpha = 0.48f),
            radius = w * 0.038f,
            center = Offset(w * 0.80f, h * 0.78f),
        )
    }
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
) {
    val tablet = isLuoTabletWindow()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (tablet) 20.dp else 24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (tablet) 13.dp else 16.dp,
                vertical = if (tablet) 11.dp else 14.dp,
            ),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.size(if (tablet) 4.dp else 6.dp))
            Text(
                text = value,
                style = if (tablet) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.headlineSmall
                },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (caption != null) {
                Spacer(Modifier.size(2.dp))
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tablet = isLuoTabletWindow()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = if (tablet) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = if (tablet) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.titleMedium
                },
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                },
            )
            Spacer(Modifier.size(if (tablet) 2.dp else 3.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (enabled) 1f else 0.55f,
                ),
            )
        }
        LuoSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
fun SliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary,
                activeTickColor = scheme.onPrimary.copy(alpha = 0.65f),
                inactiveTrackColor = scheme.surfaceContainerHighest,
                inactiveTickColor = scheme.outline.copy(alpha = 0.45f),
            ),
        )
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tablet = isLuoTabletWindow()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (tablet) 16.dp else 18.dp),
        color = scheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(if (tablet) 3.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(if (tablet) 2.dp else 3.dp),
        ) {
            options.forEachIndexed { index, option ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(if (tablet) 12.dp else 14.dp))
                        .background(if (selected) scheme.primary else Color.Transparent)
                        .clickable { onSelected(index) }
                        .padding(vertical = if (tablet) 8.dp else 10.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        style = if (tablet) {
                            MaterialTheme.typography.labelMedium
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                        color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun TogglePill(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tablet = isLuoTabletWindow()
    val container = if (selected) scheme.primaryContainer else scheme.primary
    val content = if (selected) scheme.onPrimaryContainer else scheme.onPrimary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(if (tablet) 11.dp else 12.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (tablet) 8.dp else 10.dp,
                vertical = if (tablet) 5.dp else 7.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Add,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(if (tablet) 13.dp else 14.dp),
        )
        Spacer(Modifier.width(if (tablet) 3.dp else 4.dp))
        Text(
            text = if (selected) "已加入" else "加入",
            style = MaterialTheme.typography.labelSmall,
            color = content,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Bottom navigation. The caller owns the outer padding: when [floating] the
 * bar is a floating capsule, otherwise it is a docked full-width strip with
 * rounded top corners and square bottom corners that sits on the navigation
 * bar inset.
 */
@Composable
fun LuoBottomBar(
    items: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    floating: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val tablet = isLuoTabletWindow()
    val shape = if (floating) {
        RoundedCornerShape(if (tablet) 26.dp else 30.dp)
    } else {
        RoundedCornerShape(
            topStart = if (tablet) 20.dp else 24.dp,
            topEnd = if (tablet) 20.dp else 24.dp,
        )
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = scheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = if (floating) 10.dp else 0.dp,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (floating) 8.dp else 14.dp,
                    vertical = if (tablet) 6.dp else 8.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEachIndexed { index, (label, icon) ->
                val selected = index == selectedIndex
                val tint = if (selected) scheme.primary else scheme.onSurfaceVariant
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(if (tablet) 18.dp else 22.dp))
                        .background(if (selected) scheme.primaryContainer else Color.Transparent)
                        .clickable { onSelected(index) }
                        .padding(vertical = if (tablet) 6.dp else 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(if (tablet) 20.dp else 22.dp),
                    )
                    Spacer(Modifier.size(if (tablet) 2.dp else 3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
