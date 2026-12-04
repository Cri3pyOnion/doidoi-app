package com.doidoi.reptilelog.ui.history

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.doidoi.reptilelog.AppContainer
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.data.ReptileRepository
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.domain.EntryKind
import com.doidoi.reptilelog.domain.groupByDay
import com.doidoi.reptilelog.domain.kinds
import com.doidoi.reptilelog.domain.monthBounds
import com.doidoi.reptilelog.ui.BottomBarSpace
import com.doidoi.reptilelog.ui.Routes
import com.doidoi.reptilelog.ui.components.EntryCard
import com.doidoi.reptilelog.ui.components.Pill
import com.doidoi.reptilelog.ui.components.kindLabel
import com.doidoi.reptilelog.ui.theme.Palette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

data class HistoryState(
    val month: YearMonth,
    val filter: EntryKind?,
    val days: List<Pair<LocalDate, List<LogEntry>>>,
    val feederNames: Map<Long, String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val repo: ReptileRepository, clock: Clock = Clock.systemDefaultZone()) : ViewModel() {
    private val zone = clock.zone
    private val month = MutableStateFlow(YearMonth.now(clock))
    private val filter = MutableStateFlow<EntryKind?>(null)

    private val monthEntries = month.flatMapLatest { m ->
        val (s, e) = monthBounds(m, zone)
        repo.entries.observeBetween(s, e)
    }

    val state: StateFlow<HistoryState> = combine(month, filter, monthEntries, repo.feeders.observeAll()) { m, f, entries, feeders ->
        val filtered = if (f == null) entries else entries.filter { f in it.kinds() }
        HistoryState(m, f, groupByDay(filtered, zone), feeders.associate { it.id to it.name })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HistoryState(month.value, null, emptyList(), emptyMap()))

    fun setMonth(m: YearMonth) { month.value = m }
    fun setFilter(k: EntryKind?) { filter.value = k }
    fun delete(e: LogEntry) { viewModelScope.launch { repo.entries.delete(e) } }
}

@Composable
fun HistoryScreen(container: AppContainer, onOpenEntry: (String) -> Unit) {
    val vm: HistoryViewModel = viewModel(factory = viewModelFactory { initializer { HistoryViewModel(container.repository) } })
    val s by vm.state.collectAsStateWithLifecycle()
    var filterMenu by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<LogEntry?>(null) }
    val locale = Locale.getDefault()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(30.dp), color = Palette.Card, shadowElevation = 2.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.setMonth(s.month.minusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.prev_month))
                    }
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp), tint = Palette.Navy)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        s.month.format(DateTimeFormatter.ofPattern(stringResource(R.string.month_pattern), locale)),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    IconButton(onClick = { vm.setMonth(s.month.plusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month))
                    }
                }
            }
            Text(stringResource(R.string.tab_history), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).padding(start = 12.dp))
            Box {
                Surface(onClick = { filterMenu = true }, shape = CircleShape,
                    color = if (s.filter != null) Palette.Navy else Palette.Card, shadowElevation = 2.dp, modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.FilterAlt, stringResource(R.string.filter),
                            tint = if (s.filter != null) Palette.Card else Palette.TextPrimary)
                    }
                }
                DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.all)) }, onClick = { vm.setFilter(null); filterMenu = false })
                    EntryKind.entries.forEach { k ->
                        DropdownMenuItem(text = { Text(kindLabel(k)) }, onClick = { vm.setFilter(k); filterMenu = false })
                    }
                }
            }
        }

        if (s.days.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(bottom = BottomBarSpace), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_entries_month), color = Palette.TextSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = BottomBarSpace),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                s.days.forEach { (day, entries) ->
                    item(key = "h$day") {
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(day.dayOfWeek.getDisplayName(TextStyle.FULL, locale), style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(day), color = Palette.TextSecondary,
                                modifier = Modifier.weight(1f))
                            Pill(stringResource(R.string.fmt_items, entries.size), Palette.CardBorder, Palette.TextSecondary)
                        }
                    }
                    items(entries, key = { it.id }) { e ->
                        EntryCard(e, e.feederTypeId?.let { s.feederNames[it] },
                            onEdit = { onOpenEntry(Routes.entry(id = e.id)) }, onDelete = { toDelete = e })
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }

    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_entry_q)) },
            confirmButton = { TextButton(onClick = { vm.delete(e); toDelete = null }) { Text(stringResource(R.string.delete), color = Palette.Danger) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
