package com.myshop.emilocker

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.firestore.FirebaseFirestore
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = PrefsHelper(this)

        val tvOwnerStatus = findViewById<TextView>(R.id.tvOwnerStatus)
        val etCustomerId = findViewById<EditText>(R.id.etCustomerId)
        val etShopPhone = findViewById<EditText>(R.id.etShopPhone)
        val cbConsent = findViewById<CheckBox>(R.id.cbConsent)
        val btnActivate = findViewById<Button>(R.id.btnActivate)
        val btnApplyRestrictions = findViewById<Button>(R.id.btnApplyRestrictions)

        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val isOwner = dpm.isDeviceOwnerApp(packageName)

        if (isOwner) {
            tvOwnerStatus.text = "Device Owner Status: ACTIVE (Protected)"
            MyDeviceAdminReceiver.applyDeviceOwnerPolicies(this)
        } else {
            tvOwnerStatus.text = "Device Owner Status: NOT SET (Run ADB dpm command to activate)"
        }

        etCustomerId.setText(prefs.customerId)
        etShopPhone.setText(prefs.shopPhone)
        cbConsent.isChecked = prefs.consentGiven

        if (prefs.isLocked) {
            startActivity(Intent(this, LockActivity::class.java))
            finish()
            return
        }

        btnApplyRestrictions.setOnClickListener {
            if (dpm.isDeviceOwnerApp(packageName)) {
                MyDeviceAdminReceiver.applyDeviceOwnerPolicies(this)
                Toast.makeText(this, "Uninstall & Factory Reset Blocked!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "App is not Device Owner yet!", Toast.LENGTH_LONG).show()
            }
        }

        btnActivate.setOnClickListener {
            val custId = etCustomerId.text.toString().trim()
            val phone = etShopPhone.text.toString().trim()

            if (custId.isEmpty()) {
                Toast.makeText(this, "Please enter Customer Document ID", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!cbConsent.isChecked) {
                Toast.makeText(this, "Please tick Customer Consent checkbox first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.customerId = custId
            if (phone.isNotEmpty()) prefs.shopPhone = phone
            prefs.consentGiven = true

            // Log consent in Firestore
            val db = FirebaseFirestore.getInstance()
            db.collection("customers").document(custId)
                .update(
                    mapOf(
                        "consentAccepted" to true,
                        "consentTimestamp" to System.currentTimeMillis()
                    )
                )

            startMonitorService()
            scheduleOfflineWorker()

            Toast.makeText(this, "EMI Locker Activated & Syncing!", Toast.LENGTH_LONG).show()
        }

        if (prefs.customerId.isNotEmpty() && prefs.consentGiven) {
            startMonitorService()
            scheduleOfflineWorker()
        }
    }

    private fun startMonitorService() {
        val serviceIntent = Intent(this, LockMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }

    private fun scheduleOfflineWorker() {
        val workRequest = PeriodicWorkRequestBuilder<OfflineDueCheckWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "OfflineEmiDueCheck",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }
}
