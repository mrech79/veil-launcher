package com.example.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.VeilOrbSmokeAnimationController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single process-wide screen-interactive monitor backed by the application context so
 * Compose widgets, clocks, and wallpaper overlays do not register redundant BroadcastReceivers
 * or leak Activity contexts.
 */
object ScreenInteractiveMonitor {
    private val initialized = AtomicBoolean(false)
    private val _isInteractive = MutableStateFlow(true)
    val isInteractive: StateFlow<Boolean> = _isInteractive.asStateFlow()

    fun ensureInitialized(context: Context) {
        val appContext = context.applicationContext
        val currentInteractive = runCatching {
            appContext.getSystemService(PowerManager::class.java)?.isInteractive ?: true
        }.getOrDefault(true)
        _isInteractive.value = currentInteractive
        VeilOrbSmokeAnimationController.setRunning(currentInteractive)

        if (!initialized.compareAndSet(false, true)) return

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        _isInteractive.value = false
                        VeilOrbSmokeAnimationController.pause()
                    }
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                        _isInteractive.value = true
                        VeilOrbSmokeAnimationController.resume()
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appContext.registerReceiver(receiver, filter)
            }
        }.onFailure {
            initialized.set(false)
        }
    }
}

/**
 * Returns true only while the hosting [Lifecycle] is at least [Lifecycle.State.STARTED]
 * and the device screen is interactive (not off). Automatically flips to false on
 * `ON_STOP` and `ACTION_SCREEN_OFF`, and back to true on `ON_START` / `ACTION_SCREEN_ON`.
 */
@Composable
fun rememberIsForegroundInteractive(requireWindowFocus: Boolean = false): State<Boolean> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val windowInfo = LocalWindowInfo.current

    remember(context) {
        ScreenInteractiveMonitor.ensureInitialized(context)
        true
    }

    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> isStarted = true
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> isStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isScreenInteractive by ScreenInteractiveMonitor.isInteractive.collectAsStateWithLifecycle()
    val isWindowFocused = windowInfo.isWindowFocused

    return remember(requireWindowFocus, isWindowFocused) {
        derivedStateOf {
            isStarted && isScreenInteractive && (!requireWindowFocus || isWindowFocused)
        }
    }
}
