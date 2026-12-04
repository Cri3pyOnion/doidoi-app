@file:OptIn(ExperimentalMaterial3Api::class)

package com.doidoi.reptilelog.ui.pet

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.doidoi.reptilelog.AppContainer
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.backup.PET_PHOTO_FILE
import com.doidoi.reptilelog.data.ReptileRepository
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.Pet
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.Sex
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.domain.FeedingStats
import com.doidoi.reptilelog.domain.daysSince
import com.doidoi.reptilelog.domain.feedingStats
import com.doidoi.reptilelog.domain.lastMatching
import com.doidoi.reptilelog.ui.BottomBarSpace
import com.doidoi.reptilelog.ui.components.PetAvatar
import com.doidoi.reptilelog.ui.components.RoundedCard
import com.doidoi.reptilelog.ui.components.sexLabel
import com.doidoi.reptilelog.ui.components.shedLabel
import com.doidoi.reptilelog.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

data class PetStats(
    val daysSinceFeeding: Int?,
    val lastShed: LogEntry?,
    val daysSinceShed: Int?,
    val lastPoop: LogEntry?,
    val daysSincePoop: Int?,
    val last30: FeedingStats,
    val latestTempC: Double?,
    val latestHumidity: Int?,
    val totalEntries: Int,
)

fun computeStats(all: List<LogEntry>, clock: Clock): PetStats {
    val zone = clock.zone
    val today = LocalDate.now(clock)
    val since30 = today.minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli()
    val lastFeed = lastMatching(all) { it.offeredCount != null }
    val lastShed = lastMatching(all) { it.shed == ShedStatus.COMPLETE || it.shed == ShedStatus.STUCK }
    val lastPoop = lastMatching(all) { it.poop != PoopStatus.NONE }
    val lastClimate = lastMatching(all) { it.temperatureC != null || it.humidityPct != null }
    return PetStats(
        daysSinceFeeding = daysSince(lastFeed?.timestamp, today, zone),
        lastShed = lastShed,
        daysSinceShed = daysSince(lastShed?.timestamp, today, zone),
        lastPoop = lastPoop,
        daysSincePoop = daysSince(lastPoop?.timestamp, today, zone),
        last30 = feedingStats(all.filter { it.timestamp >= since30 }),
        latestTempC = lastMatching(all) { it.temperatureC != null }?.temperatureC ?: lastClimate?.temperatureC,
        latestHumidity = lastMatching(all) { it.humidityPct != null }?.humidityPct,
        totalEntries = all.size,
    )
}

class PetViewModel(
    private val repo: ReptileRepository,
    private val filesDir: File,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    val pet: StateFlow<Pet> = repo.pet.observe().map { it ?: Pet() }.stateIn(viewModelScope, SharingStarted.Eagerly, Pet())
    val stats: StateFlow<PetStats> = repo.entries.observeAll().map { computeStats(it, clock) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, computeStats(emptyList(), clock))

    fun save(p: Pet) { viewModelScope.launch { repo.pet.upsert(p.copy(id = 1)) } }

    /** Decode, downscale (longest side ≤ 1024 px) and re-encode as JPEG into app-private storage. */
    fun setPhoto(open: () -> InputStream?) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    val longest = maxOf(bounds.outWidth, bounds.outHeight)
                    if (longest <= 0) return@runCatching false
                    var sample = 1
                    while (longest / (sample * 2) >= 1024) sample *= 2
                    val decoded = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                        ?: return@runCatching false
                    val scale = 1024f / maxOf(decoded.width, decoded.height)
                    val bmp = if (scale < 1f) Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true) else decoded
                    File(filesDir, PET_PHOTO_FILE).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                    true
                }.getOrDefault(false)
            }
            if (ok) repo.pet.upsert(pet.value.copy(photoPath = File(filesDir, PET_PHOTO_FILE).absolutePath))
        }
    }
}

@Composable
fun PetScreen(container: AppContainer) {
    val vm: PetViewModel = viewModel(factory = viewModelFactory { initializer { PetViewModel(container.repository, container.filesDir) } })
    val pet by vm.pet.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) vm.setPhoto { context.contentResolver.openInputStream(uri) }
    }
    val dateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(bottom = BottomBarSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.tab_pet), style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { editing = true }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit)) }
        }
        RoundedCard(Modifier.fillMaxWidth(), tint = Palette.HeroTint) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = androidx.compose.foundation.shape.CircleShape, color = Color.Transparent) {
                    PetAvatar(pet.photoPath, 140.dp, bg = Color(0x55FFFFFF))
                }
                Text(stringResource(R.string.tap_change_photo), style = MaterialTheme.typography.labelMedium, color = Palette.TextSecondary)
                Spacer(Modifier.height(8.dp))
                Text(pet.name.ifBlank { stringResource(R.string.default_pet_name) }, style = MaterialTheme.typography.headlineMedium)
                val details = buildList {
                    if (pet.species.isNotBlank()) add(pet.species)
                    if (pet.sex != Sex.UNKNOWN) add(sexLabel(pet.sex))
                    pet.hatchEpochDay?.let { add(ageText(LocalDate.ofEpochDay(it))) }
                    pet.acquiredEpochDay?.let {
                        add(stringResource(R.string.fmt_home_days, java.time.temporal.ChronoUnit.DAYS.between(LocalDate.ofEpochDay(it), LocalDate.now()).toInt()))
                    }
                }
                Text(details.joinToString(" · "), color = Palette.TextSecondary)
            }
        }
        StatCard(Palette.FeedTint, stringResource(R.string.last_feeding), stats.daysSinceFeeding?.let { daysAgo(it) } ?: "—")
        StatCard(
            Palette.ShedTint, stringResource(R.string.last_shed),
            stats.lastShed?.let { e ->
                dateFmt.format(Instant.ofEpochMilli(e.timestamp).atZone(java.time.ZoneId.systemDefault())) + " · " +
                    shedLabel(e.shed) + " · " + daysAgo(stats.daysSinceShed ?: 0)
            } ?: "—",
            valueColor = if (stats.lastShed?.shed == ShedStatus.STUCK) Palette.Danger else Palette.TextPrimary,
        )
        StatCard(Color.White, stringResource(R.string.last_poop), stats.daysSincePoop?.let { daysAgo(it) } ?: "—")
        val f = stats.last30
        StatCard(
            Palette.PetTint, stringResource(R.string.last_30_days),
            stringResource(R.string.fmt_stats30, f.offered, f.eaten, f.refusals) +
                (f.acceptanceRate?.let { " · " + stringResource(R.string.fmt_rate, (it * 100).toInt()) } ?: ""),
        )
        StatCard(
            Palette.ClimateTint, stringResource(R.string.latest_climate),
            listOfNotNull(
                stats.latestTempC?.let { stringResource(R.string.fmt_temp, it) },
                stats.latestHumidity?.let { stringResource(R.string.fmt_humidity, it) },
            ).joinToString(" · ").ifEmpty { "—" },
        )
        Text(stringResource(R.string.fmt_total_entries, stats.totalEntries), color = Palette.TextSecondary)
    }

    if (editing) PetEditDialog(pet, onDismiss = { editing = false }, onSave = { vm.save(it); editing = false })
}

@Composable
private fun daysAgo(d: Int): String = when (d) {
    0 -> stringResource(R.string.today)
    else -> stringResource(R.string.fmt_days_ago, d)
}

@Composable
private fun ageText(hatch: LocalDate): String {
    val p = Period.between(hatch, LocalDate.now())
    return if (p.years > 0) stringResource(R.string.fmt_age_years, p.years, p.months) else stringResource(R.string.fmt_age_months, p.months)
}

@Composable
private fun StatCard(tint: Color, title: String, value: String, valueColor: Color = Palette.TextPrimary) {
    RoundedCard(Modifier.fillMaxWidth(), tint = tint) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor)
    }
}

@Composable
private fun PetEditDialog(pet: Pet, onDismiss: () -> Unit, onSave: (Pet) -> Unit) {
    var p by remember { mutableStateOf(pet) }
    var pickFor by remember { mutableStateOf<String?>(null) }
    val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_pet)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(p.name, { p = p.copy(name = it.take(40)) }, label = { Text(stringResource(R.string.pet_name)) }, singleLine = true)
                OutlinedTextField(p.species, { p = p.copy(species = it.take(60)) }, label = { Text(stringResource(R.string.pet_species)) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Sex.entries.forEach { s -> FilterChip(selected = p.sex == s, onClick = { p = p.copy(sex = s) }, label = { Text(sexLabel(s)) }) }
                }
                OutlinedButton(onClick = { pickFor = "hatch" }) {
                    Text(stringResource(R.string.hatch_date) + ": " + (p.hatchEpochDay?.let { fmt.format(LocalDate.ofEpochDay(it)) } ?: "—"))
                }
                OutlinedButton(onClick = { pickFor = "acquired" }) {
                    Text(stringResource(R.string.acquired_date) + ": " + (p.acquiredEpochDay?.let { fmt.format(LocalDate.ofEpochDay(it)) } ?: "—"))
                }
                OutlinedTextField(p.note, { p = p.copy(note = it.take(500)) }, label = { Text(stringResource(R.string.kind_note)) }, minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(p) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    pickFor?.let { which ->
        val initial = (if (which == "hatch") p.hatchEpochDay else p.acquiredEpochDay)?.let { LocalDate.ofEpochDay(it) }
        val state = rememberDatePickerState(initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickFor = null },
            confirmButton = {
                TextButton(onClick = {
                    val day = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    p = if (which == "hatch") p.copy(hatchEpochDay = day) else p.copy(acquiredEpochDay = day)
                    pickFor = null
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickFor = null }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
}
