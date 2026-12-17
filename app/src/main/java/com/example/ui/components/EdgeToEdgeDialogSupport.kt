package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Reusable true edge-to-edge fullscreen Compose Dialog (Phase 7.1A inset hotfix).
 *
 * Root cause fixed:
 * Standard `Dialog(properties = DialogProperties(usePlatformDefaultWidth = false))` leaves
 * `decorFitsSystemWindows = true` by default. On Android 14–16 (targetSdk 35+) with
 * `enableEdgeToEdge()`, that causes the Dialog window to offset or mis-dispatch bottom
 * navigation bar insets, clipping bottom controls under gesture or 3-button navigation bars.
 *
 * This wrapper sets `decorFitsSystemWindows = false`, explicitly configures the underlying
 * `DialogWindowProvider.window` to MATCH_PARENT + transparent system bars + SHORT_EDGES
 * display cutout mode, and relies on Compose `WindowInsets.safeDrawing` inside content.
 */
@Composable
fun EdgeToEdgeFullscreenDialog(
    onDismissRequest: () -> Unit,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = false,
    lightSystemBars: Boolean = false,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside
        )
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            window.setDimAmount(0f)
            @Suppress("DEPRECATION")
            window.statusBarColor = AndroidColor.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = AndroidColor.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = lightSystemBars
                isAppearanceLightNavigationBars = lightSystemBars
            }
        }
        content()
    }
}

/**
 * Applies safe top + horizontal insets (status bar + display cutout) without touching bottom insets.
 * Intended for top bars whose dark scrim draws edge-to-edge behind the status bar.
 */
@Composable
fun Modifier.safeTopBarInsets(
    insets: WindowInsets = WindowInsets.safeDrawing
): Modifier = this.windowInsetsPadding(
    insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
)

/**
 * Applies safe bottom + horizontal insets (gesture/3-button nav bar + cutout + IME) without
 * touching top insets. Intended for bottom action panels whose scrim extends behind the nav bar.
 */
@Composable
fun Modifier.safeBottomBarInsets(
    insets: WindowInsets = WindowInsets.safeDrawing
): Modifier = this.windowInsetsPadding(
    insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
)

/**
 * Applies full safeDrawing insets (status bar + navigation bar + display cutout + IME) once.
 */
@Composable
fun Modifier.safeFullscreenInsets(
    insets: WindowInsets = WindowInsets.safeDrawing
): Modifier = this.windowInsetsPadding(insets)
