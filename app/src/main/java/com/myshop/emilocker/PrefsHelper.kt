package com.myshop.emilocker

import android.content.Context

class PrefsHelper(context: Context) {
    private val prefs = context.getSharedPreferences("emi_locker_prefs", Context.MODE_PRIVATE)

    var customerId: String
        get() = prefs.getString("customer_id", "") ?: ""
        set(value) = prefs.edit().putString("customer_id", value).apply()

    var shopPhone: String
        get() = prefs.getString("shop_phone", "+91112") ?: "+91112"
        set(value) = prefs.edit().putString("shop_phone", value).apply()

    var shopName: String
        get() = prefs.getString("shop_name", "Mobile Shop") ?: "Mobile Shop"
        set(value) = prefs.edit().putString("shop_name", value).apply()

    var dueAmount: String
        get() = prefs.getString("due_amount", "0") ?: "0"
        set(value) = prefs.edit().putString("due_amount", value).apply()

    var nextDueDate: String
        get() = prefs.getString("next_due_date", "") ?: ""
        set(value) = prefs.edit().putString("next_due_date", value).apply()

    var isLocked: Boolean
        get() = prefs.getBoolean("is_locked", false)
        set(value) = prefs.edit().putBoolean("is_locked", value).apply()

    var consentGiven: Boolean
        get() = prefs.getBoolean("consent_given", false)
        set(value) = prefs.edit().putBoolean("consent_given", value).apply()
}
