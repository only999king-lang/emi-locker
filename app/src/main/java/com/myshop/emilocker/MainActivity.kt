package com.myshop.emilocker

import android.app.admin.DevicePolicyManager
import android.content.*
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.work.*
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var dpm: DevicePolicyManager
    private lateinit var adminComponent: ComponentName
    private lateinit var statusText: TextView
    private lateinit var btnAdmin: Button
    private lateinit var btnOverlay: Button
    private lateinit var btnAccess: Button
    private lateinit var mobileInput: EditText
    private lateinit var btnSave: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        adminComponent = ComponentName(this, MyDeviceAdminReceiver::class.java)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(50, 50, 50, 50)
        }

        val title = TextView(this).apply {
            text = "EMI Security Setup"
            textSize = 22f
            gravity = Gravity.CENTER
        }
        statusText = TextView(this).apply {
            textSize = 14f
            setPadding(0, 20, 0, 30)
            gravity = Gravity.CENTER
        }

        btnAdmin = Button(this).apply {
            text = "1. Enable Device Admin"
            setOnClickListener {
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                    putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                    putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Required for EMI protection")
                }
                startActivity(intent)
            }
        }

        btnOverlay = Button(this).apply {
            text = "2. Allow Display Over Other Apps"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }

        btnAccess = Button(this).apply {
            text = "3. Enable Accessibility Service"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        mobileInput = EditText(this).apply {
            hint = "Enter Customer Mobile Number"
        }

        btnSave = Button(this).apply {
            text = "ACTIVATE EMI LOCK PROTECTION"
            setOnClickListener {
                val mobile = mobileInput.text.toString().trim()
                if (mobile.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Enter Mobile Number", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val prefs = getSharedPreferences("EMI_PREFS", Context.MODE_PRIVATE)
                prefs.edit().putString("customerId", mobile).apply()

                startForegroundService(Intent(this@MainActivity, LockService::class.java))
                val work = PeriodicWorkRequestBuilder<OfflineCheckWorker>(1, TimeUnit.HOURS).build()
                WorkManager.getInstance(this@MainActivity).enqueueUniquePeriodicWork("OfflineEMI", ExistingPeriodicWorkPolicy.KEEP, work)

                Toast.makeText(this@MainActivity, "Protection Active!", Toast.LENGTH_LONG).show()
                finish()
            }
        }

        layout.addView(title)
        layout.addView(statusText)
        layout.addView(btnAdmin)
        layout.addView(btnOverlay)
        layout.addView(btnAccess)
        layout.addView(mobileInput)
        layout.addView(btnSave)
        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()
        val isOwner = dpm.isDeviceOwnerApp(packageName)
        if (isOwner) {
            statusText.text = "Mode: FULL DEVICE OWNER (100% Kiosk Lock)"
            btnAdmin.visibility = View.GONE
            btnOverlay.visibility = View.GONE
            btnAccess.visibility = View.GONE
            btnSave.isEnabled = true
        } else {
            statusText.text = "Mode: HYBRID DATA-SAFE LOCK\nEnable all 3 permissions below:"
            val adminOk = dpm.isAdminActive(adminComponent)
            val overlayOk = Settings.canDrawOverlays(this)
            val accessOk = isAccessibilityEnabled()

            btnAdmin.visibility = if (adminOk) View.GONE else View.VISIBLE
            btnOverlay.visibility = if (overlayOk) View.GONE else View.VISIBLE
            btnAccess.visibility = if (accessOk) View.GONE else View.VISIBLE
            btnSave.isEnabled = adminOk && overlayOk && accessOk
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expected = "$packageName/${LockAccessibilityService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }
}
