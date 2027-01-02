package com.luoxiaochuang.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs

/**
 * 落·小窗 colour system, tuned after FlClash:
 * a quiet neutral canvas plus one accent seed that drives every tonal role.
 *
 * The brand colours below are kept for the launcher mark and the "about" stripe.
 */
val LuoIris = Color(0xFF6C5CE7)
val LuoCoral = Color(0xFFFF8A9A)
val LuoMint = Color(0xFF69D6C3)

/** FlClash's default red, also the default seed colour of the app. */
val LuoAccentRed = Color(0xFFF44847)

/** Semantic colours that stay stable regardless of the selected accent seed. */
val LuoSuccess = Color(0xFF34C759)
val LuoWarning = Color(0xFFFF9F0A)

// ---------------------------------------------------------------------------
// Neutral palette — FlClash-like grey canvas with crisp white / charcoal cards
// ---------------------------------------------------------------------------

private val LightBackground = Color(0xFFF7F7F9)
private val LightSurface = Color(0xFFFFFFFF)
private val LightOnSurface = Color(0xFF17171B)
private val LightOnSurfaceVariant = Color(0xFF6F6F7A)
private val LightOutline = Color(0xFF9B9BA5)
private val LightOutlineVariant = Color(0xFFE4E4E9)
private val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
private val LightSurfaceContainerLow = Color(0xFFFFFFFF)
private val LightSurfaceContainer = Color(0xFFF1F1F4)
private val LightSurfaceContainerHigh = Color(0xFFEAEAEE)
private val LightSurfaceContainerHighest = Color(0xFFE3E3E8)
private val LightSurfaceVariant = Color(0xFFEFEFF2)

private val DarkBackground = Color(0xFF111114)
private val DarkSurface = Color(0xFF1A1A1F)
private val DarkOnSurface = Color(0xFFF2F2F5)
private val DarkOnSurfaceVariant = Color(0xFF9C9CA8)
private val DarkOutline = Color(0xFF6E6E7B)
private val DarkOutlineVariant = Color(0xFF30303A)
private val DarkSurfaceContainerLowest = Color(0xFF0C0C0F)
private val DarkSurfaceContainerLow = Color(0xFF1A1A1F)
private val DarkSurfaceContainer = Color(0xFF202027)
private val DarkSurfaceContainerHigh = Color(0xFF27272F)
private val DarkSurfaceContainerHighest = Color(0xFF303039)
private val DarkSurfaceVariant = Color(0xFF27272F)
private val DarkSurfaceBright = Color(0xFF34343D)
private val DarkInverseSurface = Color(0xFFEDEDF2)
private val DarkInverseOnSurface = Color(0xFF1A1A1F)

// Pure-black variant: background and cards collapse to #000, nested blocks are
// only slightly lifted so the hierarchy stays readable without grey haze.
private val PureBlackBackground = Color(0xFF000000)
private val PureBlackSurfaceContainerLowest = Color(0xFF000000)
private val PureBlackSurfaceContainerLow = Color(0xFF000000)
private val PureBlackSurfaceContainer = Color(0xFF0B0B0D)
private val PureBlackSurfaceContainerHigh = Color(0xFF111114)
private val PureBlackSurfaceContainerHighest = Color(0xFF17171B)
private val PureBlackSurfaceVariant = Color(0xFF101012)
private val PureBlackSurfaceBright = Color(0xFF222226)
private val PureBlackOutlineVariant = Color(0xFF252529)

// ---------------------------------------------------------------------------
// HSL helpers — derive complete tonal roles from any accent seed
// ---------------------------------------------------------------------------

private data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

private fun Color.toHsl(): Hsl {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val lightness = (max + min) / 2f
    val delta = max - min
    if (delta <= 0.00001f) return Hsl(0f, 0f, lightness)
    val saturation = delta / (1f - abs(2f * lightness - 1f))
    val hue = when (max) {
        red -> ((green - blue) / delta).let { if (it < 0f) it + 6f else it } * 60f
        green -> (((blue - red) / delta) + 2f) * 60f
        else -> (((red - green) / delta) + 4f) * 60f
    }
    return Hsl(hue % 360f, saturation.coerceIn(0f, 1f), lightness)
}

private fun hsl(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val chroma = (1f - abs(2f * l - 1f)) * s
    val hp = h / 60f
    val x = chroma * (1f - abs(hp % 2f - 1f))
    val (r1, g1, b1) = when {
        hp < 1f -> Triple(chroma, x, 0f)
        hp < 2f -> Triple(x, chroma, 0f)
        hp < 3f -> Triple(0f, chroma, x)
        hp < 4f -> Triple(0f, x, chroma)
        hp < 5f -> Triple(x, 0f, chroma)
        else -> Triple(chroma, 0f, x)
    }
    val m = l - chroma / 2f
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

/** Picks black-ish or white-ish foreground text based on the colour's luminance. */
private fun Color.contrastOn(): Color =
    if (luminance() > 0.32f) Color(0xFF1B1B1F) else Color.White

// ---------------------------------------------------------------------------
// Scheme builders
// ---------------------------------------------------------------------------

/** Builds the light scheme from [seed]: white cards on a #F7F7F9 canvas. */
internal fun luoLightColorScheme(seed: Color): ColorScheme {
    val base = seed.copy(alpha = 1f)
    val seedHsl = base.toHsl()
    val h = seedHsl.hue
    val s = seedHsl.saturation
    val primary = base
    val onPrimary = primary.contrastOn()
    val primaryContainer = hsl(h, s * 0.55f, 0.93f)
    val onPrimaryContainer = hsl(h, s * 0.85f, 0.28f)
    val primaryFixed = hsl(h, s * 0.55f, 0.90f)
    val primaryFixedDim = hsl(h, s * 0.65f, 0.78f)
    val onPrimaryFixed = hsl(h, s * 0.85f, 0.22f)
    val onPrimaryFixedVariant = hsl(h, s * 0.75f, 0.32f)

    val secondary = hsl(h, s * 0.35f, 0.46f)
    val onSecondary = secondary.contrastOn()
    val secondaryContainer = hsl(h, s * 0.40f, 0.92f)
    val onSecondaryContainer = hsl(h, s * 0.45f, 0.26f)
    val secondaryFixed = hsl(h, s * 0.45f, 0.90f)
    val secondaryFixedDim = hsl(h, s * 0.50f, 0.78f)
    val onSecondaryFixed = hsl(h, s * 0.45f, 0.22f)
    val onSecondaryFixedVariant = hsl(h, s * 0.45f, 0.32f)

    val tertiary = hsl(h + 32f, s * 0.80f, 0.52f)
    val onTertiary = tertiary.contrastOn()
    val tertiaryContainer = hsl(h + 32f, s * 0.70f, 0.91f)
    val onTertiaryContainer = hsl(h + 32f, s * 0.70f, 0.27f)
    val tertiaryFixed = hsl(h + 32f, s * 0.70f, 0.90f)
    val tertiaryFixedDim = hsl(h + 32f, s * 0.75f, 0.78f)
    val onTertiaryFixed = hsl(h + 32f, s * 0.70f, 0.22f)
    val onTertiaryFixedVariant = hsl(h + 32f, s * 0.70f, 0.32f)

    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = hsl(h, s * 0.85f, 0.68f),
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = LightBackground,
        onBackground = LightOnSurface,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceTint = primary,
        inverseSurface = DarkSurface,
        inverseOnSurface = DarkOnSurface,
        error = Color(0xFFB3261E),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        scrim = Color.Black,
        surfaceBright = LightSurface,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainerLowest = LightSurfaceContainerLowest,
        primaryFixed = primaryFixed,
        primaryFixedDim = primaryFixedDim,
        onPrimaryFixed = onPrimaryFixed,
        onPrimaryFixedVariant = onPrimaryFixedVariant,
        secondaryFixed = secondaryFixed,
        secondaryFixedDim = secondaryFixedDim,
        onSecondaryFixed = onSecondaryFixed,
        onSecondaryFixedVariant = onSecondaryFixedVariant,
        tertiaryFixed = tertiaryFixed,
        tertiaryFixedDim = tertiaryFixedDim,
        onTertiaryFixed = onTertiaryFixed,
        onTertiaryFixedVariant = onTertiaryFixedVariant,
    )
}

/**
 * Builds the dark scheme from [seed]: #1A1A1F cards on a #111114 canvas.
 * With [pureBlack] the canvas and cards collapse to true black.
 */
internal fun luoDarkColorScheme(seed: Color, pureBlack: Boolean = false): ColorScheme {
    val base = seed.copy(alpha = 1f)
    val seedHsl = base.toHsl()
    val h = seedHsl.hue
    val s = seedHsl.saturation
    val primary = hsl(h, s * 0.85f, 0.68f)
    val onPrimary = hsl(h, s * 0.35f, 0.14f)
    val primaryContainer = hsl(h, s * 0.55f, 0.30f)
    val onPrimaryContainer = hsl(h, s * 0.75f, 0.90f)
    val primaryFixed = hsl(h, s * 0.55f, 0.90f)
    val primaryFixedDim = hsl(h, s * 0.65f, 0.78f)
    val onPrimaryFixed = hsl(h, s * 0.85f, 0.22f)
    val onPrimaryFixedVariant = hsl(h, s * 0.75f, 0.32f)

    val secondary = hsl(h, s * 0.32f, 0.72f)
    val onSecondary = hsl(h, s * 0.30f, 0.18f)
    val secondaryContainer = hsl(h, s * 0.30f, 0.28f)
    val onSecondaryContainer = hsl(h, s * 0.45f, 0.90f)
    val secondaryFixed = hsl(h, s * 0.45f, 0.90f)
    val secondaryFixedDim = hsl(h, s * 0.50f, 0.78f)
    val onSecondaryFixed = hsl(h, s * 0.45f, 0.22f)
    val onSecondaryFixedVariant = hsl(h, s * 0.45f, 0.32f)

    val tertiary = hsl(h + 32f, s * 0.80f, 0.70f)
    val onTertiary = hsl(h + 32f, s * 0.40f, 0.16f)
    val tertiaryContainer = hsl(h + 32f, s * 0.50f, 0.30f)
    val onTertiaryContainer = hsl(h + 32f, s * 0.70f, 0.90f)
    val tertiaryFixed = hsl(h + 32f, s * 0.70f, 0.90f)
    val tertiaryFixedDim = hsl(h + 32f, s * 0.75f, 0.78f)
    val onTertiaryFixed = hsl(h + 32f, s * 0.70f, 0.22f)
    val onTertiaryFixedVariant = hsl(h + 32f, s * 0.70f, 0.32f)

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = base,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = if (pureBlack) PureBlackBackground else DarkBackground,
        onBackground = DarkOnSurface,
        surface = if (pureBlack) PureBlackBackground else DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = if (pureBlack) PureBlackSurfaceVariant else DarkSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceTint = primary,
        inverseSurface = DarkInverseSurface,
        inverseOnSurface = DarkInverseOnSurface,
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = if (pureBlack) Color(0xFF5E5E69) else DarkOutline,
        outlineVariant = if (pureBlack) PureBlackOutlineVariant else DarkOutlineVariant,
        scrim = Color.Black,
        surfaceBright = if (pureBlack) PureBlackSurfaceBright else DarkSurfaceBright,
        surfaceContainer = if (pureBlack) PureBlackSurfaceContainer else DarkSurfaceContainer,
        surfaceContainerHigh = if (pureBlack) PureBlackSurfaceContainerHigh else DarkSurfaceContainerHigh,
        surfaceContainerHighest = if (pureBlack) PureBlackSurfaceContainerHighest else DarkSurfaceContainerHighest,
        surfaceContainerLow = if (pureBlack) PureBlackSurfaceContainerLow else DarkSurfaceContainerLow,
        surfaceContainerLowest = if (pureBlack) PureBlackSurfaceContainerLowest else DarkSurfaceContainerLowest,
        primaryFixed = primaryFixed,
        primaryFixedDim = primaryFixedDim,
        onPrimaryFixed = onPrimaryFixed,
        onPrimaryFixedVariant = onPrimaryFixedVariant,
        secondaryFixed = secondaryFixed,
        secondaryFixedDim = secondaryFixedDim,
        onSecondaryFixed = onSecondaryFixed,
        onSecondaryFixedVariant = onSecondaryFixedVariant,
        tertiaryFixed = tertiaryFixed,
        tertiaryFixedDim = tertiaryFixedDim,
        onTertiaryFixed = onTertiaryFixed,
        onTertiaryFixedVariant = onTertiaryFixedVariant,
    )
}

/**
 * Re-maps the neutral surfaces of a dark dynamic scheme to pure black while
 * keeping the wallpaper-derived accent roles intact.
 */
internal fun ColorScheme.withPureBlack(): ColorScheme = copy(
    background = PureBlackBackground,
    surface = PureBlackBackground,
    surfaceBright = PureBlackSurfaceBright,
    surfaceContainerLowest = PureBlackSurfaceContainerLowest,
    surfaceContainerLow = PureBlackSurfaceContainerLow,
    surfaceContainer = PureBlackSurfaceContainer,
    surfaceContainerHigh = PureBlackSurfaceContainerHigh,
    surfaceContainerHighest = PureBlackSurfaceContainerHighest,
    surfaceVariant = PureBlackSurfaceVariant,
    outlineVariant = PureBlackOutlineVariant,
)

/** Default light/dark schemes; kept for callers that still reference them. */
internal val LightColors: ColorScheme = luoLightColorScheme(LuoAccentRed)
internal val DarkColors: ColorScheme = luoDarkColorScheme(LuoAccentRed)
