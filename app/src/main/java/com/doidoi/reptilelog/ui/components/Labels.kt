package com.doidoi.reptilelog.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.data.db.NoteTag
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.Sex
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.domain.EntryKind
import com.doidoi.reptilelog.domain.FormError
import com.doidoi.reptilelog.ui.theme.Palette

@Composable
fun kindLabel(k: EntryKind): String = stringResource(
    when (k) {
        EntryKind.FEEDING -> R.string.kind_feeding
        EntryKind.POOP -> R.string.kind_poop
        EntryKind.SHED -> R.string.kind_shed
        EntryKind.CLIMATE -> R.string.kind_climate
        EntryKind.NOTE -> R.string.kind_note
    },
)

fun kindIcon(k: EntryKind): ImageVector = when (k) {
    EntryKind.FEEDING -> Icons.Outlined.Restaurant
    EntryKind.POOP -> Icons.Outlined.WaterDrop
    EntryKind.SHED -> Icons.Outlined.Spa
    EntryKind.CLIMATE -> Icons.Outlined.Thermostat
    EntryKind.NOTE -> Icons.Outlined.Notes
}

fun kindTint(k: EntryKind): Pair<Color, Color> = when (k) {
    EntryKind.FEEDING -> Palette.FeedAccent to Palette.FeedTint
    EntryKind.POOP -> Palette.GeckoSpot to Color(0xFFF3ECE4)
    EntryKind.SHED -> Palette.ShedAccent to Palette.ShedTint
    EntryKind.CLIMATE -> Palette.ClimateAccent to Palette.ClimateTint
    EntryKind.NOTE -> Palette.PetAccent to Palette.PetTint
}

@Composable
fun shedLabel(s: ShedStatus): String = stringResource(
    when (s) {
        ShedStatus.NONE -> R.string.none
        ShedStatus.PRE_SHED -> R.string.shed_pre
        ShedStatus.COMPLETE -> R.string.shed_complete
        ShedStatus.STUCK -> R.string.shed_stuck
    },
)

@Composable
fun poopLabel(p: PoopStatus): String = stringResource(
    when (p) {
        PoopStatus.NONE -> R.string.none
        PoopStatus.NORMAL -> R.string.poop_normal
        PoopStatus.ABNORMAL -> R.string.poop_abnormal
    },
)

@Composable
fun tagLabel(t: NoteTag): String = stringResource(
    when (t) {
        NoteTag.APPETITE_GOOD -> R.string.tag_appetite_good
        NoteTag.APPETITE_POOR -> R.string.tag_appetite_poor
        NoteTag.PUSHED_HIDE -> R.string.tag_pushed_hide
        NoteTag.ACTIVE -> R.string.tag_active
        NoteTag.HIDING -> R.string.tag_hiding
    },
)

@Composable
fun sexLabel(s: Sex): String = stringResource(
    when (s) {
        Sex.UNKNOWN -> R.string.sex_unknown
        Sex.MALE -> R.string.sex_male
        Sex.FEMALE -> R.string.sex_female
    },
)

@Composable
fun errorLabel(e: FormError): String = stringResource(
    when (e) {
        FormError.EMPTY_ENTRY -> R.string.err_empty
        FormError.OFFERED_INVALID -> R.string.err_count
        FormError.EATEN_INVALID -> R.string.err_count
        FormError.EATEN_WITHOUT_OFFERED -> R.string.err_eaten_without_offered
        FormError.EATEN_EXCEEDS_OFFERED -> R.string.err_eaten_exceeds
        FormError.TEMP_INVALID -> R.string.err_number
        FormError.TEMP_OUT_OF_RANGE -> R.string.err_temp_range
        FormError.HUMIDITY_INVALID -> R.string.err_number
        FormError.HUMIDITY_OUT_OF_RANGE -> R.string.err_humidity_range
        FormError.FUTURE_TIME -> R.string.err_future
        FormError.NOTE_TOO_LONG -> R.string.err_note_long
    },
)
