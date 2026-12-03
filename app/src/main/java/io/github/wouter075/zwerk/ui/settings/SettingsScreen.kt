package io.github.wouter075.zwerk.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.wouter075.zwerk.BuildConfig
import io.github.wouter075.zwerk.R
import io.github.wouter075.zwerk.data.knmi.KnmiApi
import io.github.wouter075.zwerk.data.knmi.KnmiDataset
import io.github.wouter075.zwerk.data.knmi.KnmiException
import io.github.wouter075.zwerk.data.settings.SettingsRepository
import io.github.wouter075.zwerk.domain.WidgetStyle
import io.github.wouter075.zwerk.domain.WidgetTextColor
import kotlin.math.roundToInt

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val knmi: KnmiApi,
    /** Tekent de widget opnieuw na een wijziging. */
    private val redrawWidget: suspend () -> Unit,
) : ViewModel() {
    val savedKey: StateFlow<String?> = settings.userKnmiKey
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val widgetStyle: StateFlow<WidgetStyle> = settings.widgetStyle
        .stateIn(viewModelScope, SharingStarted.Eagerly, WidgetStyle())

    fun setWidgetTransparency(percent: Int) {
        viewModelScope.launch {
            settings.setWidgetTransparency(percent)
            redrawWidget()
        }
    }

    fun setWidgetTextColor(color: WidgetTextColor) {
        viewModelScope.launch {
            settings.setWidgetTextColor(color)
            redrawWidget()
        }
    }

    private val _checkResult = MutableStateFlow<String?>(null)
    val checkResult: StateFlow<String?> = _checkResult.asStateFlow()

    fun saveAndCheck(key: String) {
        viewModelScope.launch {
            settings.setKnmiKey(key)
            if (key.isBlank()) {
                _checkResult.value = "Key verwijderd."
                return@launch
            }
            _checkResult.value = "Bezig met controleren…"
            _checkResult.value = try {
                knmi.latestFiles(KnmiDataset.NOWCAST, key.trim(), 1)
                "✓ De key werkt."
            } catch (e: KnmiException) {
                e.message
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val saved by viewModel.savedKey.collectAsStateWithLifecycle()
    val result by viewModel.checkResult.collectAsStateWithLifecycle()
    val input = rememberTextFieldState()
    var initialized by rememberSaveable { mutableStateOf(false) }
    var showKey by rememberSaveable { mutableStateOf(false) }
    val uri = LocalUriHandler.current

    LaunchedEffect(saved) {
        if (!initialized && saved != null) {
            input.setTextAndPlaceCursorAtEnd(saved.orEmpty())
            initialized = true
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Instellingen") })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Section("KNMI API-key") {
                Text(
                    "Zwerk haalt radarbeelden en de neerslagverwachting rechtstreeks bij het KNMI op. " +
                        "Daarvoor heb je een eigen, gratis API-key nodig. De key blijft alleen op dit toestel.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = { uri.openUri("https://developer.dataplatform.knmi.nl/register/") }) {
                    Text("Gratis key aanvragen bij het KNMI")
                }
                OutlinedSecureTextField(
                    state = input,
                    label = { Text("API-key") },
                    textObfuscationMode = if (showKey) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.saveAndCheck(input.text.toString()) }) { Text("Opslaan en controleren") }
                    OutlinedButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Verbergen" else "Tonen") }
                }
                result?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (BuildConfig.DEBUG && BuildConfig.KNMI_DEV_KEY.isNotBlank() && input.text.isBlank()) {
                    Text(
                        "Debug-build: de key uit local.properties wordt gebruikt.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val widgetStyle by viewModel.widgetStyle.collectAsStateWithLifecycle()
            Section("Widget") {
                WidgetSettings(widgetStyle, viewModel::setWidgetTransparency, viewModel::setWidgetTextColor)
            }

            Section("Privacy") {
                Text(
                    "Zwerk bevat geen advertenties, geen tracking en geen analytics. Je locatie wordt alleen " +
                        "op je toestel gebruikt; voor de weersverwachting gaan afgeronde coördinaten naar Open-Meteo.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Section("Bronnen") {
                Text(
                    "• Radar en neerslagverwachting: KNMI Data Platform (CC-BY 4.0)\n" +
                        "• Weersverwachting: KNMI HARMONIE via Open-Meteo (CC-BY 4.0)\n" +
                        "• Kaart: OpenFreeMap, © OpenStreetMap-bijdragers (ODbL)\n" +
                        "• Kaartweergave: MapLibre Native",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Section("Over Zwerk") {
                Image(
                    painter = painterResource(R.drawable.zwerk_logo),
                    contentDescription = "Zwerk-logo",
                    modifier = Modifier.fillMaxWidth().aspectRatio(900f / 916f).clip(RoundedCornerShape(12.dp)),
                )
                Text(
                    "Versie ${BuildConfig.VERSION_NAME} · open source onder de GPL-3.0-licentie.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun WidgetSettings(
    style: WidgetStyle,
    onTransparency: (Int) -> Unit,
    onTextColor: (WidgetTextColor) -> Unit,
) {
    var value by remember(style.transparency) { mutableFloatStateOf(style.transparency.toFloat()) }
    val percent = value.roundToInt()
    Text("Doorzichtigheid: $percent%", style = MaterialTheme.typography.bodyMedium)
    Slider(
        value = value,
        onValueChange = { value = it },
        onValueChangeFinished = { onTransparency(value.roundToInt()) },
        valueRange = 0f..100f,
        steps = 9, // per 10%
        modifier = Modifier.semantics { contentDescription = "Doorzichtigheid van de widget" },
    )
    if (percent >= WidgetStyle.SEE_THROUGH_FROM) {
        Text("Tekstkleur", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                WidgetTextColor.THEME to "Automatisch",
                WidgetTextColor.LIGHT to "Licht",
                WidgetTextColor.DARK to "Donker",
            ).forEach { (color, label) ->
                FilterChip(
                    selected = style.textColor == color,
                    onClick = { onTextColor(color) },
                    label = { Text(label) },
                )
            }
        }
        Text(
            "Automatisch volgt het lichte of donkere thema van je telefoon.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
