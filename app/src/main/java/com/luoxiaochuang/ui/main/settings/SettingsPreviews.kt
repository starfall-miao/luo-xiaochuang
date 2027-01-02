package com.luoxiaochuang.ui.main.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A small illustration of a freeform window. The corner radius and opacity mirror the
 * current settings so the preview reacts while the user drags the sliders.
 *
 * [height] lets the settings pages use a shorter preview on tablets while phones keep
 * the original 176dp panel.
 */
@Composable
fun WindowPreview(
    aspectRatio: Float,
    cornerRadiusDp: Int = 20,
    opacity: Float = 1f,
    height: Dp = 176.dp,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val safeOpacity = opacity.coerceIn(0.4f, 1f)
    val safeHeight = height.coerceAtLeast(96.dp)
    val windowHeight = safeHeight * 0.7273f
    val barHeight = safeHeight * 0.1136f
    val windowShape = RoundedCornerShape(cornerRadiusDp.coerceIn(0, 36).dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(safeHeight)
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        scheme.primaryContainer.copy(alpha = 0.68f),
                        scheme.tertiaryContainer.copy(alpha = 0.68f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .height(windowHeight)
                .aspectRatio(aspectRatio.coerceIn(0.35f, 1.1f))
                .clip(windowShape)
                .background(scheme.surface.copy(alpha = safeOpacity))
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), windowShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .background(scheme.primary.copy(alpha = 0.16f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                scheme.surface.copy(alpha = safeOpacity),
                                scheme.primaryContainer.copy(alpha = 0.38f * safeOpacity),
                            ),
                        ),
                    ),
            )
        }
    }
}

/**
 * Preview block used by the settings pages. On tablets the illustration keeps a compact
 * width and is centered inside the card, so the wide card does not turn into a giant banner.
 */
@Composable
fun SettingsWindowPreview(
    aspectRatio: Float,
    cornerRadiusDp: Int,
    opacity: Float,
    layout: SettingsLayout,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        WindowPreview(
            aspectRatio = aspectRatio,
            cornerRadiusDp = cornerRadiusDp,
            opacity = opacity,
            height = layout.previewHeight,
            modifier = if (layout.wide) Modifier.widthIn(max = 520.dp) else Modifier,
        )
    }
}
