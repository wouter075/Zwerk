package io.github.wouter075.zwerk.ui.radar

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import io.github.wouter075.zwerk.R
import io.github.wouter075.zwerk.data.knmi.RainLevels
import io.github.wouter075.zwerk.ui.common.formatClock
import java.time.Duration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(
    viewModel: RadarViewModel,
    darkTheme: Boolean,
    onRequestLocation: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val frames = state.data?.frames.orEmpty()
    val frame = frames.getOrNull(state.selectedIndex)

    // Animatie: 0,5 s per beeld, iets langer pauzeren op het laatste beeld.
    LaunchedEffect(state.playing, state.selectedIndex) {
        if (!state.playing) return@LaunchedEffect
        delay(if (state.selectedIndex == frames.lastIndex) 1500 else 500)
        viewModel.advance()
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.zwerk_symbol),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Zwerk")
                        Text(
                            if (state.location.isFallback) "De Bilt (geen locatie)" else "Jouw locatie",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            actions = {
                if (state.location.isFallback) {
                    IconButton(onClick = onRequestLocation) {
                        Icon(Icons.Filled.MyLocation, contentDescription = "Mijn locatie gebruiken")
                    }
                }
                IconButton(onClick = viewModel::refresh, enabled = !state.loading) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Vernieuwen")
                }
            },
        )
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth()) else Spacer(Modifier.height(4.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            RadarMap(
                renderer = state.renderer,
                levels = frame?.levels,
                marker = state.location.point.takeUnless { state.location.isFallback },
                darkTheme = darkTheme,
                modifier = Modifier.fillMaxSize(),
            )

            if (frame != null) {
                val now = frames.getOrNull(state.data?.nowIndex ?: -1)?.time
                val offsetMin = now?.let { Duration.between(it, frame.time).toMinutes() } ?: 0
                val label = buildString {
                    append(formatClock(frame.time))
                    when {
                        offsetMin == 0L -> append(" · nu")
                        offsetMin > 0 -> append(" · verwachting +$offsetMin min")
                        else -> append(" · $offsetMin min")
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (frame.isForecast) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                ) {
                    Text(label, Modifier.padding(horizontal = 14.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                }
            }

            if (state.needsKey) {
                MessageCard(
                    text = "Vul je eigen (gratis) KNMI API-key in om radarbeelden te zien.",
                    action = "Naar instellingen",
                    onAction = onOpenSettings,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else if (state.error != null && state.data == null) {
                MessageCard(
                    text = state.error!!,
                    action = "Opnieuw",
                    onAction = viewModel::refresh,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else if (state.error != null) {
                // Er zijn (oudere) beelden: alleen een compacte melding, de kaart blijft zichtbaar.
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 36.dp),
                ) {
                    Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            state.error!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        IconButton(onClick = viewModel::refresh) {
                            Icon(Icons.Filled.Refresh, "Opnieuw", tint = MaterialTheme.colorScheme.inverseOnSurface)
                        }
                    }
                }
            }
        }

        if (frames.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledIconButton(onClick = viewModel::togglePlay) {
                    Icon(
                        if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.playing) "Pauzeren" else "Afspelen",
                    )
                }
                Spacer(Modifier.width(8.dp))
                @Suppress("DEPRECATION") // De SliderState-variant past slecht bij een extern gestuurde index.
                Slider(
                    value = state.selectedIndex.toFloat(),
                    onValueChange = { viewModel.select(it.toInt()) },
                    valueRange = 0f..frames.lastIndex.coerceAtLeast(1).toFloat(),
                    steps = (frames.size - 2).coerceAtLeast(0),
                    modifier = Modifier.weight(1f),
                )
            }
            Legend(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }

        RainCard(state)
    }
}

@Composable
private fun RainCard(state: RadarUiState) {
    val rain = state.data?.rain
    Card(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Neerslag komende 2 uur", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            val summary = when {
                state.needsKey -> "Beschikbaar zodra je een KNMI API-key hebt ingesteld."
                state.data == null -> if (state.loading) "Bezig met laden…" else "Geen gegevens"
                rain == null -> "Je locatie valt buiten het radarbeeld."
                else -> rainSummary(rain)
            }
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (rain != null) {
                Spacer(Modifier.height(12.dp))
                val selected = state.data.frames.getOrNull(state.selectedIndex)?.time
                RainChart(rain, Modifier.fillMaxWidth().height(130.dp), highlight = selected)
            }
        }
    }
}

@Composable
private fun Legend(modifier: Modifier = Modifier) {
    val labels = mapOf(1 to "0,1", 3 to "1", 6 to "5", 8 to "20", 9 to "50+")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("mm/u", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 6.dp))
        for (level in 1 until RainLevels.COLORS.size) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(6.dp).background(Color(RainLevels.COLORS[level]).copy(alpha = 1f)))
                Text(
                    labels[level] ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MessageCard(text: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.padding(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) { Text(action) }
        }
    }
}
