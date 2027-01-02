package com.luoxiaochuang.ui.main

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.luoxiaochuang.ui.components.LuoBottomBar
import com.luoxiaochuang.ui.floating.FloatingActivity
import com.luoxiaochuang.ui.theme.LuoTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                this,
                "通知权限未授予：侧边栏仍可使用，但前台通知与通知接管不会显示",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.selectTab(intent.getIntExtra(EXTRA_TAB, TAB_HOME))
        setContent {
            LuoTheme(
                themeMode = viewModel.themeMode,
                dynamicColor = viewModel.dynamicColor,
                seedColor = viewModel.themeColor,
                pureBlack = viewModel.pureBlack,
            ) {
                LuoScreen(viewModel = viewModel, onOpenPanel = ::openQuickPanel)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.permissionRequests.collect { permission ->
                    notificationPermissionLauncher.launch(permission)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.selectTab(intent.getIntExtra(EXTRA_TAB, TAB_HOME))
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }

    private fun openQuickPanel() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "请先允许「显示在其他应用上层」", Toast.LENGTH_SHORT).show()
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName"),
                    ),
                )
            }
            return
        }
        runCatching { startActivity(Intent(this, FloatingActivity::class.java)) }
            .onFailure { Toast.makeText(this, "无法打开悬浮面板", Toast.LENGTH_SHORT).show() }
    }

    companion object {
        const val EXTRA_TAB = "open_tab"
        const val TAB_HOME = 0
        const val TAB_APPS = 1
        const val TAB_LOGS = 2
        const val TAB_SETTINGS = 3
    }
}

@Composable
private fun LuoScreen(viewModel: MainViewModel, onOpenPanel: () -> Unit) {
    val snackbarHostState = remember { SnackbarHostState() }
    val navItems = remember {
        listOf(
            "概览" to Icons.Rounded.Home,
            "应用" to Icons.Rounded.Apps,
            "日志" to Icons.Rounded.Description,
            "设置" to Icons.Rounded.Tune,
        )
    }

    LaunchedEffect(viewModel.message) {
        val text = viewModel.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = text,
            withDismissAction = true,
            duration = SnackbarDuration.Short,
        )
        if (viewModel.message == text) viewModel.consumeMessage()
    }

    LaunchedEffect(viewModel.selectedTab) {
        if (viewModel.selectedTab == MainActivity.TAB_LOGS) {
            viewModel.refreshLogs(silent = true)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Crossfade(
                targetState = viewModel.selectedTab,
                animationSpec = tween(durationMillis = 180),
                label = "LuoTabs",
            ) { tab ->
                when (tab) {
                    MainActivity.TAB_APPS -> AppsScreen(viewModel)
                    MainActivity.TAB_LOGS -> LogsScreen(viewModel)
                    MainActivity.TAB_SETTINGS -> SettingsScreen(viewModel, onOpenPanel)
                    else -> HomeScreen(viewModel = viewModel, onOpenPanel = onOpenPanel)
                }
            }
        }

        // Soft scrim so content fades out behind the floating navigation bar instead of
        // peeking out underneath the gesture pill.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(124.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                            MaterialTheme.colorScheme.background,
                        ),
                    ),
                ),
        )

        val wideScreen = LocalConfiguration.current.screenWidthDp >= 600
        val barModifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .then(
                if (viewModel.floatingNavBar) {
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                } else {
                    Modifier
                },
            )
            .then(
                if (wideScreen) {
                    Modifier.widthIn(max = 520.dp).fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth()
                },
            )
        LuoBottomBar(
            items = navItems,
            selectedIndex = viewModel.selectedTab,
            onSelected = { viewModel.selectTab(it) },
            modifier = barModifier,
            floating = viewModel.floatingNavBar,
        )

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 94.dp),
            )
        }
    }
}
