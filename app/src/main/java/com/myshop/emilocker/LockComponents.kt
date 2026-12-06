package com.myshop.emilocker

import android.accessibilityservice.AccessibilityService
import android.app.*
import android.app.admin.DevicePolicyManager
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate

class LockService : Service() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channelId = "emi_lock_channel"
        val channel = NotificationChannel(channelId, "EMI Service", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("EMI Device Protection Active")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .build()
        startForeground(1, notification)

        val prefs = getSharedPreferences("EMI_PREFS", Context.MODE_PRIVATE)
        val customerId = prefs.getString("customerId", null) ?: return START_STICKY

        FirebaseFirestore.getInstance().collection("customers").document(customerId)
            .addSnapshotListener { snap, _ ->
                if (snap != null && snap.exists()) {
                    val locked = snap.getBoolean("isLocked") ?: false
                    val due = snap.getString("dueAmount") ?: "0"
                    val nextDate = snap.getString("nextDueDate") ?: ""
                    prefs.edit()
                        .putBoolean("isLocked", locked)
                        .putString("dueAmount", due)
                        .putString("nextDueDate", nextDate)
                        .apply()

                    if (locked) {
                        val lockIntent = Intent(this, LockActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        startActivity(lockIntent)
                    } else {
                        sendBroadcast(Intent("UNLOCK_DEVICE_ACTION"))
                    }
                }
            }
        return START_STICKY
    }
    override fun onBind(intent: Intent?): IBinder? = null
}

class LockActivity : AppCompatActivity() {
    private var tapCount = 0
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            try { stopLockTask() } catch (_: Exception) {}
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerReceiver(unlockReceiver, IntentFilter("UNLOCK_DEVICE_ACTION"), RECEIVER_EXPORTED)

        val prefs = getSharedPreferences("EMI_PREFS", Context.MODE_PRIVATE)
        val due = prefs.getString("dueAmount", "0")

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#B91C1C"))
            setPadding(50, 50, 50, 50)
        }

        val header = TextView(this).apply {
            text = "EMI OVERDUE\nPHONE LOCKED"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setOnClickListener {
                tapCount++
                if (tapCount >= 10) {
                    tapCount = 0
                    showAdminEscape()
                }
            }
        }

        val info = TextView(this).apply {
            text = "\nPending Due: ₹$due\nPlease pay your EMI to unlock this device immediately.\n"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val callShop = Button(this).apply {
            text = "Call Shop Owner"
            setOnClickListener {
                // APNA DUKAAN KA NUMBER YAHAN DALEIN
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:9064335701")))
            }
        }

        val emergency = Button(this).apply {
            text = "Emergency Call (112)"
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")))
            }
        }

        layout.addView(header)
        layout.addView(info)
        layout.addView(callShop)
        layout.addView(emergency)
        setContentView(layout)

        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (dpm.isDeviceOwnerApp(packageName)) {
            startLockTask()
        }
    }

    private fun showAdminEscape() {
        val input = EditText(this).apply { hint = "Enter Admin PIN" }
        AlertDialog.Builder(this)
            .setTitle("Shop Admin Escape")
            .setView(input)
            .setPositiveButton("Unlock & Remove") { _, _ ->
                if (input.text.toString() == "1234") {
                    val prefs = getSharedPreferences("EMI_PREFS", Context.MODE_PRIVATE)
                    prefs.edit().putBoolean("isLocked", false).apply()
                    val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                    if (dpm.isDeviceOwnerApp(packageName)) {
                        try { stopLockTask() } catch (_: Exception) {}
                        dpm.clearDeviceOwnerApp(packageName)
                    }
                    finish()
                }
            }
            .show()
    }

    override fun onBackPressed() {}

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(unlockReceiver)
    }
}

class LockAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val prefs = getSharedPreferences("EMI_PREFS", Context.MODE_PRIVATE)
        val isLocked = prefs.getBoolean("isLocked", false)
        val pkg = event?.packageName?.toString() ?: return

        if (isLocked && pkg != packageName && !pkg.contains("dialer") && !pkg.contains("telecom")) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            val intent = Intent(this, LockActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    }
    override fun onInterrupt() {}
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            context.startForegroundService(Intent(context, LockService::class.java))
            val prefs = context.getSharedPreferences("EMI_PREFS", Context.MODE_PRIVATE)
            if (prefs.getBoolean("isLocked", false)) {
                val lockIntent = Intent(context, LockActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(lockIntent)
            }
        }
    }
}

class OfflineCheckWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("EMI_PREFS", Context.MODE_PRIVATE)
        val dueDateStr = prefs.getString("nextDueDate", null) ?: return Result.success()
        try {
            val dueDate = LocalDate.parse(dueDateStr)
            if (LocalDate.now().isAfter(dueDate)) {
                prefs.edit().putBoolean("isLocked", true).apply()
                val intent = Intent(applicationContext, LockActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                applicationContext.startActivity(intent)
            }
        } catch (_: Exception) {}
        return Result.success()
    }
}
