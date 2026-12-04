package com.doidoi.reptilelog.ui.supplies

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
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
import com.doidoi.reptilelog.data.db.SupplyItem
import com.doidoi.reptilelog.domain.isLow
import com.doidoi.reptilelog.ui.BottomBarSpace
import com.doidoi.reptilelog.ui.components.Pill
import com.doidoi.reptilelog.ui.components.RoundedCard
import com.doidoi.reptilelog.ui.theme.Palette
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val MAX_STOCK = 99_999

fun sortSupplies(items: List<SupplyItem>): List<SupplyItem> =
    items.sortedWith(compareBy<SupplyItem> { !it.isLow() }.thenBy { it.name.lowercase() })

class SuppliesViewModel(private val repo: ReptileRepository, private val clock: () -> Long = System::currentTimeMillis) : ViewModel() {
    val items: StateFlow<List<SupplyItem>> =
        repo.supplies.observeAll().map(::sortSupplies).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun adjust(item: SupplyItem, delta: Int) {
        viewModelScope.launch {
            repo.supplies.upsert(item.copy(quantity = (item.quantity + delta).coerceIn(0, MAX_STOCK), updatedAt = clock()))
        }
    }

    fun save(item: SupplyItem) {
        viewModelScope.launch { repo.supplies.upsert(item.copy(quantity = item.quantity.coerceIn(0, MAX_STOCK), updatedAt = clock())) }
    }

    fun delete(item: SupplyItem) { viewModelScope.launch { repo.supplies.delete(item) } }
}

@Composable
fun SuppliesScreen(container: AppContainer) {
    val vm: SuppliesViewModel = viewModel(factory = viewModelFactory { initializer { SuppliesViewModel(container.repository) } })
    val items by vm.items.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<SupplyItem?>(null) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(bottom = BottomBarSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.tab_supplies), style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
            Surface(onClick = { editing = SupplyItem(name = "", quantity = 0, unit = "", updatedAt = 0) },
                shape = CircleShape, color = Palette.Card, shadowElevation = 4.dp, modifier = Modifier.size(56.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, stringResource(R.string.add_supply), tint = Palette.Navy) }
            }
        }
        Text(stringResource(R.string.supplies_hint), color = Palette.TextSecondary)
        if (items.isEmpty()) Text(stringResource(R.string.no_supplies), color = Palette.TextSecondary)
        items.forEach { item ->
            RoundedCard(Modifier.fillMaxWidth(), tint = if (item.isLow()) Palette.PetTint else null, onClick = { editing = item }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            if (item.isLow()) { Spacer(Modifier.width(8.dp)); Pill(stringResource(R.string.low_stock), Palette.Danger, Color.White) }
                        }
                        Text("${item.quantity} ${item.unit}", style = MaterialTheme.typography.headlineMedium)
                        if (item.note.isNotBlank()) Text(item.note, color = Palette.TextSecondary)
                    }
                    FilledTonalIconButton(onClick = { vm.adjust(item, -1) }) { Icon(Icons.Filled.Remove, "−") }
                    FilledTonalIconButton(onClick = { vm.adjust(item, 1) }) { Icon(Icons.Filled.Add, "+") }
                }
            }
        }
    }

    editing?.let { item ->
        SupplyDialog(item, onDismiss = { editing = null }, onSave = { vm.save(it); editing = null },
            onDelete = if (item.id != 0L) ({ vm.delete(item); editing = null }) else null)
    }
}

@Composable
private fun SupplyDialog(item: SupplyItem, onDismiss: () -> Unit, onSave: (SupplyItem) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(item.name) }
    var qty by remember { mutableStateOf(item.quantity.toString()) }
    var unit by remember { mutableStateOf(item.unit) }
    var low by remember { mutableStateOf(item.lowThreshold?.toString() ?: "") }
    var note by remember { mutableStateOf(item.note) }
    val valid = name.isNotBlank() && qty.toIntOrNull() != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (item.id == 0L) R.string.add_supply else R.string.edit_supply)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text(stringResource(R.string.supply_name)) }, singleLine = true)
                OutlinedTextField(qty, { qty = it.filter(Char::isDigit).take(5) }, label = { Text(stringResource(R.string.quantity)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(unit, { unit = it.take(10) }, label = { Text(stringResource(R.string.unit)) }, singleLine = true)
                OutlinedTextField(low, { low = it.filter(Char::isDigit).take(5) }, label = { Text(stringResource(R.string.low_threshold)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(note, { note = it.take(200) }, label = { Text(stringResource(R.string.kind_note)) })
                Spacer(Modifier.height(4.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(item.copy(name = name.trim(), quantity = qty.toInt(), unit = unit.trim(), lowThreshold = low.toIntOrNull(), note = note.trim()))
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = Palette.Danger) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}
