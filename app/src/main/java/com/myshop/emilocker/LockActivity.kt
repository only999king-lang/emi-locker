package com.myshop.emilocker

import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class LockActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsHelper
    private var tapCount = 0
    private var lastTapTime = 0L

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            unlockAndClose()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lock)

        prefs = PrefsHelper(this)

        val tvLockHeader = findViewById<TextView>(R.id.tvLockHeader)
        val tvShopName = findViewById<TextView>(R.id.tvShopName)
        val tvDueAmount = findViewById<TextView>(R.id.tvDueAmount)
        val btnCallShop = findViewById<Button>(R.id.btnCallShop)
        val btnEmergencyCall = findViewById<Button>(R.id.btnEmergencyCall)

        tvShopName.text = "Shop: ${prefs.shopName}"
        tvDueAmount.text = "Pending EMI Amount: ₹${prefs.dueAmount}"

        // Disable Back button
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Blocked
            }
        })

        // Secret escape hatch for testing: tap header 10 times and enter PIN 1234
        tvLockHeader.setOnClickListener {
            val now = System.currentTimeMillis()
            if (now - lastTapTime > 2000) {
                tapCount = 0
            }
            lastTapTime = now
            tapCount++
            if (tapCount >= 10) {
                tapCount = 0
                showAdminEscapeDialog()
            }
        }

        btnCallShop.setOnClickListener {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${prefs.shopPhone}"))
            startActivity(intent)
        }

        btnEmergencyCall.setOnClickListener {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))
            startActivity(intent)
        }

        val filter = IntentFilter("com.myshop.emilocker.ACTION_UNLOCK")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(unlockReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(unlockReceiver, filter)
        }

        enableKioskMode()
    }

    private fun enableKioskMode() {
        try {
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            if (dpm.isDeviceOwnerApp(packageName)) {
                dpm.setLockTaskPackages(
                    MyDeviceAdminReceiver.getComponentName(this),
                    arrayOf(packageName)
                )
            }
            startLockTask()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun unlockAndClose() {
        try {
            stopLockTask()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        finish()
    }

    private fun showAdminEscapeDialog() {
        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        input.hint = "Enter Admin Escape PIN (1234)"

        AlertDialog.Builder(this)
            .setTitle("Testing Escape Hatch")
            .setMessage("Enter PIN to clear Device Owner and unlock:")
            .setView(input)
            .setPositiveButton("Unlock") { _, _ ->
                if (input.text.toString() == "1234") {
                    val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                    if (dpm.isDeviceOwnerApp(packageName)) {
                        dpm.setUninstallBlocked(MyDeviceAdminReceiver.getComponentName(this), packageName, false)
                        @Suppress("DEPRECATION")
                        dpm.clearDeviceOwnerApp(packageName)
                    }
                    prefs.isLocked = false
                    Toast.makeText(this, "Device Owner Removed!", Toast.LENGTH_SHORT).show()
                    unlockAndClose()
                } else {
                    Toast.makeText(this, "Wrong PIN", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(unlockReceiver)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        super.onDestroy()
    }
}
