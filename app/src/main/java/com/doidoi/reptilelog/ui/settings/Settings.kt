package com.doidoi.reptilelog.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.doidoi.reptilelog.AppContainer
import com.doidoi.reptilelog.BuildConfig
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.backup.CsvExporter
import com.doidoi.reptilelog.backup.ImportError
import com.doidoi.reptilelog.backup.ImportResult
import com.doidoi.reptilelog.data.db.FeederType
import com.doidoi.reptilelog.ui.BottomBarSpace
import com.doidoi.reptilelog.ui.components.RoundedCard
import com.doidoi.reptilelog.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val repo = container.repository
    val feeders by repo.feeders.observeActive().collectAsStateWithLifecycle(emptyList())
    val reminderOn by container.settings.reminderEnabled.collectAsStateWithLifecycle(false)
    val reminderTime by container.settings.reminderTime.collectAsStateWithLifecycle(LocalTime.of(20, 0))
    var showTime by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var feederEdit by remember { mutableStateOf<FeederType?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val msgExported = stringResource(R.string.msg_exported)
    val msgExportFailed = stringResource(R.string.msg_export_failed)
    val msgImportErrors = mapOf(
        ImportError.NOT_A_BACKUP to stringResource(R.string.msg_import_not_backup),
        ImportError.NEWER_VERSION to stringResource(R.string.msg_import_newer),
        ImportError.CORRUPT to stringResource(R.string.msg_import_corrupt),
        ImportError.TOO_LARGE to stringResource(R.string.msg_import_too_large),
    )
    val msgImported = stringResource(R.string.msg_imported)
    val msgNotifDenied = stringResource(R.string.msg_notification_denied)

    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); message = null } }

    fun setReminder(on: Boolean, time: LocalTime) {
        scope.launch {
            container.settings.setReminder(on, time)
            if (on) container.reminders.schedule(time) else container.reminders.cancel()
        }
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) setReminder(true, reminderTime) else { setReminder(false, reminderTime); message = msgNotifDenied }
    }

    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { container.backup.export(it) } }.isSuccess
            }
            message = if (ok) msgExported else msgExportFailed
        }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val names = repo.feeders.getAll().associate { it.id to it.name }
                    val csv = CsvExporter.toCsv(repo.entries.getAll(), names, ZoneId.systemDefault())
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            message = if (ok) msgExported else msgExportFailed
        }
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingImport = uri }

    val stamp = DateTimeFormatter.ofPattern("yyyyMMdd").format(LocalDate.now())

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = BottomBarSpace),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 8.dp))

            RoundedCard(Modifier.fillMaxWidth(), tint = Palette.FeedTint) {
                Text(stringResource(R.string.feeder_types), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                feeders.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(f.name, Modifier.weight(1f))
                        IconButton(onClick = { feederEdit = f }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit)) }
                        IconButton(onClick = { scope.launch { repo.removeFeederType(f) } }) { Icon(Icons.Outlined.Close, stringResource(R.string.delete)) }
                    }
                }
                TextButton(onClick = { feederEdit = FeederType(name = "") }) { Text(stringResource(R.string.add_feeder)) }
            }

            RoundedCard(Modifier.fillMaxWidth(), tint = Palette.ClimateTint) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.daily_reminder), style = MaterialTheme.typography.titleMedium)
                        Text(reminderTime.format(DateTimeFormatter.ofPattern("HH:mm")), color = Palette.TextSecondary)
                    }
                    Switch(checked = reminderOn, onCheckedChange = { on ->
                        if (on && Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else setReminder(on, reminderTime)
                    })
                }
                TextButton(onClick = { showTime = true }) { Text(stringResource(R.string.change_time)) }
            }

            RoundedCard(Modifier.fillMaxWidth(), tint = Palette.HeroTint) {
                Text(stringResource(R.string.data), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.data_hint), color = Palette.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { exportJson.launch("doidoi-backup-$stamp.json") }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_backup)) }
                OutlinedButton(onClick = { importJson.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.import_backup))
                }
                OutlinedButton(onClick = { exportCsv.launch("doidoi-log-$stamp.csv") }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_csv)) }
            }

            RoundedCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.about), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.fmt_version, BuildConfig.VERSION_NAME), color = Palette.TextSecondary)
                Text(stringResource(R.string.privacy_note), color = Palette.TextSecondary)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = BottomBarSpace))
    }

    if (showTime) {
        val state = rememberTimePickerState(reminderTime.hour, reminderTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = { setReminder(reminderOn, LocalTime.of(state.hour, state.minute)); showTime = false }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state) },
        )
    }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.import_backup)) },
            text = { Text(stringResource(R.string.import_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        val r = withContext(Dispatchers.IO) {
                            runCatching { context.contentResolver.openInputStream(uri)!!.use { container.backup.import(it) } }
                                .getOrElse { ImportResult.Failure(ImportError.CORRUPT) }
                        }
                        message = when (r) {
                            is ImportResult.Success -> String.format(msgImported, r.entries)
                            is ImportResult.Failure -> msgImportErrors.getValue(r.reason)
                        }
                    }
                }) { Text(stringResource(R.string.import_confirm), color = Palette.Danger) }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    feederEdit?.let { f ->
        var name by remember(f) { mutableStateOf(f.name) }
        AlertDialog(
            onDismissRequest = { feederEdit = null },
            title = { Text(stringResource(if (f.id == 0L) R.string.add_feeder else R.string.edit)) },
            text = { OutlinedTextField(name, { name = it.take(30) }, singleLine = true, label = { Text(stringResource(R.string.feeder_type)) }) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    scope.launch { repo.feeders.upsert(f.copy(name = name.trim())) }
                    feederEdit = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { feederEdit = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
