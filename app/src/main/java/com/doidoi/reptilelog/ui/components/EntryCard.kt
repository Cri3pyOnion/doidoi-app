package com.doidoi.reptilelog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.domain.kinds
import com.doidoi.reptilelog.domain.leftoverCount
import com.doidoi.reptilelog.domain.refused
import com.doidoi.reptilelog.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun entrySummary(entry: LogEntry, feederName: String?): String {
    val parts = mutableListOf<String>()
    if (entry.offeredCount != null) {
        feederName?.let { parts += it }
        parts += stringResource(R.string.fmt_offered, entry.offeredCount)
        if (entry.refused()) parts += stringResource(R.string.refused)
        else entry.eatenCount?.let {
            parts += stringResource(R.string.fmt_eaten, it)
            parts += stringResource(R.string.fmt_left, entry.leftoverCount() ?: 0)
        }
        if (entry.calcium) parts += stringResource(R.string.calcium)
        if (entry.vitamin) parts += stringResource(R.string.vitamin)
    }
    if (entry.poop != PoopStatus.NONE) parts += stringResource(R.string.kind_poop) + " " + poopLabel(entry.poop)
    if (entry.shed != ShedStatus.NONE) parts += shedLabel(entry.shed)
    entry.temperatureC?.let { parts += stringResource(R.string.fmt_temp, it) }
    entry.humidityPct?.let { parts += stringResource(R.string.fmt_humidity, it) }
    entry.tags.sortedBy { it.ordinal }.forEach { parts += tagLabel(it) }
    return parts.joinToString(" · ")
}

@Composable
fun EntryCard(
    entry: LogEntry,
    feederName: String?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = ZoneId.systemDefault()
    val time = Instant.ofEpochMilli(entry.timestamp).atZone(zone)
    val kinds = entry.kinds().sortedBy { it.ordinal }
    var menu by remember { mutableStateOf(false) }
    RoundedCard(modifier.fillMaxWidth(), onClick = onEdit) {
        Row {
            Box(Modifier.width(4.dp).height(56.dp).clip(RoundedCornerShape(2.dp))
                .background(kinds.firstOrNull()?.let { kindTint(it).first } ?: Palette.CardBorder))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(kinds.map { kindLabel(it) }.joinToString(" · "), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(entrySummary(entry, feederName), style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (entry.note.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(entry.note, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.MoreHoriz, contentDescription = stringResource(R.string.more), tint = Palette.TextSecondary)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.edit)) }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { menu = false; onDelete() })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            kinds.forEach { k -> val (fg, bg) = kindTint(k); IconBadge(kindIcon(k), fg, bg, size = 32) }
            Spacer(Modifier.weight(1f))
            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(16.dp))
            Text(DateTimeFormatter.ofPattern("HH:mm").format(time), color = Palette.TextSecondary,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
