@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.doidoi.reptilelog.ui.entry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.doidoi.reptilelog.ui.components.errorLabel
import com.doidoi.reptilelog.ui.components.kindIcon
import com.doidoi.reptilelog.ui.components.kindLabel
import com.doidoi.reptilelog.ui.components.kindTint
import com.doidoi.reptilelog.ui.components.poopLabel
import com.doidoi.reptilelog.ui.components.shedLabel
import com.doidoi.reptilelog.ui.components.tagLabel
import com.doidoi.reptilelog.ui.theme.Palette
import kotlinx.coroutines.delay
import java.time.Instant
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
    var confirmDelete by remember { mutableStateOf(false) }
    val emptyMsg = stringResource(R.string.err_empty)
    val zone = ZoneId.systemDefault()
    val scroll = rememberScrollState()

    LaunchedEffect(errors) { if (FormError.EMPTY_ENTRY in errors) snackbar.showSnackbar(emptyMsg) }
    // Jump to the section the quick-action tile asked for (sections are laid out in this order).
    LaunchedEffect(focus) {
        val fraction = when (focus) {
            EntryKind.SHED -> 0.38f
            EntryKind.POOP -> 0.52f
            EntryKind.CLIMATE -> 0.72f
            EntryKind.NOTE -> 1f
            else -> 0f
        }
        if (fraction > 0f) { delay(200); scroll.animateScrollTo((scroll.maxValue * fraction).toInt()) }
    }

    Scaffold(
        containerColor = Palette.Cream,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Box(Modifier.fillMaxWidth().background(Palette.Cream).imePadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Button(
                    onClick = { vm.save(onDone) },
                    modifier = Modifier.fillMaxWidth().height(56.dp).testTag("save"),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.GeckoOrange, contentColor = Color.White),
                ) {
                    Icon(Icons.Filled.Pets, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.save_record), style = MaterialTheme.typography.titleMedium)
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            EditorHeader(
                isEditing = vm.isEditing,
                timestamp = form.timestamp,
                zone = zone,
                futureError = FormError.FUTURE_TIME in errors,
                onBack = onDone,
                onDelete = { confirmDelete = true },
                onTimestamp = { ts -> vm.update { it.copy(timestamp = ts) } },
            )

            // ---- Feeding
            SectionCard(EntryKind.FEEDING, stringResource(R.string.feeding_sub)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    feeders.forEach { f ->
                        CuteChip(f.name, form.feederTypeId == f.id, Icons.Outlined.BugReport) {
                            vm.update { it.copy(feederTypeId = if (it.feederTypeId == f.id) null else f.id) }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                val offeredErr = errors.firstOrNull { it == FormError.OFFERED_INVALID }
                val eatenErr = errors.firstOrNull {
                    it == FormError.EATEN_INVALID || it == FormError.EATEN_EXCEEDS_OFFERED || it == FormError.EATEN_WITHOUT_OFFERED
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CountDial(stringResource(R.string.offered), form.offered, { v -> vm.update { it.copy(offered = v) } },
                        offeredErr != null, "offered", Modifier.weight(1f))
                    CountDial(stringResource(R.string.eaten), form.eaten, { v -> vm.update { it.copy(eaten = v) } },
                        eatenErr != null, "eaten", Modifier.weight(1f))
                }
                (offeredErr ?: eatenErr)?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(errorLabel(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                val o = form.offered.toIntOrNull()
                val e = form.eaten.toIntOrNull()
                if (o != null && e != null && e <= o) {
                    Spacer(Modifier.height(10.dp))
                    val refused = o > 0 && e == 0
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (refused) Palette.Danger else Palette.GeckoBrown)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("leftover"),
                    ) {
                        Text(
                            if (refused) stringResource(R.string.refused) else stringResource(R.string.fmt_left, o - e),
                            color = Color.White, style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.dusting), style = MaterialTheme.typography.labelMedium, color = Palette.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CuteChip(stringResource(R.string.calcium), form.calcium, Icons.Outlined.Grain) { vm.update { it.copy(calcium = !it.calcium) } }
                    CuteChip(stringResource(R.string.vitamin), form.vitamin, Icons.Outlined.Medication) { vm.update { it.copy(vitamin = !it.vitamin) } }
                }
            }

            // ---- Shed
            SectionCard(EntryKind.SHED, stringResource(R.string.shed_sub)) {
                ChoiceGrid(
                    options = ShedStatus.entries,
                    selected = form.shed,
                    label = { shedLabel(it) },
                    icon = {
                        when (it) {
                            ShedStatus.NONE -> Icons.Outlined.RemoveCircleOutline
                            ShedStatus.PRE_SHED -> Icons.Outlined.Visibility
                            ShedStatus.COMPLETE -> Icons.Outlined.CheckCircle
                            ShedStatus.STUCK -> Icons.Outlined.WarningAmber
                        }
                    },
                    accent = { if (it == ShedStatus.STUCK) Palette.Danger else Palette.ShedAccent },
                ) { s -> vm.update { it.copy(shed = s) } }
            }

            // ---- Poop
            SectionCard(EntryKind.POOP, stringResource(R.string.poop_sub)) {
                ChoiceGrid(
                    options = PoopStatus.entries,
                    selected = form.poop,
                    label = { poopLabel(it) },
                    icon = {
                        when (it) {
                            PoopStatus.NONE -> Icons.Outlined.RemoveCircleOutline
                            PoopStatus.NORMAL -> Icons.Outlined.CheckCircle
                            PoopStatus.ABNORMAL -> Icons.Outlined.WarningAmber
                        }
                    },
                    accent = { if (it == PoopStatus.ABNORMAL) Palette.Danger else Palette.GeckoBrown },
                ) { p -> vm.update { it.copy(poop = p) } }
            }

            // ---- Climate
            SectionCard(EntryKind.CLIMATE, stringResource(R.string.climate_hint)) {
                val tErr = errors.firstOrNull { it == FormError.TEMP_INVALID || it == FormError.TEMP_OUT_OF_RANGE }
                val hErr = errors.firstOrNull { it == FormError.HUMIDITY_INVALID || it == FormError.HUMIDITY_OUT_OF_RANGE }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CuteField(form.temperature, { v -> vm.update { it.copy(temperature = v.take(6)) } }, stringResource(R.string.temperature),
                        Icons.Outlined.Thermostat, "°C", tErr?.let { errorLabel(it) }, Modifier.weight(1f))
                    CuteField(form.humidity, { v -> vm.update { it.copy(humidity = v.take(5)) } }, stringResource(R.string.humidity),
                        Icons.Outlined.WaterDrop, "%", hErr?.let { errorLabel(it) }, Modifier.weight(1f))
                }
            }

            // ---- Notes
            SectionCard(EntryKind.NOTE, stringResource(R.string.note_sub)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    NoteTag.entries.forEach { t ->
                        CuteChip(tagLabel(t), t in form.tags, null) {
                            vm.update { f -> f.copy(tags = if (t in f.tags) f.tags - t else f.tags + t) }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { v -> vm.update { it.copy(note = v.take(MAX_NOTE_LENGTH)) } },
                    placeholder = { Text(stringResource(R.string.note_hint)) },
                    minLines = 3,
                    shape = RoundedCornerShape(18.dp),
                    colors = fieldColors(),
                    isError = FormError.NOTE_TOO_LONG in errors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_entry_q)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.delete(onDone) }) {
                    Text(stringResource(R.string.delete), color = Palette.Danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    focusedBorderColor = Palette.GeckoOrange,
    unfocusedBorderColor = Palette.CreamDeep,
    cursorColor = Palette.GeckoOrange,
)

/** Warm header: back/delete, friendly title, date + time pills, doidoi peeking in. */
@Composable
private fun EditorHeader(
    isEditing: Boolean,
    timestamp: Long,
    zone: ZoneId,
    futureError: Boolean,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onTimestamp: (Long) -> Unit,
) {
    val zdt = Instant.ofEpochMilli(timestamp).atZone(zone)
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFFFE9CF), Color(0xFFFFC58F)))),
    ) {
        Image(
            painterResource(R.drawable.gecko_head), contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.size(150.dp).align(Alignment.BottomEnd).offset(x = 22.dp, y = 26.dp),
        )
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
                Spacer(Modifier.weight(1f))
                if (isEditing) RoundIcon(Icons.Outlined.DeleteOutline, stringResource(R.string.delete), onDelete, tint = Palette.Danger)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(if (isEditing) R.string.editor_title_edit else R.string.editor_title_new),
                style = MaterialTheme.typography.headlineMedium, color = Palette.GeckoBrown,
                modifier = Modifier.fillMaxWidth(0.72f),
            )
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.editor_sub), style = MaterialTheme.typography.bodyMedium,
                color = Palette.GeckoBrown.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth(0.68f))
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderPill(Icons.Outlined.CalendarMonth, DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(zdt)) { showDate = true }
                HeaderPill(Icons.Outlined.Schedule, DateTimeFormatter.ofPattern("HH:mm").format(zdt)) { showTime = true }
            }
            if (futureError) {
                Spacer(Modifier.height(6.dp))
                Text(errorLabel(FormError.FUTURE_TIME), color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(6.dp))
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
                        onTimestamp(d.atTime(zdt.toLocalTime()).atZone(zone).toInstant().toEpochMilli())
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
                    onTimestamp(zdt.toLocalDate().atTime(LocalTime.of(state.hour, state.minute)).atZone(zone).toInstant().toEpochMilli())
                    showTime = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, desc: String, onClick: () -> Unit, tint: Color = Palette.GeckoBrown) {
    Surface(onClick = onClick, shape = CircleShape, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, desc, tint = tint) }
    }
}

@Composable
private fun HeaderPill(icon: ImageVector, text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = Color.White) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Palette.GeckoOrange, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, color = Palette.GeckoBrown)
        }
    }
}

/** Pastel card with an icon badge, title and a friendly subtitle. */
@Composable
private fun SectionCard(kind: EntryKind, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    val (accent, tint) = kindTint(kind)
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, tint),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tint), contentAlignment = Alignment.Center) {
                    Icon(kindIcon(kind), null, tint = accent, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(kindLabel(kind), style = MaterialTheme.typography.titleLarge, color = Palette.TextPrimary)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                }
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun CuteChip(text: String, selected: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        leadingIcon = icon?.let { { Icon(it, null, modifier = Modifier.size(18.dp)) } },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Palette.Cream,
            labelColor = Palette.GeckoBrown,
            iconColor = Palette.GeckoOrange,
            selectedContainerColor = Palette.GeckoOrange,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true, selected = selected,
            borderColor = Palette.CreamDeep, selectedBorderColor = Palette.GeckoOrange,
        ),
    )
}

/** Big number with round −/+ buttons; the number itself can also be typed. */
@Composable
private fun CountDial(label: String, value: String, onChange: (String) -> Unit, isError: Boolean, tag: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(if (isError) Color(0xFFFFE5E5) else Palette.Cream).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.GeckoBrown.copy(alpha = 0.75f))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DialButton(Icons.Filled.Remove, "−") {
                val v = value.trim().toIntOrNull() ?: 0
                onChange(if (v <= 0) "0" else (v - 1).toString())
            }
            BasicTextField(
                value = value,
                onValueChange = { s -> onChange(s.filter { it.isDigit() }.take(3)) },
                singleLine = true,
                textStyle = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Palette.GeckoBrown, textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(Palette.GeckoOrange),
                modifier = Modifier.width(64.dp).testTag(tag),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.Center) {
                        if (value.isEmpty()) Text("–", fontSize = 34.sp, color = Palette.CreamDeep, fontWeight = FontWeight.Bold)
                        inner()
                    }
                },
            )
            DialButton(Icons.Filled.Add, "+") {
                val v = value.trim().toIntOrNull() ?: 0
                onChange((v + 1).coerceAtMost(999).toString())
            }
        }
    }
}

@Composable
private fun DialButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Color.White, shadowElevation = 1.dp, modifier = Modifier.size(38.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, desc, tint = Palette.GeckoOrange) }
    }
}

/** Big tappable tiles instead of cramped segmented buttons. */
@Composable
private fun <T> ChoiceGrid(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    icon: (T) -> ImageVector,
    accent: (T) -> Color,
    onSelect: (T) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val sel = o == selected
            val a = accent(o)
            Surface(
                onClick = { onSelect(o) },
                shape = RoundedCornerShape(20.dp),
                color = if (sel) a else Palette.Cream,
                border = BorderStroke(1.5.dp, if (sel) a else Palette.CreamDeep),
                modifier = Modifier.weight(1f),
            ) {
                Column(Modifier.padding(vertical = 12.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon(o), null, tint = if (sel) Color.White else a, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(label(o), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                        color = if (sel) Color.White else Palette.GeckoBrown, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun CuteField(
    value: String, onChange: (String) -> Unit, label: String, icon: ImageVector, suffix: String, error: String?, modifier: Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, tint = Palette.ClimateAccent) },
        suffix = { Text(suffix) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(18.dp),
        colors = fieldColors(),
        modifier = modifier,
    )
}
