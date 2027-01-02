package com.luoxiaochuang.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/**
 * Window-size classes and shared dimensions for the responsive layouts.
 *
 * - Compact (< 600dp): phones keep the original single-column look.
 * - Medium (>= 600dp): tablets in portrait; content is centred and limited in
 *   width and shared components use tighter spacing and type.
 * - Expanded (>= 840dp): tablets in landscape / large screens; the dashboard
 *   and app library switch to two-column card grids inside a centred column.
 */
object LuoBreakpoints {
    const val MEDIUM_MIN_WIDTH_DP = 600
    const val EXPANDED_MIN_WIDTH_DP = 840
    /**
     * From this width the dashboard hero can put its status tiles beside the
     * text, and the app library can place search and filter on one row.
     */
    const val TABLET_INLINE_MIN_WIDTH_DP = 720

    const val HOME_MAX_WIDTH_DP = 1080
    const val HOME_MEDIUM_MAX_WIDTH_DP = 760
    const val APPS_MAX_WIDTH_DP = 1000
    const val APPS_MEDIUM_MAX_WIDTH_DP = 760
    const val LOGS_MAX_WIDTH_DP = 960
    const val LOGS_MEDIUM_MAX_WIDTH_DP = 760
}

enum class LuoWindowWidth { COMPACT, MEDIUM, EXPANDED }

/** Current window-width class derived from the activity window configuration. */
@Composable
fun rememberLuoWindowWidth(): LuoWindowWidth {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp >= LuoBreakpoints.EXPANDED_MIN_WIDTH_DP -> LuoWindowWidth.EXPANDED
        widthDp >= LuoBreakpoints.MEDIUM_MIN_WIDTH_DP -> LuoWindowWidth.MEDIUM
        else -> LuoWindowWidth.COMPACT
    }
}

/** True when there is room for the tighter tablet spacing and typography. */
@Composable
fun isLuoTabletWindow(): Boolean = rememberLuoWindowWidth() != LuoWindowWidth.COMPACT

/** Default inner padding of [LuoCard]; tighter on tablets. */
@Composable
fun luoCardPadding(): PaddingValues =
    if (isLuoTabletWindow()) PaddingValues(14.dp) else PaddingValues(18.dp)

/** Default inner padding of [DashboardCard]; tighter on tablets. */
@Composable
fun luoDashboardCardPadding(): PaddingValues =
    if (isLuoTabletWindow()) PaddingValues(14.dp) else PaddingValues(18.dp)
