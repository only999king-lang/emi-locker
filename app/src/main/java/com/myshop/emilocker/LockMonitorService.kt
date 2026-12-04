package com.myshop.emilocker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class LockMonitorService : Service() {

    private var listenerRegistration: ListenerRegistration? = null
    private lateinit var prefs: PrefsHelper

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsHelper(this)
        startForegroundNotification()
        listenToFirestore()
    }

    private fun startForegroundNotification() {
        val channelId = "emi_locker_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "EMI Protection Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("EMI Device Protection Active")
            .setContentText("Device status synced with shop.")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()

        startForeground(101, notification)
    }

    private fun listenToFirestore() {
        val custId = prefs.customerId
        if (custId.isEmpty()) return

        val db = FirebaseFirestore.getInstance()
        listenerRegistration = db.collection("customers").document(custId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener

                val locked = snapshot.getBoolean("isLocked") ?: false
                val due = snapshot.get("dueAmount")?.toString() ?: "0"
                val shop = snapshot.getString("shopName") ?: prefs.shopName
                val dueDate = snapshot.getString("nextDueDate") ?: ""

                prefs.isLocked = locked
                prefs.dueAmount = due
                prefs.shopName = shop
                prefs.nextDueDate = dueDate

                if (locked) {
                    val lockIntent = Intent(this, LockActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    startActivity(lockIntent)
                } else {
                    sendBroadcast(Intent("com.myshop.emilocker.ACTION_UNLOCK"))
                }
            }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        listenerRegistration?.remove()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
