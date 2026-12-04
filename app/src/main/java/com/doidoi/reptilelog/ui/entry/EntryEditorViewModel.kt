package com.doidoi.reptilelog.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doidoi.reptilelog.data.ReptileRepository
import com.doidoi.reptilelog.data.db.FeederType
import com.doidoi.reptilelog.domain.EntryForm
import com.doidoi.reptilelog.domain.FormError
import com.doidoi.reptilelog.domain.Validation
import com.doidoi.reptilelog.domain.from
import com.doidoi.reptilelog.domain.validate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class EntryEditorViewModel(
    private val repo: ReptileRepository,
    private val entryId: Long,
    initialEpochDay: Long?,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val _form = MutableStateFlow(EntryForm(timestamp = initialTimestamp(initialEpochDay)))
    val form: StateFlow<EntryForm> = _form.asStateFlow()

    private val _errors = MutableStateFlow<Set<FormError>>(emptySet())
    val errors: StateFlow<Set<FormError>> = _errors.asStateFlow()

    private val _loaded = MutableStateFlow(entryId == 0L)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    val feeders: StateFlow<List<FeederType>> =
        repo.feeders.observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val isEditing: Boolean get() = entryId != 0L

    init {
        if (entryId != 0L) viewModelScope.launch {
            repo.entries.byId(entryId)?.let { _form.value = EntryForm.from(it) }
            _loaded.value = true
        }
    }

    private fun initialTimestamp(epochDay: Long?): Long {
        val now = clock()
        if (epochDay == null) return now
        val time = Instant.ofEpochMilli(now).atZone(zone).toLocalTime()
        val day = LocalDate.ofEpochDay(epochDay)
        val ts = day.atTime(time).atZone(zone).toInstant().toEpochMilli()
        return minOf(ts, now) // a future day on the strip still can't produce a future entry
    }

    fun update(transform: (EntryForm) -> EntryForm) {
        _form.value = transform(_form.value)
        if (_errors.value.isNotEmpty()) _errors.value = emptySet()
    }

    fun save(onSaved: () -> Unit) {
        when (val v = _form.value.validate(clock())) {
            is Validation.Errors -> _errors.value = v.errors
            is Validation.Ok -> viewModelScope.launch {
                repo.entries.upsert(v.entry)
                onSaved()
            }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        if (entryId == 0L) return onDeleted()
        viewModelScope.launch {
            repo.entries.byId(entryId)?.let { repo.entries.delete(it) }
            onDeleted()
        }
    }
}
