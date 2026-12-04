package com.doidoi.reptilelog.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.doidoi.reptilelog.AppContainer
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.domain.DaySummary
import com.doidoi.reptilelog.domain.EntryKind
import com.doidoi.reptilelog.domain.GreetingPeriod
import com.doidoi.reptilelog.ui.BottomBarSpace
import com.doidoi.reptilelog.ui.Routes
import com.doidoi.reptilelog.ui.components.EntryCard
import com.doidoi.reptilelog.ui.components.GeckoArt
import com.doidoi.reptilelog.ui.components.IconBadge
import com.doidoi.reptilelog.ui.components.PetAvatar
import com.doidoi.reptilelog.ui.components.Pill
import com.doidoi.reptilelog.ui.components.RoundedCard
import com.doidoi.reptilelog.ui.components.SectionHeader
import com.doidoi.reptilelog.ui.components.kindIcon
import com.doidoi.reptilelog.ui.components.kindLabel
import com.doidoi.reptilelog.ui.components.kindTint
import com.doidoi.reptilelog.ui.components.poopLabel
import com.doidoi.reptilelog.ui.components.shedLabel
import com.doidoi.reptilelog.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun OverviewScreen(container: AppContainer, onOpenEntry: (String) -> Unit) {
    val vm: OverviewViewModel = viewModel(factory = viewModelFactory { initializer { OverviewViewModel(container.repository) } })
    val s by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var toDelete by remember { mutableStateOf<LogEntry?>(null) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(bottom = BottomBarSpace),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            Surface(onClick = { onOpenEntry(Routes.entry(epochDay = s.selected.toEpochDay())) }, shape = CircleShape,
                color = Palette.Card, shadowElevation = 4.dp, modifier = Modifier.size(56.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, stringResource(R.string.new_entry), tint = Palette.Navy) }
            }
        }
        Text(
            stringResource(
                when (s.greeting) {
                    GreetingPeriod.MORNING -> R.string.greeting_morning
                    GreetingPeriod.AFTERNOON -> R.string.greeting_afternoon
                    GreetingPeriod.EVENING -> R.string.greeting_evening
                },
            ),
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.padding(vertical = 12.dp),
        )

        HeroCard(s.selected == s.today, s.selected, s.pet?.name.orEmpty(), s.pet?.photoPath, s.summary)

        Spacer(Modifier.height(16.dp))
        WeekStrip(s.week, s.selected, s.today, vm::select)

        SectionHeader(stringResource(if (s.selected == s.today) R.string.today_care else R.string.day_care))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile(EntryKind.FEEDING, Modifier.weight(1f)) { onOpenEntry(Routes.entry(epochDay = s.selected.toEpochDay(), focus = it)) }
            QuickTile(EntryKind.POOP, Modifier.weight(1f)) { onOpenEntry(Routes.entry(epochDay = s.selected.toEpochDay(), focus = it)) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile(EntryKind.SHED, Modifier.weight(1f)) { onOpenEntry(Routes.entry(epochDay = s.selected.toEpochDay(), focus = it)) }
            QuickTile(EntryKind.CLIMATE, Modifier.weight(1f)) { onOpenEntry(Routes.entry(epochDay = s.selected.toEpochDay(), focus = it)) }
        }

        Spacer(Modifier.height(12.dp))
        RoundedCard(Modifier.fillMaxWidth(), tint = Palette.PetTint) {
            Text(stringResource(R.string.tab_supplies), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            if (s.lowSupplies.isEmpty()) Text(stringResource(R.string.stock_ok), color = Palette.TextSecondary)
            else s.lowSupplies.forEach { Text(stringResource(R.string.fmt_low_stock, it.name, it.quantity, it.unit), color = Palette.Danger) }
        }

        val listTitle = if (s.selected == s.today) R.string.recent_activity else R.string.day_entries
        val list = if (s.selected == s.today) s.recent else s.dayEntries
        SectionHeader(stringResource(listTitle))
        if (list.isEmpty()) Text(stringResource(R.string.no_entries), color = Palette.TextSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            list.forEach { e ->
                EntryCard(e, e.feederTypeId?.let { s.feederNames[it] },
                    onEdit = { onOpenEntry(Routes.entry(id = e.id)) }, onDelete = { toDelete = e })
            }
        }
    }

    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_entry_q)) },
            confirmButton = {
                TextButton(onClick = { scope.launch { container.repository.entries.delete(e) }; toDelete = null }) {
                    Text(stringResource(R.string.delete), color = Palette.Danger)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun HeroCard(isToday: Boolean, date: LocalDate, petName: String, photo: String?, sum: DaySummary) {
    RoundedCard(Modifier.fillMaxWidth(), tint = Palette.HeroTint) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (isToday) stringResource(R.string.today) else DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(petName.ifBlank { stringResource(R.string.default_pet_name) }, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                val done = listOf(sum.fed, sum.poop != PoopStatus.NONE, sum.latestTempC != null || sum.latestHumidity != null).count { it }
                LinearProgressIndicator(
                    progress = { done / 3f },
                    color = Palette.Green,
                    trackColor = Color(0x22000000),
                    modifier = Modifier.fillMaxWidth(0.8f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                )
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(
                        when {
                            sum.fed -> stringResource(R.string.fmt_fed, sum.eaten, sum.offered)
                            sum.offered > 0 -> stringResource(R.string.refused)
                            else -> stringResource(R.string.not_fed)
                        },
                        if (sum.fed) Palette.Card else Palette.FeedTint, Palette.TextPrimary,
                    )
                    Pill(stringResource(R.string.kind_poop) + " · " + if (sum.poop == PoopStatus.NONE) "—" else poopLabel(sum.poop),
                        if (sum.poop == PoopStatus.ABNORMAL) Palette.Danger else Palette.Card,
                        if (sum.poop == PoopStatus.ABNORMAL) Color.White else Palette.TextPrimary)
                    if (sum.shed != ShedStatus.NONE) Pill(shedLabel(sum.shed), Palette.ShedTint, Palette.ShedAccent)
                    val climate = listOfNotNull(
                        sum.latestTempC?.let { stringResource(R.string.fmt_temp, it) },
                        sum.latestHumidity?.let { stringResource(R.string.fmt_humidity, it) },
                    ).joinToString(" · ").ifEmpty { "—" }
                    Pill(stringResource(R.string.kind_climate) + " · " + climate, Palette.Card, Palette.TextPrimary)
                }
            }
            if (photo == null) GeckoArt(Modifier.size(width = 150.dp, height = 120.dp))
            else PetAvatar(photo, 120.dp, bg = Color(0x33FFFFFF))
        }
    }
}

@Composable
private fun WeekStrip(days: List<LocalDate>, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val locale = Locale.getDefault()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { d ->
            val sel = d == selected
            Surface(
                onClick = { onSelect(d) },
                shape = RoundedCornerShape(20.dp),
                color = if (sel) Palette.Navy else Palette.Card,
                modifier = Modifier.weight(1f),
            ) {
                Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), style = MaterialTheme.typography.labelMedium,
                        color = if (sel) Color.White else Palette.TextPrimary, maxLines = 1)
                    Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge,
                        color = if (sel) Color.White else Palette.TextPrimary)
                    Box(Modifier.size(5.dp).clip(CircleShape)
                        .background(if (d == today) (if (sel) Color.White else Palette.Navy) else Color.Transparent))
                }
            }
        }
    }
}

@Composable
private fun QuickTile(kind: EntryKind, modifier: Modifier, onClick: (EntryKind) -> Unit) {
    val (fg, bg) = kindTint(kind)
    RoundedCard(modifier, tint = bg, onClick = { onClick(kind) }) {
        IconBadge(kindIcon(kind), fg, Color.White, size = 40)
        Spacer(Modifier.height(12.dp))
        Text(kindLabel(kind), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.tap_to_log), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
    }
}
