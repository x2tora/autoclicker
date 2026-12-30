package com.xitora.autoclicker

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xitora.autoclicker.model.ThemeOption
import com.xitora.autoclicker.ui.screens.MainScaffoldScreen
import com.xitora.autoclicker.ui.theme.AutoClickerIrisTheme
import com.xitora.autoclicker.util.AppLocaleHelper
import com.xitora.autoclicker.viewmodel.AutoClickerViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    private var pendingShortcutAction by mutableStateOf<String?>(null)
    private var pendingShortcutPresetId by mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleHelper.wrapContext(newBase))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureShortcutAction(intent)
    }

    private fun captureShortcutAction(intent: Intent?) {
        val action = intent?.action ?: return
        if (action == ACTION_SINGLE_OVERLAY ||
            action == ACTION_MULTI_OVERLAY ||
            action == ACTION_OPEN_PRESETS ||
            action == ACTION_LAUNCH_PRESET
        ) {
            pendingShortcutAction = action
            pendingShortcutPresetId = intent.getStringExtra(EXTRA_PRESET_ID)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            captureShortcutAction(intent)
        }
        val splashDeadlineMs = SystemClock.elapsedRealtime() + if (savedInstanceState == null) 520L else 0L
        splashScreen.setKeepOnScreenCondition {
            SystemClock.elapsedRealtime() < splashDeadlineMs
        }
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            val interpolator = DecelerateInterpolator(1.6f)
            val containerFade = ObjectAnimator.ofFloat(splashViewProvider.view, View.ALPHA, 1f, 0f).apply {
                duration = 280L
                this.interpolator = interpolator
            }
            val animators = mutableListOf<android.animation.Animator>(containerFade)
            runCatching { splashViewProvider.iconView }.getOrNull()?.let { icon ->
                animators += ObjectAnimator.ofFloat(icon, View.SCALE_X, 1f, 1.06f).apply {
                    duration = 280L
                    this.interpolator = interpolator
                }
                animators += ObjectAnimator.ofFloat(icon, View.SCALE_Y, 1f, 1.06f).apply {
                    duration = 280L
                    this.interpolator = interpolator
                }
            }
            AnimatorSet().apply {
                playTogether(animators)
                doOnEnd { splashViewProvider.remove() }
                start()
            }
        }
        enableEdgeToEdge()

        setContent {
            val viewModel: AutoClickerViewModel = viewModel()
            val themeOption by remember(viewModel) {
                viewModel.state.map { it.settings.themeOption }.distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = viewModel.state.value.settings.themeOption)
            val amoledBlackEnabled by remember(viewModel) {
                viewModel.state.map { it.settings.amoledBlackEnabled }.distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = viewModel.state.value.settings.amoledBlackEnabled)
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (themeOption) {
                ThemeOption.SYSTEM -> systemDark
                ThemeOption.LIGHT -> false
                ThemeOption.DARK -> true
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }

            val view = LocalView.current
            LaunchedEffect(effectiveDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (effectiveDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (effectiveDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !effectiveDark
                controller.isAppearanceLightNavigationBars = !effectiveDark
            }

            AutoClickerIrisTheme(
                themeOption = themeOption,
                amoledBlack = amoledBlackEnabled,
            ) {
                MainScaffoldScreen(
                    viewModel = viewModel,
                    shortcutAction = pendingShortcutAction,
                    shortcutPresetId = pendingShortcutPresetId,
                    onShortcutHandled = {
                        pendingShortcutAction = null
                        pendingShortcutPresetId = null
                    },
                )
            }
        }
    }

    companion object {
        const val ACTION_SINGLE_OVERLAY = "com.xitora.autoclicker.action.SINGLE_OVERLAY"
        const val ACTION_MULTI_OVERLAY = "com.xitora.autoclicker.action.MULTI_OVERLAY"
        const val ACTION_OPEN_PRESETS = "com.xitora.autoclicker.action.OPEN_PRESETS"
        const val ACTION_LAUNCH_PRESET = "com.xitora.autoclicker.action.LAUNCH_PRESET"
        const val EXTRA_PRESET_ID = "com.xitora.autoclicker.extra.PRESET_ID"
    }
}
