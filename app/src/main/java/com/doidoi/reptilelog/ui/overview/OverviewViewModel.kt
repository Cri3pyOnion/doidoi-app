package com.doidoi.reptilelog.ui.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doidoi.reptilelog.data.ReptileRepository
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.Pet
import com.doidoi.reptilelog.data.db.SupplyItem
import com.doidoi.reptilelog.domain.DaySummary
import com.doidoi.reptilelog.domain.GreetingPeriod
import com.doidoi.reptilelog.domain.dayBounds
import com.doidoi.reptilelog.domain.greetingFor
import com.doidoi.reptilelog.domain.isLow
import com.doidoi.reptilelog.domain.summarizeDay
import com.doidoi.reptilelog.domain.weekStrip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

data class OverviewState(
    val greeting: GreetingPeriod,
    val pet: Pet?,
    val week: List<LocalDate>,
    val selected: LocalDate,
    val today: LocalDate,
    val summary: DaySummary,
    val dayEntries: List<LogEntry>,
    val recent: List<LogEntry>,
    val lowSupplies: List<SupplyItem>,
    val feederNames: Map<Long, String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModel(
    repo: ReptileRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val zone = clock.zone
    private val today = LocalDate.now(clock)
    private val selected = MutableStateFlow(today)

    private val dayEntries = selected.flatMapLatest { d ->
        val (s, e) = dayBounds(d, zone)
        repo.entries.observeBetween(s, e)
    }

    val state: StateFlow<OverviewState> = combine(
        selected,
        dayEntries,
        repo.entries.observeRecent(5),
        repo.supplies.observeAll(),
        combine(repo.pet.observe(), repo.feeders.observeAll()) { p, f -> p to f },
    ) { sel, day, recent, supplies, (pet, feeders) ->
        OverviewState(
            greeting = greetingFor(LocalTime.now(clock)),
            pet = pet,
            week = weekStrip(today),
            selected = sel,
            today = today,
            summary = summarizeDay(sel, day, zone),
            dayEntries = day,
            recent = recent,
            lowSupplies = supplies.filter { it.isLow() },
            feederNames = feeders.associate { it.id to it.name },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initial())

    private fun initial() = OverviewState(
        greetingFor(LocalTime.now(clock)), null, weekStrip(today), today, today,
        summarizeDay(today, emptyList(), zone), emptyList(), emptyList(), emptyList(), emptyMap(),
    )

    fun select(date: LocalDate) { selected.value = date }
}
