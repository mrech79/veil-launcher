package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Lightweight AccessibilityService used exclusively to invoke
 * [AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN] on double-tap without revoking
 * biometric (fingerprint / face) unlock like DevicePolicyManager.lockNow() does.
 *
 * Configured with `canRetrieveWindowContent="false"` and does not inspect any window content.
 */
class VeilAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No-op: this service does not inspect or process accessibility events.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: VeilAccessibilityService? = null

        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, VeilAccessibilityService::class.java)

        fun isServiceRunning(): Boolean = instance != null

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val resolver = context.contentResolver
            val accessibilityEnabled = runCatching {
                Settings.Secure.getInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
            }.getOrDefault(0)
            if (accessibilityEnabled != 1) return false

            val enabledServices = runCatching {
                Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            }.getOrNull().orEmpty()
            if (enabledServices.isBlank()) return false

            val component = componentName(context)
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

        fun lockScreenNow(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val service = instance ?: return false
            return runCatching {
                service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }.getOrDefault(false)
        }

        fun openQuickSettings(): Boolean {
            val service = instance ?: return false
            return runCatching {
                service.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            }.getOrDefault(false)
        }

        fun takeScreenshotNow(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val service = instance ?: return false
            return runCatching {
                service.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            }.getOrDefault(false)
        }
    }
}
