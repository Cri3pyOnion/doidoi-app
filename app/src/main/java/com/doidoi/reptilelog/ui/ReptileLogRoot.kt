package com.doidoi.reptilelog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.doidoi.reptilelog.AppContainer
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.domain.EntryKind
import com.doidoi.reptilelog.ui.entry.EntryEditorScreen
import com.doidoi.reptilelog.ui.history.HistoryScreen
import com.doidoi.reptilelog.ui.overview.OverviewScreen
import com.doidoi.reptilelog.ui.pet.PetScreen
import com.doidoi.reptilelog.ui.settings.SettingsScreen
import com.doidoi.reptilelog.ui.supplies.SuppliesScreen
import com.doidoi.reptilelog.ui.theme.Palette

object Routes {
    const val OVERVIEW = "overview"
    const val PET = "pet"
    const val HISTORY = "history"
    const val SUPPLIES = "supplies"
    const val SETTINGS = "settings"
    const val ENTRY = "entry?id={id}&epochDay={epochDay}&focus={focus}"
    fun entry(id: Long = 0, epochDay: Long? = null, focus: EntryKind? = null): String =
        "entry?id=$id&epochDay=${epochDay ?: -1}&focus=${focus?.name ?: ""}"
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.OVERVIEW, R.string.tab_overview, Icons.Outlined.GridView),
    Tab(Routes.PET, R.string.tab_pet, Icons.Outlined.Pets),
    Tab(Routes.HISTORY, R.string.tab_history, Icons.Outlined.CalendarMonth),
    Tab(Routes.SUPPLIES, R.string.tab_supplies, Icons.Outlined.Inventory2),
    Tab(Routes.SETTINGS, R.string.tab_settings, Icons.Outlined.Settings),
)

@Composable
fun ReptileLogRoot(container: AppContainer) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route } || route == null

    Box(Modifier.fillMaxSize().background(Palette.Background)) {
        NavHost(nav, startDestination = Routes.OVERVIEW, modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            composable(Routes.OVERVIEW) { OverviewScreen(container, onOpenEntry = { nav.navigate(it) }) }
            composable(Routes.PET) { PetScreen(container) }
            composable(Routes.HISTORY) { HistoryScreen(container, onOpenEntry = { nav.navigate(it) }) }
            composable(Routes.SUPPLIES) { SuppliesScreen(container) }
            composable(Routes.SETTINGS) { SettingsScreen(container) }
            composable(
                Routes.ENTRY,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("epochDay") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("focus") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val args = entry.arguments
                EntryEditorScreen(
                    container = container,
                    entryId = args?.getLong("id") ?: 0L,
                    initialEpochDay = args?.getLong("epochDay")?.takeIf { it >= 0 },
                    focus = args?.getString("focus")?.let { f -> EntryKind.entries.firstOrNull { it.name == f } },
                    onDone = { nav.popBackStack() },
                )
            }
        }
        if (showBar) BottomBar(nav, route, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun BottomBar(nav: NavHostController, route: String?, modifier: Modifier) {
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(36.dp)),
        shape = RoundedCornerShape(36.dp),
        color = Palette.Card,
    ) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            tabs.forEach { tab ->
                val selected = route == tab.route
                Surface(
                    onClick = {
                        if (!selected) nav.navigate(tab.route) {
                            popUpTo(Routes.OVERVIEW) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    shape = RoundedCornerShape(30.dp),
                    color = if (selected) Palette.Background else Palette.Card,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(tab.icon, contentDescription = null, tint = if (selected) Palette.Navy else Palette.TextPrimary)
                        Text(stringResource(tab.label), style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Palette.Navy else Palette.TextPrimary)
                    }
                }
            }
        }
    }
}

/** Bottom padding every tab screen adds so content isn't hidden behind the floating bar. */
val BottomBarSpace = 110.dp
