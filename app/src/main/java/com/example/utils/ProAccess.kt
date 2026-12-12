package com.example.utils

import android.content.Context

/**
 * Whether Pro is on right now, read straight from the saved settings, for code that runs without the
 * app's ViewModel (SmsReceiver, BackupWorker): it's switched on and, for a trial or pass, its end date
 * hasn't passed yet. The app switches an ended one off the next time it checks, which may not have
 * happened while it was closed.
 */
fun isProActive(context: Context): Boolean {
    val prefs = context.getSharedPreferences("finance_settings", Context.MODE_PRIVATE)
    if (!prefs.getBoolean("paid_features_enabled", false)) return false
    val expiresAt = prefs.getLong("pro_expires_at", 0L)
    return expiresAt <= 0L || System.currentTimeMillis() <= expiresAt
}
