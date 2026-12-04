package com.myshop.emilocker

import android.content.Context
import android.content.Intent
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OfflineDueCheckWorker(
    context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        val prefs = PrefsHelper(applicationContext)
        val dueDateStr = prefs.nextDueDate

        if (dueDateStr.isNotEmpty() && !prefs.isLocked) {
            try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val dueDate = sdf.parse(dueDateStr)
                val today = Date()

                if (dueDate != null && today.after(dueDate)) {
                    prefs.isLocked = true
                    val lockIntent = Intent(applicationContext, LockActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    applicationContext.startActivity(lockIntent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return Result.success()
    }
}
