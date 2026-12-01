package io.github.wouter075.zwerk.ui.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.wouter075.zwerk.data.knmi.KnmiException
import io.github.wouter075.zwerk.data.knmi.RadarData
import io.github.wouter075.zwerk.data.knmi.RadarGrid
import io.github.wouter075.zwerk.data.knmi.RadarRepository
import io.github.wouter075.zwerk.data.location.LocationRepository
import io.github.wouter075.zwerk.data.settings.SettingsRepository
import io.github.wouter075.zwerk.domain.RainPoint
import io.github.wouter075.zwerk.domain.UserLocation

data class RadarUiState(
    val loading: Boolean = false,
    val data: RadarData? = null,
    val renderer: RadarOverlayRenderer? = null,
    val selectedIndex: Int = 0,
    val playing: Boolean = false,
    val location: UserLocation = UserLocation.FALLBACK,
    val needsKey: Boolean = false,
    val error: String? = null,
)

class RadarViewModel(
    private val radar: RadarRepository,
    private val locations: LocationRepository,
    settings: SettingsRepository,
    /** Krijgt verse neerslagpunten voor de echte locatie (voor de widget). */
    private val onFreshRain: suspend (List<RainPoint>) -> Unit = {},
) : ViewModel() {

    private val _state = MutableStateFlow(RadarUiState())
    val state: StateFlow<RadarUiState> = _state.asStateFlow()

    private val refreshTrigger = MutableStateFlow(0)
    private var lastRefresh = 0
    private var rendererGrid: RadarGrid? = null

    init {
        viewModelScope.launch {
            // Debounce: bij het opstarten komen key en locatie vlak na elkaar binnen.
            @OptIn(FlowPreview::class)
            combine(
                settings.effectiveKnmiKey.distinctUntilChanged(),
                locations.location,
                refreshTrigger,
            ) { key, loc, trigger -> Triple(key, loc, trigger) }
                .debounce(300)
                .collectLatest { (key, loc, trigger) ->
                    // Alleen bij een handmatige verversing het netwerk forceren.
                    val forced = trigger != lastRefresh
                    lastRefresh = trigger
                    load(key, loc, forced)
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            locations.refresh()
            refreshTrigger.update { it + 1 }
        }
    }

    fun select(index: Int) = _state.update { it.copy(selectedIndex = index, playing = false) }

    fun togglePlay() = _state.update { s ->
        val restart = !s.playing && s.selectedIndex >= (s.data?.frames?.lastIndex ?: 0)
        s.copy(playing = !s.playing, selectedIndex = if (restart) 0 else s.selectedIndex)
    }

    /** Volgende beeld in de animatie; na het laatste beeld weer naar het begin. */
    fun advance() = _state.update { s ->
        val count = s.data?.frames?.size ?: 0
        if (count == 0) s else s.copy(selectedIndex = (s.selectedIndex + 1) % count)
    }

    private suspend fun load(key: String?, location: UserLocation, force: Boolean) {
        _state.update { it.copy(loading = true, location = location, needsKey = key == null) }
        if (key == null) {
            _state.update { it.copy(loading = false, error = null) }
            return
        }
        try {
            val data = radar.load(key, location.point, force)
            val renderer = if (rendererGrid == data.grid && _state.value.renderer != null) {
                _state.value.renderer
            } else {
                withContext(Dispatchers.Default) { RadarOverlayRenderer(data.grid) }.also { rendererGrid = data.grid }
            }
            _state.update { s ->
                val keepSelection = s.data != null && s.selectedIndex in data.frames.indices &&
                    s.data.frames.getOrNull(s.selectedIndex)?.time == data.frames[s.selectedIndex].time
                s.copy(
                    loading = false,
                    data = data,
                    renderer = renderer,
                    selectedIndex = if (keepSelection) s.selectedIndex else data.nowIndex,
                    error = data.staleReason?.let {
                        val reason = if (it is KnmiException.RateLimited) "KNMI-limiet bereikt" else "Geen verbinding"
                        "$reason, je ziet de laatst opgehaalde beelden."
                    },
                )
            }
            if (data.staleReason == null && !location.isFallback) {
                data.rain?.let { rain -> viewModelScope.launch { runCatching { onFreshRain(rain) } } }
            }
        } catch (e: KnmiException) {
            _state.update { it.copy(loading = false, error = e.message, needsKey = e is KnmiException.MissingKey) }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = "Radarbeelden konden niet worden gelezen: ${e.message}") }
        }
    }
}
