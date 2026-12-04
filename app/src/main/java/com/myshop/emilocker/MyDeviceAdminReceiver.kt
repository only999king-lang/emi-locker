package com.myshop.emilocker

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserManager
import android.widget.Toast

class MyDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        applyDeviceOwnerPolicies(context)
        Toast.makeText(context, "EMI Device Admin Enabled", Toast.LENGTH_SHORT).show()
    }

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        applyDeviceOwnerPolicies(context)
    }

    companion object {
        fun getComponentName(context: Context): ComponentName {
            return ComponentName(context.applicationContext, MyDeviceAdminReceiver::class.java)
        }

        fun applyDeviceOwnerPolicies(context: Context) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = getComponentName(context)

            if (dpm.isDeviceOwnerApp(context.packageName)) {
                // Block uninstall of this EMI locker app
                dpm.setUninstallBlocked(admin, context.packageName, true)
                // Block factory reset from Settings
                dpm.addUserRestriction(admin, UserManager.DISALLOW_FACTORY_RESET)
                // Block safe boot
                dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
                // Whitelist app for Kiosk LockTask mode
                dpm.setLockTaskPackages(admin, arrayOf(context.packageName))
            }
        }
    }
}
