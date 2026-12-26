package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppStyle
import com.example.ui.ControlShape
import com.example.ui.Corners
import com.example.ui.FullPage
import com.example.ui.GroupLabel
import com.example.ui.GroupRow
import com.example.ui.IconTile
import com.example.ui.PillToggle
import com.example.ui.RowCard
import com.example.ui.RowGroup
import com.example.ui.Spacing
import com.example.ui.SwitchRow
import com.example.ui.TileShape
import com.example.ui.heroCard
import com.example.ui.theme.CardLift
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.appColorsFor
import com.example.utils.UpcomingSchedule
import com.example.viewmodel.BackupItem
import com.example.viewmodel.FinanceViewModel
import java.net.URLDecoder
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════════════════
// SETTINGS — opened by ☰ on the top bar: Appearance, App Lock, Backup and restore, Export, the tour
// ═══════════════════════════════════════════════════════════════════════════

private val SettingsPurple = Color(0xFFA78BFA)
private val SettingsBlue = Color(0xFF3B82F6)
private val SettingsAmber = Color(0xFFFFA000)

/** The picked themes, in the order Appearance shows them: mode as saved, and name. */
private val THEMES = listOf(
    "system" to "Device", "dark" to "Dark", "light" to "Light", "forest" to "Forest", "gold" to "Gold",
    "jade" to "Jade", "sand" to "Sand", "midnight" to "Midnight", "ocean" to "Ocean"
)

private val BACKUP_FREQUENCIES = listOf("MANUAL" to "Off", "DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly")

/** [time] as "Today, 9:12 AM", "Yesterday, 9:12 AM" or "24 Dec, 8:40 PM". */
private fun friendlyTime(time: Long): String {
    val clock = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(time))
    val today = UpcomingSchedule.startOfDay(System.currentTimeMillis())
    val day = UpcomingSchedule.startOfDay(time)
    return when {
        day == today -> "Today, $clock"
        day == UpcomingSchedule.startOfDay(today - 12 * 60 * 60 * 1000L) -> "Yesterday, $clock"
        else -> {
            val sameYear = SimpleDateFormat("yyyy", Locale.US).let { it.format(Date(time)) == it.format(Date(today)) }
            SimpleDateFormat(if (sameYear) "d MMM" else "d MMM yyyy", Locale.getDefault()).format(Date(time)) + ", $clock"
        }
    }
}

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

@Composable
internal fun SettingsPage(viewModel: FinanceViewModel, onDismiss: () -> Unit, dismissable: Boolean = true) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    val closePage = { page = null }

    FullPage("Settings", onDismiss, Modifier.testTag("settings_page"), dismissable, spacing = 7.dp) {
        val isPaid by viewModel.isPaidFeaturesEnabled.collectAsStateWithLifecycle()
        val plan by viewModel.proPlan.collectAsStateWithLifecycle()
        val expiresAt by viewModel.proExpiresAt.collectAsStateWithLifecycle()
        RowGroup {
            val status = when {
                !isPaid -> "SMS import, automatic backups and more"
                expiresAt > 0L -> {
                    // Hours (or minutes) on the last day, so a one-day trial doesn't read "0 days left".
                    val leftMs = (expiresAt - System.currentTimeMillis()).coerceAtLeast(0L)
                    val left = when {
                        leftMs >= 2 * 86_400_000L -> "${leftMs / 86_400_000L} days"
                        leftMs >= 3_600_000L -> "${leftMs / 3_600_000L} h"
                        else -> "${leftMs / 60_000L} min"
                    }
                    "${plan?.takeIf { it.isPurchased }?.label ?: "Free trial"} · $left left"
                }
                else -> plan?.label ?: "Unlocked"
            }
            GroupRow(
                if (isPaid) Icons.Default.AutoAwesome else Icons.Default.Lock, SettingsAmber,
                if (isPaid) "AutoLedger Pro" else "Upgrade to Pro", status, onClick = { page = "pro" }
            )
        }

        GroupLabel("Look", Modifier.padding(top = 5.dp))
        RowGroup {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val flat by viewModel.isFlatStyle.collectAsStateWithLifecycle()
            val theme = THEMES.firstOrNull { it.first == themeMode }?.second ?: "Device"
            Box {
                GroupRow(
                    Icons.Default.Palette, c.accent, "Appearance",
                    listOfNotNull(theme, AppStyle.corners.label, AppStyle.spacing.label, "Flat style".takeIf { flat }).joinToString(" · "),
                    Modifier.testTag("settings_appearance"), onClick = { page = "appearance" }
                )
                TourTip(viewModel, TourStep.APP_SETTINGS)
            }
        }

        GroupLabel("Security", Modifier.padding(top = 5.dp))
        RowGroup {
            val appLock by viewModel.appLockEnabled.collectAsStateWithLifecycle()
            val hideAmounts by viewModel.widgetHideAmounts.collectAsStateWithLifecycle()
            SwitchRow(
                Icons.Default.Fingerprint, SettingsPurple, "App Lock", "Face or fingerprint when the app opens", appLock,
                onChange = { if (it) enableAppLock(context, viewModel) else viewModel.setAppLockEnabled(false) }
            )
            SwitchRow(
                Icons.Default.VisibilityOff, SettingsPurple, "Hide amounts in widgets", "While App Lock is on", hideAmounts,
                onChange = viewModel::setWidgetHideAmounts
            )
        }

        GroupLabel("Your data", Modifier.padding(top = 5.dp))
        RowGroup {
            val lastBackup by viewModel.lastBackupTime.collectAsStateWithLifecycle()
            val frequency by viewModel.backupFrequency.collectAsStateWithLifecycle()
            val automatic = BACKUP_FREQUENCIES.firstOrNull { it.first == frequency && it.first != "MANUAL" }?.second
            Box {
                GroupRow(
                    Icons.Default.Backup, c.income, "Backup and restore",
                    listOfNotNull(if (lastBackup == 0L) "No backup yet" else "Last backup ${friendlyTime(lastBackup).replaceFirstChar { it.lowercase() }}", automatic)
                        .joinToString(" · "),
                    Modifier.testTag("settings_backup"), onClick = { page = "backup" }
                )
                TourTip(viewModel, TourStep.BACKUP_RESTORE)
            }
            GroupRow(Icons.Default.Share, SettingsBlue, "Export", "Excel, PDF or CSV", Modifier.testTag("settings_export"), onClick = { page = "export" })
        }

        GroupLabel("Help", Modifier.padding(top = 5.dp))
        RowGroup {
            GroupRow(Icons.Default.Explore, Color(0xFFFF9800), "Take the tour", "A quick walk through the app", onClick = { onDismiss(); viewModel.restartTour() })
            GroupRow(Icons.Default.Info, c.textSecondary, "Version") {
                Text(BuildConfig.VERSION_NAME, fontSize = 14.sp, color = c.textSecondary)
            }
        }
    }

    when (page) {
        "pro" -> ProPage(viewModel, closePage)
        "appearance" -> AppearancePage(viewModel, closePage)
        "backup" -> BackupPage(viewModel, closePage)
        "export" -> ExportPage(viewModel, closePage)
    }
}

/** Turns App Lock on, but only when a fingerprint or face is set up; without one the app could never be opened again. */
private fun enableAppLock(context: Context, viewModel: FinanceViewModel) {
    try {
        val allowed = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (BiometricManager.from(context).canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS) viewModel.setAppLockEnabled(true)
        else toast(context, "Set up a fingerprint or face lock in your device settings first.")
    } catch (e: Exception) {
        toast(context, "Couldn't check for a fingerprint or face lock: ${e.message ?: "unknown error"}")
    }
}

// ── Appearance ──────────────────────────────────────────────────────────────

@Composable
private fun AppearancePage(viewModel: FinanceViewModel, onDismiss: () -> Unit) = FullPage("Appearance", onDismiss, Modifier.testTag("appearance_page")) {
    val c = LocalAppColors.current
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val flat by viewModel.isFlatStyle.collectAsStateWithLifecycle()

    RowCard {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Default.Restaurant, Color(0xFFFF9800))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Lunch", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                Text("Preview of a record", fontSize = 12.sp, color = c.textSecondary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("-₹240.00", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.expense)
                Text("1:15 PM", fontSize = 11.sp, color = c.textSecondary)
            }
        }
    }

    GroupLabel("Theme", Modifier.padding(top = 4.dp), c.textSecondary)
    THEMES.chunked(5).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (mode, name) ->
                ThemeSwatch(mode, name, picked = themeMode == mode, Modifier.weight(1f)) {
                    viewModel.setThemeMode(mode)
                }
            }
            repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }

    GroupLabel("Corners", Modifier.padding(top = 4.dp), c.textSecondary)
    PillToggle(
        Corners.entries.map { it.label }, AppStyle.corners.ordinal, { viewModel.setCorners(Corners.entries[it]) }, Modifier.fillMaxWidth(),
        tags = Corners.entries.map { "corners_${it.name.lowercase()}" }
    )
    GroupLabel("Density", Modifier.padding(top = 4.dp), c.textSecondary)
    PillToggle(
        Spacing.entries.map { it.label }, AppStyle.spacing.ordinal, { viewModel.setSpacing(Spacing.entries[it]) }, Modifier.fillMaxWidth(),
        tags = Spacing.entries.map { "density_${it.name.lowercase()}" }
    )
    GroupLabel(if (flat) "Shadows (off in flat style)" else "Shadows", Modifier.padding(top = 4.dp), c.textSecondary)
    PillToggle(
        CardLift.entries.map { it.label }, AppStyle.shadows.ordinal, { viewModel.setShadows(CardLift.entries[it]) }, Modifier.fillMaxWidth(),
        tags = CardLift.entries.map { "shadows_${it.name.lowercase()}" }
    )

    RowGroup(Modifier.padding(top = 6.dp)) {
        SwitchRow(Icons.Default.ViewStream, c.accent, "Flat style", "No boxes around cards, only thin lines", flat, viewModel::setFlatStyle)
    }
}

/** A theme as a small tile in its own colors; Device shows light and dark halves. */
@Composable
private fun ThemeSwatch(mode: String, name: String, picked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val light = remember(mode) { appColorsFor(mode, systemDark = false) }
    val outline by animateColorAsState(if (picked) c.accent else c.text.copy(alpha = 0.18f), tween(200), label = "SwatchOutline")
    Column(modifier.selectable(picked, role = Role.RadioButton, onClick = onClick).testTag("theme_$mode"), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(54.dp).clip(TileShape).background(light.bg).border(if (picked) 2.5.dp else 1.dp, outline, TileShape)) {
            if (mode == "system") {
                val dark = remember { appColorsFor(mode, systemDark = true) }
                Canvas(Modifier.fillMaxSize().padding(1.dp)) {
                    drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, dark.bg)
                }
            }
            Row(Modifier.align(Alignment.BottomStart).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.size(14.dp).clip(CircleShape).background(light.accent))
                Box(Modifier.size(14.dp).clip(CircleShape).background(light.surfaceVariant).border(1.dp, light.border.copy(alpha = 0.5f), CircleShape))
            }
        }
        Text(
            name, Modifier.padding(top = 4.dp), fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (picked) c.accent else c.textSecondary, fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal
        )
    }
}

// ── Backup and restore ──────────────────────────────────────────────────────

/** Where backups are saved, as a name and a line below it. */
private fun backupPlace(viewModel: FinanceViewModel, path: String): Pair<String, String> = when {
    path.isEmpty() -> "Phone storage" to viewModel.getBackupFolder(false, "").absolutePath.removePrefix("/storage/emulated/0").trimStart('/')
    path.contains("com.google.android.apps.docs") -> "Google Drive" to "Your picked folder"
    path.contains("onedrive") || path.contains("microsoft") -> "OneDrive" to "Your picked folder"
    path.contains("dropbox") -> "Dropbox" to "Your picked folder"
    path.startsWith("content://") -> "Your folder" to try {
        URLDecoder.decode(DocumentsContract.getTreeDocumentId(Uri.parse(path)), "UTF-8").removePrefix("primary:").ifEmpty { "Phone storage" }
    } catch (_: Exception) {
        path
    }
    else -> "Your folder" to path
}

@Composable
internal fun BackupPage(viewModel: FinanceViewModel, onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var backingUp by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<BackupItem?>(null) }
    var deleting by remember { mutableStateOf<BackupItem?>(null) }
    val folder by viewModel.customBackupPath.collectAsStateWithLifecycle()
    val backups by viewModel.availableBackups.collectAsStateWithLifecycle()
    val lastBackup by viewModel.lastBackupTime.collectAsStateWithLifecycle()
    LaunchedEffect(folder, lastBackup) { viewModel.refreshAvailableBackups() }

    fun restored(ok: Boolean, error: String?) {
        restoring = false
        toast(context, if (ok) "Backup restored" else "Couldn't restore the backup: ${error ?: "unknown error"}")
        viewModel.refreshAvailableBackups()
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            restoring = true
            viewModel.restoreFromBackupUri(context, uri) { ok, error -> restored(ok, error) }
        }
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) try {
            // Keeps access to the folder after a restart. Some phones don't grant all of it, which throws.
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            viewModel.setCustomBackupPath(uri.toString())
        } catch (e: Exception) {
            toast(context, "Couldn't keep access to that folder: ${e.message ?: "unknown error"}. Try a different one.")
        }
    }

    FullPage("Backup and restore", onDismiss, Modifier.testTag("backup_page"), dismissable = !backingUp && !restoring) {
        PillToggle(listOf("Backup", "Restore"), tab, { tab = it }, Modifier.fillMaxWidth(), tags = listOf("backup_tab", "restore_tab"))
        val isPaid by viewModel.isPaidFeaturesEnabled.collectAsStateWithLifecycle()
        val recent = @Composable {
            GroupLabel("Recent backups", Modifier.padding(top = 4.dp), c.textSecondary)
            if (backups.isEmpty()) Text(
                "No backups here yet.", Modifier.fillMaxWidth().padding(vertical = 14.dp), fontSize = 13.sp, color = c.textSecondary, textAlign = TextAlign.Center
            )
            else RowGroup {
                backups.forEach { item ->
                    GroupRow(
                        if (item.isGoogleStorage) Icons.Default.Cloud else Icons.Default.Description, c.textSecondary, friendlyTime(item.timestamp),
                        // Named by the app itself; a file the user put there shows its own name.
                        when { item.name.startsWith("auto_backup") -> "Automatic"; item.name.startsWith("backup_") -> "Manual"; else -> item.name } +
                            " · " + String.format(Locale.getDefault(), "%.0f KB", (item.sizeBytes / 1024.0).coerceAtLeast(1.0)),
                        onClick = { picked = item }
                    ) {
                        IconButton(onClick = { picked = item }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.CloudDownload, contentDescription = "Restore", tint = c.accent, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { deleting = item }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete backup", tint = c.expense, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }

        if (tab == 0) {
            ProGate(isPaid, Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().heroCard(c, c.income, boxInFlat = true).padding(16.dp)) {
                    Text("LAST BACKUP", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = c.textSecondary)
                    Text(if (lastBackup == 0L) "None yet" else friendlyTime(lastBackup), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.text)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            backingUp = true
                            viewModel.executeBackupNow { ok, error ->
                                backingUp = false
                                // A finished backup already shows as a notification.
                                if (!ok) toast(context, "Backup failed: ${error ?: "unknown error"}")
                            }
                        },
                        enabled = !backingUp,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.accent, contentColor = c.bg, disabledContainerColor = c.accent.copy(alpha = 0.5f), disabledContentColor = c.bg
                        ),
                        shape = TileShape, modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        if (backingUp) CircularProgressIndicator(Modifier.size(18.dp), color = c.bg, strokeWidth = 2.dp)
                        else Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (backingUp) "Backing up…" else "Back up now", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
            GroupLabel("Automatic backup", Modifier.padding(top = 4.dp), c.textSecondary)
            ProGate(isPaid, Modifier.fillMaxWidth()) {
                val frequency by viewModel.backupFrequency.collectAsStateWithLifecycle()
                PillToggle(
                    BACKUP_FREQUENCIES.map { it.second }, BACKUP_FREQUENCIES.indexOfFirst { it.first == frequency }.coerceAtLeast(0),
                    { viewModel.setBackupFrequency(BACKUP_FREQUENCIES[it].first) }, Modifier.fillMaxWidth(), height = 46.dp
                )
            }
            GroupLabel("Saved in", Modifier.padding(top = 4.dp), c.textSecondary)
            ProGate(isPaid, Modifier.fillMaxWidth(), onRow = true) {
                val (place, detail) = backupPlace(viewModel, folder)
                val openPicker = {
                    try { pickFolder.launch(null) } catch (e: Throwable) { toast(context, "Couldn't open the folder picker: ${e.message ?: "unknown error"}") }
                }
                RowGroup {
                    GroupRow(
                        if (folder.isEmpty() || place == "Your folder") Icons.Default.Folder else Icons.Default.Cloud, SettingsBlue, place, detail,
                        subtitleLines = 2, onClick = openPicker
                    ) {
                        if (folder.isNotEmpty()) TextButton(onClick = { viewModel.setCustomBackupPath("") }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text("Reset", color = c.textSecondary, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = openPicker, contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Text("Change", color = c.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            recent()
        } else {
            RowGroup {
                GroupRow(
                    Icons.Default.FolderOpen, c.accent, "Restore from a file", "Pick a CSV or JSON backup", Modifier.testTag("restore_pick_file"),
                    onClick = { pickFile.launch(arrayOf("text/csv", "text/comma-separated-values", "application/json", "*/*")) }
                )
            }
            recent()
            GroupLabel("What gets restored", Modifier.padding(top = 4.dp), c.textSecondary)
            RowGroup {
                listOf<Triple<ImageVector, String, String>>(
                    Triple(Icons.Default.AccountBalanceWallet, "Accounts", "All of them, with their types"),
                    Triple(Icons.AutoMirrored.Filled.ReceiptLong, "Records", "With date, amount and category"),
                    Triple(Icons.Default.PieChart, "Budgets", "Monthly limits and expected income"),
                    Triple(Icons.Default.Rule, "Merchant rules", "From a JSON backup"),
                    Triple(Icons.Default.MergeType, "What you have now", "Stays; only missing records are added")
                ).forEach { (icon, title, text) -> GroupRow(icon, c.textSecondary, title, text) }
            }
        }
    }

    picked?.let { item ->
        RestoreQuestion(item, onDismiss = { picked = null }) { replaceAll ->
            picked = null
            restoring = true
            viewModel.executeRestore(item, replaceAll) { ok, error -> restored(ok, error) }
        }
    }
    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            modifier = Modifier.dialogOutline(c),
            containerColor = c.dialogBg,
            title = { Text("Delete this backup?", fontWeight = FontWeight.Bold, color = c.text) },
            text = { Text("${friendlyTime(item.timestamp)}. Your records in the app stay as they are.", fontSize = 14.sp, color = c.textSecondary) },
            confirmButton = { TextButton(onClick = { viewModel.deleteBackup(item); deleting = null }) { Text("Delete", color = c.expense, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel", color = c.textSecondary) } }
        )
    }
    if (restoring) AlertDialog(
        onDismissRequest = {}, confirmButton = {}, modifier = Modifier.dialogOutline(c), containerColor = c.dialogBg,
        text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(color = c.accent)
                Text("Restoring your backup…", color = c.text)
            }
        }
    )
}

/** Asks whether a backup is added to the current data or replaces it. */
@Composable
private fun RestoreQuestion(item: BackupItem, onDismiss: () -> Unit, onRestore: (replaceAll: Boolean) -> Unit) {
    val c = LocalAppColors.current
    var replaceAll by remember { mutableStateOf(false) }
    ModernDialogFrame(
        title = "Restore this backup?",
        icon = Icons.Default.CloudDownload,
        iconColor = if (replaceAll) c.expense else c.accent,
        onDismiss = onDismiss,
        actions = {
            OutlinedButton(
                onClick = onDismiss, shape = ControlShape, border = BorderStroke(1.dp, c.text.copy(alpha = 0.2f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.text), modifier = Modifier.weight(1f)
            ) { Text("Cancel", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { onRestore(replaceAll) }, shape = ControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = if (replaceAll) c.expense else c.accent, contentColor = c.bg), modifier = Modifier.weight(1f)
            ) { Text(if (replaceAll) "Replace all" else "Restore", fontWeight = FontWeight.Bold) }
        }
    ) {
        Text(friendlyTime(item.timestamp), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("Only missing records are added. What you have now stays as it is.", color = c.textSecondary, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth().clip(TileShape).clickable { replaceAll = !replaceAll }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(replaceAll, { replaceAll = it }, colors = CheckboxDefaults.colors(checkedColor = c.expense))
            Column {
                Text("Replace everything instead", color = if (replaceAll) c.expense else c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Deletes the current records first", color = c.textSecondary, fontSize = 12.sp)
            }
        }
    }
}

// ── Export ──────────────────────────────────────────────────────────────────

@Composable
private fun ExportPage(viewModel: FinanceViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    fun export(kind: String, write: suspend () -> Unit) {
        scope.launch {
            try {
                write()
                toast(context, "$kind file saved")
            } catch (e: Exception) {
                toast(context, "$kind export failed: ${e.message}")
            }
        }
    }
    val excel = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri -> if (uri != null) export("Excel") { viewModel.writeExcelToUri(context, uri) } }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) export("PDF") { viewModel.writePdfToUri(context, uri) }
    }
    // Reports its own result, in the notifications.
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.exportBackupToUri(context, uri)
    }
    FullPage("Export", onDismiss, Modifier.testTag("export_page")) {
        val c = LocalAppColors.current
        RowGroup {
            GroupRow(
                Icons.Default.GridOn, c.income, "Excel", "A sheet for each month, with totals and categories", subtitleLines = 2,
                onClick = { excel.launch("autoledger-$today.xlsx") }
            )
            GroupRow(
                Icons.Default.PictureAsPdf, c.expense, "PDF", "The same report, ready to read or print", subtitleLines = 2,
                onClick = { pdf.launch("autoledger-$today.pdf") }
            )
            GroupRow(
                Icons.Default.TableChart, SettingsBlue, "CSV", "Plain records, for other apps", subtitleLines = 2,
                onClick = { csv.launch("autoledger-$today.csv") }
            )
        }
        Text(
            "Excel and PDF also hold the balance carried over, each month's net and closing balance, and your upcoming bills and income.",
            Modifier.padding(horizontal = 8.dp), fontSize = 12.sp, lineHeight = 17.sp, color = c.textSecondary
        )
    }
}
