package com.example.utils

import android.content.Context
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.work.*
import com.example.data.FinanceDatabase
import com.example.data.FinanceRepository
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * CoroutineWorker that runs a full encrypted JSON backup without needing the ViewModel.
 * Scheduled via [BackupScheduler] to fire at midnight based on the user's chosen frequency.
 */
class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    companion object {
        private const val TAG = "BackupWorker"
        private const val BACKUP_KEY = "AutoLedger_Local_Backup_AES256"
        const val WORK_NAME = "auto_backup"
    }

    override suspend fun doWork(): Result {
        return try {
            val prefs = applicationContext.getSharedPreferences("finance_settings", Context.MODE_PRIVATE)
            // Automatic backup is a Pro feature: once Pro has ended (a trial or pass that ran out while
            // the app was closed, say), it's turned off instead of backing up.
            if (!isProActive(applicationContext)) {
                Log.i(TAG, "Auto-backup turned off: Pro is no longer active")
                prefs.edit().putString("backup_frequency", "MANUAL").apply()
                BackupScheduler.cancel(applicationContext)
                return Result.success()
            }
            val customPath = prefs.getString("custom_backup_path", "") ?: ""

            val db   = FinanceDatabase.getDatabase(applicationContext)
            val repo = FinanceRepository(db.financeDao())

            val accounts    = repo.getAllAccountsOnce()
            val transactions = repo.getAllTransactionsOnce()
            val budgets     = repo.getAllBudgetsOnce()
            val customCats  = repo.getAllCustomCategoriesOnce()
            val upcomingRows = repo.getAllRecurringTransactionsSync()

            // Skip if DB is empty — likely first launch before any data is loaded
            if (transactions.isEmpty() && accounts.isEmpty()) {
                Log.w(TAG, "Auto-backup skipped: no data in DB yet")
                return Result.retry()
            }

            val accArray = JSONArray().apply {
                accounts.forEach { acc ->
                    put(JSONObject().apply {
                        put("name", acc.name); put("type", acc.type)
                        put("lastFour", acc.lastFour ?: JSONObject.NULL)
                        put("creditLimit", acc.creditLimit); put("balance", acc.balance)
                        put("availableLimit", acc.availableLimit)
                        put("sharedLimitGroupId", acc.sharedLimitGroupId ?: JSONObject.NULL)
                    })
                }
            }
            val txArray = JSONArray().apply {
                transactions.forEach { tx ->
                    put(JSONObject().apply {
                        put("title", tx.title); put("amount", tx.amount)
                        put("category", tx.category); put("type", tx.type)
                        put("timestamp", tx.timestamp); put("note", tx.note ?: JSONObject.NULL)
                        // Include SMS fields so TRANSFER duplicate detection works after JSON restore
                        put("smsBody",   tx.smsBody   ?: JSONObject.NULL)
                        put("smsSender", tx.smsSender ?: JSONObject.NULL)
                    })
                }
            }
            val budgetArray = JSONArray().apply {
                budgets.forEach { b ->
                    put(JSONObject().apply {
                        put("category", b.category); put("amountLimit", b.amountLimit); put("monthYear", b.monthYear)
                    })
                }
            }
            val ccArray = JSONArray().apply {
                customCats.forEach { cc ->
                    put(JSONObject().apply {
                        put("name", cc.name); put("iconName", cc.iconName); put("colorHex", cc.colorHex)
                    })
                }
            }

            val payload = JSONObject().apply {
                put("accounts", accArray); put("transactions", txArray)
                put("budgets", budgetArray); put("customCategories", ccArray)
                // Merchant → category rules
                put("merchantRules", JSONArray(prefs.getString("merchant_category_rules", "[]") ?: "[]"))
                // Upcoming items + their Completed history
                put("upcoming", UpcomingSchedule.recurringToJson(upcomingRows))
                put("upcomingHistory", JSONArray(prefs.getString(UpcomingSchedule.HISTORY_PREF_KEY, "[]") ?: "[]"))
            }
            val encrypted = SecurityUtils.encrypt(payload.toString(), BACKUP_KEY)
            val wrapper   = JSONObject().apply {
                put("v", 1); put("ts", System.currentTimeMillis()); put("encrypted", encrypted)
            }
            val content  = wrapper.toString()
            val fileName = "auto_backup_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.json"

            if (customPath.startsWith("content://")) {
                val treeUri   = android.net.Uri.parse(customPath)
                val docFolder = DocumentFile.fromTreeUri(applicationContext, treeUri)
                val docFile   = docFolder?.createFile("application/json", fileName)
                docFile?.let {
                    applicationContext.contentResolver.openOutputStream(it.uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    }
                } ?: throw Exception("Could not create backup file in chosen folder.")
            } else {
                moveBackupsFromOldDefaultFolder(applicationContext)
                val folder = if (customPath.isNotEmpty()) java.io.File(customPath)
                             else defaultBackupFolder(applicationContext)
                folder.mkdirs()
                java.io.File(folder, fileName).writeText(content, Charsets.UTF_8)
            }

            prefs.edit().putLong("last_backup_time", System.currentTimeMillis()).apply()
            pruneOldBackups(customPath)
            Log.i(TAG, "Auto-backup completed: $fileName")
            // The titles already say completed or failed, so the messages are just the file name or the reason.
            addAppNotification("Auto-Backup Completed", fileName)
            postSystemNotification(true, fileName)
            Result.success()

        } catch (e: Exception) {
            Log.e(TAG, "Auto-backup failed: ${e.message}", e)
            val reason = e.message ?: "Unknown error"
            addAppNotification("Auto-Backup Failed", reason)
            postSystemNotification(false, reason)
            Result.failure()
        }
    }

    /** Keeps only the newest 5 backup files, deleting older ones — mirrors
     *  FinanceViewModel.pruneOldBackups() (the manual "Back Up Now" path), which this
     *  scheduled auto-backup worker previously never called, so its backups just kept
     *  accumulating forever instead of being capped like manual ones. */
    private fun pruneOldBackups(customPath: String, maxKeep: Int = 5) {
        try {
            if (customPath.startsWith("content://")) {
                val treeUri = android.net.Uri.parse(customPath)
                val docFolder = DocumentFile.fromTreeUri(applicationContext, treeUri) ?: return
                docFolder.listFiles()
                    .filter { it.name?.endsWith(".json") == true || it.name?.endsWith(".csv") == true }
                    .sortedByDescending { it.lastModified() }
                    .drop(maxKeep)
                    .forEach { it.delete() }
            } else {
                val folder = if (customPath.isNotEmpty()) java.io.File(customPath)
                             else defaultBackupFolder(applicationContext)
                if (!folder.exists()) return
                folder.listFiles { f -> f.extension == "json" || f.extension == "csv" }
                    ?.sortedByDescending { it.lastModified() }
                    ?.drop(maxKeep)
                    ?.forEach { it.delete() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "pruneOldBackups failed: ${e.message}", e)
        }
    }

    /** Writes a notification entry directly into the shared SharedPreferences store used
     *  by FinanceViewModel, so the bell badge lights up when the user next opens the app. */
    private fun addAppNotification(title: String, message: String) {
        try {
            val p = applicationContext.getSharedPreferences("finance_settings", Context.MODE_PRIVATE)
            val existing = try {
                org.json.JSONArray(p.getString("app_notifications_json", "[]") ?: "[]")
            } catch (_: Exception) { org.json.JSONArray() }
            val notif = org.json.JSONObject().apply {
                val now = System.currentTimeMillis()
                put("id", now); put("title", title); put("message", message)
                put("timestamp", now); put("isRead", false)
            }
            val updated = org.json.JSONArray()
            updated.put(notif)
            for (i in 0 until minOf(existing.length(), 199)) updated.put(existing.getJSONObject(i))
            p.edit().putString("app_notifications_json", updated.toString()).apply()
        } catch (_: Exception) {}
    }

    /** Posts a heads-up system notification for auto-backup completion/failure — this Worker
     * runs outside the ViewModel's lifecycle so it creates/reuses its own HIGH-importance
     * channel (same id as FinanceViewModel's, so there's only ever one "Backup Status" channel). */
    private fun postSystemNotification(success: Boolean, detail: String) {
        try {
            val channelId = "backup_status_v2"
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val manager = applicationContext.getSystemService(android.app.NotificationManager::class.java)
                if (manager.getNotificationChannel(channelId) == null) {
                    manager.createNotificationChannel(android.app.NotificationChannel(
                        channelId, "Backup Status", android.app.NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Automatic backup completion and failure alerts"
                        enableVibration(true)
                    })
                }
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                androidx.core.content.ContextCompat.checkSelfPermission(applicationContext, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val title = if (success) "Backup Completed" else "Backup Failed"
            val deepLinkIntent = android.content.Intent(applicationContext, com.example.MainActivity::class.java).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(com.example.MainActivity.EXTRA_DEEPLINK_TARGET, "backup")
            }
            val pendingIntent = android.app.PendingIntent.getActivity(
                applicationContext, "backup".hashCode(), deepLinkIntent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            val notification = androidx.core.app.NotificationCompat.Builder(applicationContext, channelId)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentTitle(title)
                .setContentText(detail)
                .setPriority(if (success) androidx.core.app.NotificationCompat.PRIORITY_DEFAULT else androidx.core.app.NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            androidx.core.app.NotificationManagerCompat.from(applicationContext).notify(title.hashCode(), notification)
        } catch (_: Exception) {}
    }
}

/**
 * Schedules / cancels the [BackupWorker] periodic job so that it first fires at the next
 * midnight and then repeats according to [freq] (DAILY / WEEKLY / MONTHLY).
 *
 * Call whenever the user changes the frequency in settings.
 */
object BackupScheduler {

    fun schedule(context: Context, freq: String) {
        val wm = WorkManager.getInstance(context)
        if (freq == "MANUAL") { wm.cancelUniqueWork(BackupWorker.WORK_NAME); return }

        val repeatHours: Long = when (freq.uppercase()) {
            "DAILY"   -> 24L
            "WEEKLY"  -> 24L * 7
            "MONTHLY" -> 24L * 30
            else      -> return
        }

        // Previously anchored the first run to "next midnight", which meant enabling Daily
        // backup at, say, 9am could leave the FIRST backup up to ~15 hours away, and the user
        // only ever saw it happen once they happened to reopen the app around/after that time.
        // Instead, don't force an initial delay at all — WorkManager runs the first backup as
        // soon as it's scheduled (i.e. right when the user enables it), then repeats every
        // [repeatHours] after that, entirely in the background regardless of the app being open.
        val request = PeriodicWorkRequestBuilder<BackupWorker>(repeatHours, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(false).build())
            .build()

        wm.enqueueUniquePeriodicWork(
            BackupWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(BackupWorker.WORK_NAME)
}

/** The default backup folder, used while no other folder has been chosen: "backup" in the app's own storage. */
fun defaultBackupFolder(context: Context): java.io.File = java.io.File(context.getExternalFilesDir(null), "backup")

/**
 * The default backup folder used to be called "Backups": moves the backups still there into
 * [defaultBackupFolder], so they keep showing in the restore list and count toward the five kept.
 * It works on files, so it's for a background thread; once the old folder is gone it does nothing.
 */
fun moveBackupsFromOldDefaultFolder(context: Context) {
    try {
        val oldFolder = java.io.File(context.getExternalFilesDir(null), "Backups")
        if (!oldFolder.isDirectory) return
        val folder = defaultBackupFolder(context)
        if (!folder.exists() && oldFolder.renameTo(folder)) return
        folder.mkdirs()
        oldFolder.listFiles()?.forEach { it.renameTo(java.io.File(folder, it.name)) }
        oldFolder.delete()
    } catch (e: Exception) {
        Log.e("BackupWorker", "Moving backups out of the old Backups folder failed: ${e.message}", e)
    }
}
