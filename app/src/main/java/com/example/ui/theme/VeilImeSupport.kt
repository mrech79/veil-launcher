package com.example.ui.theme

import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Combined navigation-bar + IME insets for bottom and horizontal edges.
 *
 * Using `union` takes `max(navigationBars, ime)` per frame so the bottom edge never
 * double-pads when the keyboard is open and never dips mid-animation. Reuse directly as
 * `contentWindowInsets = { veilImeBottomAndHorizontalInsets() }` for future `ModalBottomSheet`
 * containers or via [Modifier.veilImeContainerPadding].
 */
@Composable
fun veilImeBottomAndHorizontalInsets(): WindowInsets =
    WindowInsets.navigationBars
        .union(WindowInsets.ime)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

/**
 * Shared IME scroll container modifier for dialogs, bottom sheets, drawers, and full-screen
 * routes. Always apply this **outside** (before) `verticalScroll` / `LazyColumn` so the
 * scrollable viewport itself shrinks above the keyboard and `BringIntoView` calculates
 * visibility accurately.
 *
 * Safely chains `imeNestedScroll()` on API 30+ (no-op on older versions).
 */
@OptIn(ExperimentalLayoutApi::class)
fun Modifier.veilImeContainerPadding(
    includeNavigationBars: Boolean = true,
    enableImeNestedScroll: Boolean = true,
): Modifier = composed {
    val insetModifier = if (includeNavigationBars) {
        this.windowInsetsPadding(veilImeBottomAndHorizontalInsets())
    } else {
        this.imePadding()
    }
    if (enableImeNestedScroll && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        insetModifier.imeNestedScroll()
    } else {
        insetModifier
    }
}

/**
 * Ensures a [Window] (such as a `Dialog` or custom modal overlay window) uses
 * `SOFT_INPUT_ADJUST_RESIZE` while preserving its existing `SOFT_INPUT_STATE_*` bits, so
 * `WindowInsets.ime` updates are delivered reliably across API 24–36 instead of being
 * swallowed or replaced by `SOFT_INPUT_ADJUST_PAN`.
 */
internal fun applyVeilDialogImeMode(window: Window) {
    val lp = window.attributes
    val stateBits = lp.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE
    @Suppress("DEPRECATION")
    val desiredSoftInputMode = stateBits or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    if (lp.softInputMode != desiredSoftInputMode) {
        window.setSoftInputMode(desiredSoftInputMode)
    }
}

/**
 * Focus guard for standard (`OutlinedTextField` / `TextField`) and custom (`BasicTextField`,
 * multi-line, or inline tap-to-edit) inputs. Automatically scrolls the enclosing scrollable
 * container so the focused field (plus [extraBottomClearance] for error/preview copy and
 * borders) remains visible above the keyboard on focus gain, during `WindowInsets.ime`
 * height changes, when multi-line height grows, and as [scrollKey] updates while typing.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.veilFocusGuard(
    enabled: Boolean = true,
    extraBottomClearance: Dp = 16.dp,
    scrollKey: Any? = null,
): Modifier = composed {
    if (!enabled) return@composed this

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars
    var isFocused by remember { mutableStateOf(false) }
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val latestSize by rememberUpdatedState(fieldSize)
    val latestClearancePx by rememberUpdatedState(with(density) { extraBottomClearance.toPx() })

    suspend fun requestVisible(size: IntSize, clearancePx: Float) {
        if (size.width <= 0 || size.height <= 0) return
        val targetRect = Rect(
            left = 0f,
            top = 0f,
            right = size.width.toFloat(),
            bottom = size.height.toFloat() + clearancePx,
        )
        runCatching { bringIntoViewRequester.bringIntoView(targetRect) }
    }

    LaunchedEffect(isFocused, imeInsets, navInsets, scrollKey) {
        if (!isFocused) return@LaunchedEffect
        snapshotFlow {
            Triple(
                imeInsets.getBottom(density),
                navInsets.getBottom(density),
                latestSize,
            )
        }
            .distinctUntilChanged()
            .collectLatest { (imeBottom, navBottom, size) ->
                withFrameNanos { }
                requestVisible(size, latestClearancePx)
                if (imeBottom > navBottom) {
                    delay(120L)
                    requestVisible(latestSize, latestClearancePx)
                }
            }
    }

    this
        .onSizeChanged { newSize ->
            if (newSize != fieldSize) {
                fieldSize = newSize
            }
        }
        .bringIntoViewRequester(bringIntoViewRequester)
        .onFocusChanged { focusState ->
            isFocused = focusState.isFocused
        }
}
