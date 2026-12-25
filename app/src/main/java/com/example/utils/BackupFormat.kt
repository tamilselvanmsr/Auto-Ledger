package com.example.utils

import com.example.data.Account
import org.json.JSONObject

private val APP_BACKUP_FILE_REGEX = Regex("^(?:auto_)?backup_\\d{8}_\\d{6}.*\\.(?:json|csv)$", RegexOption.IGNORE_CASE)
private val CSV_BACKUP_SECTIONS = setOf("## ACCOUNTS", "## TRANSACTIONS", "## BUDGETS", "## CUSTOM_CATEGORIES")

/**
 * Whether [name] is a backup this app made ("backup_20261225_093000.json", "auto_backup_...").
 * Only these may be removed when old backups are pruned: the backup folder can be any folder the
 * user picked, Downloads for example, with .json and .csv files of their own in it.
 */
fun isAppBackupFile(name: String?): Boolean = name != null && APP_BACKUP_FILE_REGEX.matches(name)

/** Whether [lines] come from the app's CSV backup rather than some other CSV file. */
fun isCsvBackup(lines: Sequence<String>): Boolean = lines.any { it.trim() in CSV_BACKUP_SECTIONS }

/** An account as stored in a backup, shared by the manual and the automatic backup. */
fun accountToBackupJson(account: Account): JSONObject = JSONObject().apply {
    put("name", account.name)
    put("type", account.type)
    put("lastFour", account.lastFour ?: JSONObject.NULL)
    put("creditLimit", account.creditLimit)
    put("availableLimit", account.availableLimit)
    put("showCreditLimitBalance", account.showCreditLimitBalance)
    put("iconName", account.iconName ?: JSONObject.NULL)
    put("sharedLimitGroupId", account.sharedLimitGroupId ?: JSONObject.NULL)
    put("balance", account.balance)
}

/** Rebuilds a backed-up account (with a fresh id); fields missing from older backups get their defaults. */
fun accountFromBackupJson(obj: JSONObject): Account {
    fun text(key: String): String? = if (obj.isNull(key)) null else obj.optString(key).ifBlank { null }
    return Account(
        name = obj.getString("name"),
        type = obj.getString("type"),
        lastFour = text("lastFour"),
        creditLimit = obj.optDouble("creditLimit", 0.0),
        availableLimit = obj.optDouble("availableLimit", 0.0),
        showCreditLimitBalance = obj.optBoolean("showCreditLimitBalance", false),
        iconName = text("iconName"),
        sharedLimitGroupId = text("sharedLimitGroupId"),
        balance = obj.optDouble("balance", 0.0)
    )
}
