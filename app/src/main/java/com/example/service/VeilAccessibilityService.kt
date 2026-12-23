package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/**
 * Lightweight AccessibilityService used exclusively to invoke global actions such as
 * [AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN] on double-tap without revoking
 * biometric (fingerprint / face) unlock like DevicePolicyManager.lockNow() does.
 *
 * Configured with `accessibilityEventTypes="0"` and `canRetrieveWindowContent="false"` so
 * Android does not wake this service for UI events in other apps, and fully guarded against
 * runtime/binder exceptions under memory pressure.
 */
class VeilAccessibilityService : AccessibilityService() {

    @Volatile
    private var isServiceActive: Boolean = false

    override fun onServiceConnected() {
        runCatching { super.onServiceConnected() }
        runCatching {
            val info = serviceInfo
            if (info != null) {
                info.eventTypes = 0
                info.notificationTimeout = 0L
                info.flags = 0
                setServiceInfo(info)
            }
        }
        isServiceActive = true
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Strictly no-op and defensive: this service subscribes to zero event types and
        // never inspects or retains AccessibilityEvent / AccessibilityNodeInfo references.
        runCatching { Unit }
    }

    override fun onInterrupt() {
        runCatching { Unit }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isServiceActive = false
        clearInstanceIfMatching(this)
        return runCatching { super.onUnbind(intent) }.getOrDefault(false)
    }

    override fun onDestroy() {
        isServiceActive = false
        clearInstanceIfMatching(this)
        runCatching { super.onDestroy() }
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<VeilAccessibilityService>? = null

        private fun activeService(): VeilAccessibilityService? {
            val service = instanceRef?.get() ?: return null
            return if (service.isServiceActive) service else null
        }

        private fun clearInstanceIfMatching(target: VeilAccessibilityService) {
            if (instanceRef?.get() === target) {
                instanceRef = null
            }
        }

        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, VeilAccessibilityService::class.java)

        fun isServiceRunning(): Boolean = activeService() != null

        fun isEnabled(context: Context): Boolean {
            if (activeService() != null) return true
            val appContext = context.applicationContext ?: return false
            val resolver = runCatching { appContext.contentResolver }.getOrNull() ?: return false
            val accessibilityEnabled = runCatching {
                Settings.Secure.getInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
            }.getOrDefault(0)
            if (accessibilityEnabled != 1) return false

            val enabledServices = runCatching {
                Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            }.getOrNull().orEmpty()
            if (enabledServices.isBlank()) return false

            val component = componentName(appContext)
            val fullName = component.flattenToString()
            val shortName = component.flattenToShortString()
            return enabledServices
                .split(':')
                .any { entry ->
                    val trimmed = entry.trim()
                    trimmed.equals(fullName, ignoreCase = true) ||
                        trimmed.equals(shortName, ignoreCase = true)
                }
        }

        private fun performGlobalActionSafe(action: Int): Boolean {
            val service = activeService() ?: return false
            return try {
                service.performGlobalAction(action)
            } catch (_: Throwable) {
                false
            }
        }

        fun lockScreenNow(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            return performGlobalActionSafe(GLOBAL_ACTION_LOCK_SCREEN)
        }

        fun openQuickSettings(): Boolean {
            return performGlobalActionSafe(GLOBAL_ACTION_QUICK_SETTINGS)
        }

        fun takeScreenshotNow(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            return performGlobalActionSafe(GLOBAL_ACTION_TAKE_SCREENSHOT)
        }
    }
}
