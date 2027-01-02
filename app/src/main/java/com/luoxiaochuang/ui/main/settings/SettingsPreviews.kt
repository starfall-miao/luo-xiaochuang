package com.luoxiaochuang.ui.main.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

/**
 * A small illustration of a freeform window. The corner radius and opacity mirror the
 * current settings so the preview reacts while the user drags the sliders.
 */
@Composable
fun WindowPreview(
    aspectRatio: Float,
    cornerRadiusDp: Int = 20,
    opacity: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val safeOpacity = opacity.coerceIn(0.4f, 1f)
    val windowShape = RoundedCornerShape(cornerRadiusDp.coerceIn(0, 36).dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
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
                .height(128.dp)
                .aspectRatio(aspectRatio.coerceIn(0.35f, 1.1f))
                .clip(windowShape)
                .background(scheme.surface.copy(alpha = safeOpacity))
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), windowShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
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
