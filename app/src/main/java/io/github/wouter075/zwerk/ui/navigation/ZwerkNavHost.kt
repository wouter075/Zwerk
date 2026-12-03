package io.github.wouter075.zwerk.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.wouter075.zwerk.AppContainer
import io.github.wouter075.zwerk.ui.forecast.DayDetailScreen
import io.github.wouter075.zwerk.ui.forecast.ForecastScreen
import io.github.wouter075.zwerk.ui.forecast.ForecastViewModel
import io.github.wouter075.zwerk.ui.radar.RadarScreen
import io.github.wouter075.zwerk.ui.radar.RadarViewModel
import io.github.wouter075.zwerk.ui.settings.SettingsScreen
import io.github.wouter075.zwerk.ui.settings.SettingsViewModel
import java.time.LocalDate

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    RADAR("radar", "Radar", Icons.Filled.Radar),
    FORECAST("forecast", "Verwachting", Icons.Filled.CalendarMonth),
    SETTINGS("settings", "Instellingen", Icons.Filled.Settings),
}

@Composable
fun ZwerkNavHost(container: AppContainer, darkTheme: Boolean, onRequestLocation: () -> Unit) {
    val nav = rememberNavController()

    // ViewModels op activity-niveau, zodat ze tussen tabbladen behouden blijven.
    val radarVm: RadarViewModel = viewModel(factory = viewModelFactory {
        initializer {
            RadarViewModel(
                container.radarRepository,
                container.locationRepository,
                container.settingsRepository,
                onFreshRain = container.widgetUpdater::publishFromApp,
            )
        }
    })
    val forecastVm: ForecastViewModel = viewModel(factory = viewModelFactory {
        initializer { ForecastViewModel(container.forecastRepository, container.locationRepository) }
    })
    val settingsVm: SettingsViewModel = viewModel(factory = viewModelFactory {
        initializer { SettingsViewModel(container.settingsRepository, container.knmiApi, container.widgetUpdater::redraw) }
    })

    fun openTab(tab: Tab) {
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            val entry by nav.currentBackStackEntryAsState()
            NavigationBar {
                Tab.entries.forEach { tab ->
                    val selected = entry?.destination?.hierarchy?.any {
                        it.route == tab.route || (tab == Tab.FORECAST && it.route?.startsWith("day/") == true)
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { openTab(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.RADAR.route, modifier = Modifier.padding(padding)) {
            composable(Tab.RADAR.route) {
                RadarScreen(
                    viewModel = radarVm,
                    darkTheme = darkTheme,
                    onRequestLocation = onRequestLocation,
                    onOpenSettings = { openTab(Tab.SETTINGS) },
                )
            }
            composable(Tab.FORECAST.route) {
                ForecastScreen(forecastVm, onDayClick = { date -> nav.navigate("day/$date") })
            }
            composable("day/{date}") { entry ->
                val date = entry.arguments?.getString("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                DayDetailScreen(day = date?.let { forecastVm.day(it) }, onBack = { nav.popBackStack() })
            }
            composable(Tab.SETTINGS.route) { SettingsScreen(settingsVm) }
        }
    }
}
