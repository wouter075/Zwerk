package io.github.wouter075.zwerk.ui.forecast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import io.github.wouter075.zwerk.data.location.LocationRepository
import io.github.wouter075.zwerk.data.openmeteo.ForecastException
import io.github.wouter075.zwerk.data.openmeteo.ForecastRepository
import io.github.wouter075.zwerk.domain.DayForecast
import io.github.wouter075.zwerk.domain.UserLocation
import java.time.LocalDate

data class ForecastUiState(
    val loading: Boolean = false,
    val days: List<DayForecast> = emptyList(),
    val location: UserLocation = UserLocation.FALLBACK,
    val error: String? = null,
)

class ForecastViewModel(
    private val forecasts: ForecastRepository,
    private val locations: LocationRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ForecastUiState())
    val state: StateFlow<ForecastUiState> = _state.asStateFlow()

    private val refreshTrigger = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            combine(locations.location, refreshTrigger) { loc, _ -> loc }
                .collectLatest { load(it) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            locations.refresh()
            refreshTrigger.update { it + 1 }
        }
    }

    fun day(date: LocalDate): DayForecast? = _state.value.days.firstOrNull { it.date == date }

    private suspend fun load(location: UserLocation) {
        _state.update { it.copy(loading = true, location = location) }
        try {
            val days = forecasts.load(location.point)
            _state.update { it.copy(loading = false, days = days, error = null) }
        } catch (e: ForecastException) {
            _state.update { it.copy(loading = false, error = e.message) }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = "De weersverwachting kon niet worden gelezen.") }
        }
    }
}
