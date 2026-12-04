@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.doidoi.reptilelog.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.doidoi.reptilelog.AppContainer
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.data.db.NoteTag
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.domain.EntryKind
import com.doidoi.reptilelog.domain.FormError
import com.doidoi.reptilelog.domain.MAX_NOTE_LENGTH
import com.doidoi.reptilelog.ui.components.RoundedCard
import com.doidoi.reptilelog.ui.components.Stepper
import com.doidoi.reptilelog.ui.components.errorLabel
import com.doidoi.reptilelog.ui.components.poopLabel
import com.doidoi.reptilelog.ui.components.shedLabel
import com.doidoi.reptilelog.ui.components.tagLabel
import com.doidoi.reptilelog.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun EntryEditorScreen(
    container: AppContainer,
    entryId: Long,
    initialEpochDay: Long?,
    focus: EntryKind?,
    onDone: () -> Unit,
) {
    val vm: EntryEditorViewModel = viewModel(
        key = "entry-$entryId-$initialEpochDay",
        factory = viewModelFactory { initializer { EntryEditorViewModel(container.repository, entryId, initialEpochDay) } },
    )
    val form by vm.form.collectAsStateWithLifecycle()
    val errors by vm.errors.collectAsStateWithLifecycle()
    val feeders by vm.feeders.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    val emptyMsg = stringResource(R.string.err_empty)
    val zone = ZoneId.systemDefault()
    val scroll = rememberScrollState()

    LaunchedEffect(errors) {
        if (FormError.EMPTY_ENTRY in errors) snackbar.showSnackbar(emptyMsg)
    }
    // Jump to the section the quick-action tile asked for (sections are laid out in this order).
    LaunchedEffect(focus) {
        val fraction = when (focus) {
            EntryKind.POOP, EntryKind.SHED -> 0.35f
            EntryKind.CLIMATE -> 0.6f
            EntryKind.NOTE -> 1f
            else -> 0f
        }
        if (fraction > 0f) { kotlinx.coroutines.delay(150); scroll.animateScrollTo((scroll.maxValue * fraction).toInt()) }
    }

    Scaffold(
        containerColor = Palette.Background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(if (vm.isEditing) R.string.edit_entry else R.string.new_entry)) },
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
                actions = {
                    if (vm.isEditing) IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.delete))
                    }
                    TextButton(onClick = { vm.save(onDone) }, modifier = Modifier.testTag("save")) { Text(stringResource(R.string.save)) }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Palette.Background),
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(scroll).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DateTimeCard(form.timestamp, zone, errors) { ts -> vm.update { it.copy(timestamp = ts) } }

            // Feeding
            RoundedCard(tint = Palette.FeedTint) {
                Text(stringResource(R.string.kind_feeding), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                FeederDropdown(feeders.map { it.id to it.name }, form.feederTypeId) { id -> vm.update { it.copy(feederTypeId = id) } }
                Spacer(Modifier.height(10.dp))
                val offeredErr = errors.firstOrNull { it == FormError.OFFERED_INVALID }
                Stepper(form.offered, { v -> vm.update { it.copy(offered = v) } }, stringResource(R.string.offered),
                    errorText = offeredErr?.let { errorLabel(it) }, modifier = Modifier.testTag("offered"))
                Spacer(Modifier.height(8.dp))
                val eatenErr = errors.firstOrNull {
                    it == FormError.EATEN_INVALID || it == FormError.EATEN_EXCEEDS_OFFERED || it == FormError.EATEN_WITHOUT_OFFERED
                }
                Stepper(form.eaten, { v -> vm.update { it.copy(eaten = v) } }, stringResource(R.string.eaten),
                    errorText = eatenErr?.let { errorLabel(it) }, modifier = Modifier.testTag("eaten"))
                val o = form.offered.toIntOrNull()
                val e = form.eaten.toIntOrNull()
                if (o != null && e != null && e <= o) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (o > 0 && e == 0) stringResource(R.string.refused) else stringResource(R.string.fmt_left, o - e),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (o > 0 && e == 0) Palette.Danger else Palette.TextPrimary,
                        modifier = Modifier.testTag("leftover"),
                    )
                }
                Spacer(Modifier.height(8.dp))
                SwitchRow(stringResource(R.string.calcium), form.calcium) { v -> vm.update { it.copy(calcium = v) } }
                SwitchRow(stringResource(R.string.vitamin), form.vitamin) { v -> vm.update { it.copy(vitamin = v) } }
            }

            // Shed
            RoundedCard(tint = Palette.ShedTint) {
                Text(stringResource(R.string.kind_shed), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Segmented(ShedStatus.entries, form.shed, { shedLabel(it) }) { s -> vm.update { it.copy(shed = s) } }
            }

            // Poop
            RoundedCard {
                Text(stringResource(R.string.kind_poop), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Segmented(PoopStatus.entries, form.poop, { poopLabel(it) }) { p -> vm.update { it.copy(poop = p) } }
            }

            // Climate
            RoundedCard(tint = Palette.ClimateTint) {
                Text(stringResource(R.string.kind_climate), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.climate_hint), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val tErr = errors.firstOrNull { it == FormError.TEMP_INVALID || it == FormError.TEMP_OUT_OF_RANGE }
                    val hErr = errors.firstOrNull { it == FormError.HUMIDITY_INVALID || it == FormError.HUMIDITY_OUT_OF_RANGE }
                    OutlinedTextField(
                        value = form.temperature,
                        onValueChange = { v -> vm.update { it.copy(temperature = v.take(6)) } },
                        label = { Text(stringResource(R.string.temperature)) },
                        suffix = { Text("°C") },
                        singleLine = true,
                        isError = tErr != null,
                        supportingText = tErr?.let { { Text(errorLabel(it)) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = form.humidity,
                        onValueChange = { v -> vm.update { it.copy(humidity = v.take(5)) } },
                        label = { Text(stringResource(R.string.humidity)) },
                        suffix = { Text("%") },
                        singleLine = true,
                        isError = hErr != null,
                        supportingText = hErr?.let { { Text(errorLabel(it)) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Notes
            RoundedCard(tint = Palette.PetTint) {
                Text(stringResource(R.string.kind_note), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteTag.entries.forEach { t ->
                        FilterChip(
                            selected = t in form.tags,
                            onClick = { vm.update { f -> f.copy(tags = if (t in f.tags) f.tags - t else f.tags + t) } },
                            label = { Text(tagLabel(t)) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { v -> vm.update { it.copy(note = v.take(MAX_NOTE_LENGTH)) } },
                    label = { Text(stringResource(R.string.note_hint)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Button(onClick = { vm.save(onDone) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.save)) }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_entry_q)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; scope.launch { vm.delete(onDone) } }) {
                    Text(stringResource(R.string.delete), color = Palette.Danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun DateTimeCard(timestamp: Long, zone: ZoneId, errors: Set<FormError>, onChange: (Long) -> Unit) {
    val zdt = Instant.ofEpochMilli(timestamp).atZone(zone)
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    RoundedCard {
        Text(stringResource(R.string.date_time), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { showDate = true }) {
                Icon(Icons.Outlined.CalendarMonth, null); Spacer(Modifier.width(6.dp))
                Text(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(zdt))
            }
            OutlinedButton(onClick = { showTime = true }) {
                Icon(Icons.Outlined.Schedule, null); Spacer(Modifier.width(6.dp))
                Text(DateTimeFormatter.ofPattern("HH:mm").format(zdt))
            }
        }
        if (FormError.FUTURE_TIME in errors) {
            Text(errorLabel(FormError.FUTURE_TIME), color = MaterialTheme.colorScheme.error)
        }
    }
    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = zdt.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        onChange(d.atTime(zdt.toLocalTime()).atZone(zone).toInstant().toEpochMilli())
                    }
                    showDate = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
    if (showTime) {
        val state = rememberTimePickerState(zdt.hour, zdt.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    val d: LocalDate = zdt.toLocalDate()
                    onChange(d.atTime(LocalTime.of(state.hour, state.minute)).atZone(zone).toInstant().toEpochMilli())
                    showTime = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
private fun FeederDropdown(options: List<Pair<Long, String>>, selected: Long?, onSelect: (Long?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = options.firstOrNull { it.first == selected }?.second ?: stringResource(R.string.feeder_none)
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.feeder_type)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.feeder_none)) }, onClick = { onSelect(null); expanded = false })
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, o ->
            SegmentedButton(
                selected = o == selected,
                onClick = { onSelect(o) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
            ) { Text(label(o), maxLines = 1, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
