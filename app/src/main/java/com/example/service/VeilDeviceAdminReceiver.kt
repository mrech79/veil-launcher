package com.example.service

import android.app.admin.DeviceAdminReceiver

/**
 * Minimal Device Admin receiver granting only the force-lock policy so the user
 * can double-tap empty workspace space on the Home Screen to lock the device.
 */
class VeilDeviceAdminReceiver : DeviceAdminReceiver()
