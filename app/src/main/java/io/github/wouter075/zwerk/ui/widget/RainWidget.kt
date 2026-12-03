package io.github.wouter075.zwerk.ui.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.first
import io.github.wouter075.zwerk.MainActivity
import io.github.wouter075.zwerk.R
import io.github.wouter075.zwerk.ZwerkApp
import io.github.wouter075.zwerk.domain.RainPoint
import io.github.wouter075.zwerk.domain.WidgetStyle
import io.github.wouter075.zwerk.domain.WidgetTextColor
import io.github.wouter075.zwerk.ui.common.formatClock
import io.github.wouter075.zwerk.ui.radar.rainSummary
import java.time.Instant

/** Widget met de neerslagverwachting voor de komende 2 uur. */
class RainWidget : GlanceAppWidget() {

    // Exact: LocalSize is de echte afmeting, zodat de grafiek-bitmap precies past en niet wordt uitgerekt.
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val updater = (context.applicationContext as ZwerkApp).container.widgetUpdater
        updater.loadSaved()
        val firstStyle = updater.style.first()
        provideContent {
            val snapshot by updater.snapshots.collectAsState()
            val style by updater.style.collectAsState(firstStyle)
            GlanceTheme { WidgetContent(snapshot, style) }
        }
    }

    companion object {
        /** Vanaf deze hoogte past de grafiek onder de kop. */
        private val MIN_HEIGHT_FOR_CHART = 110.dp
        private val PADDING = 12.dp
        private val HEADER = 36.dp
        private val GAP = 6.dp

        @Composable
        private fun WidgetContent(snapshot: WidgetSnapshot?, style: WidgetStyle) {
            val context = LocalContext.current
            val size = LocalSize.current
            val now = Instant.now()
            val points = snapshot?.let { visiblePoints(it.rainPoints(), now) }.orEmpty()
            val (title, detail) = texts(snapshot, points)

            val dark = context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            val themeBackground = GlanceTheme.colors.widgetBackground
            val background = if (style.transparency == 0) {
                themeBackground
            } else {
                ColorProvider(themeBackground.getColor(context).copy(alpha = 1f - style.transparency / 100f))
            }
            val custom = when (style.effectiveTextColor) {
                WidgetTextColor.THEME -> null
                WidgetTextColor.LIGHT -> ColorProvider(Color.White)
                WidgetTextColor.DARK -> ColorProvider(Color.Black)
            }
            val titleColor = custom ?: GlanceTheme.colors.onSurface
            // Op een achtergrondfoto is de gewone grijstint te zwak.
            val detailColor = custom
                ?: if (style.isSeeThrough) GlanceTheme.colors.onSurface else GlanceTheme.colors.onSurfaceVariant

            Column(
                GlanceModifier.fillMaxSize()
                    .background(background)
                    .cornerRadius(16.dp)
                    .padding(PADDING)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Row(GlanceModifier.fillMaxWidth().height(HEADER), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        ImageProvider(R.drawable.zwerk_symbol),
                        contentDescription = null,
                        modifier = GlanceModifier.size(28.dp).cornerRadius(8.dp),
                    )
                    Spacer(GlanceModifier.width(10.dp))
                    Column(GlanceModifier.defaultWeight()) {
                        Text(
                            title,
                            maxLines = 1,
                            style = TextStyle(
                                color = titleColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        if (detail.isNotEmpty()) {
                            Text(
                                detail,
                                maxLines = 1,
                                style = TextStyle(color = detailColor, fontSize = 11.sp),
                            )
                        }
                    }
                    Image(
                        ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = "Vernieuwen",
                        colorFilter = ColorFilter.tint(detailColor),
                        modifier = GlanceModifier.size(32.dp).padding(6.dp).clickable(actionRunCallback<RefreshAction>()),
                    )
                }

                val chartHeight = size.height - PADDING * 2 - HEADER - GAP
                if (points.isNotEmpty() && size.height >= MIN_HEIGHT_FOR_CHART && chartHeight > 24.dp) {
                    Spacer(GlanceModifier.height(GAP))
                    val chartWidth = size.width - PADDING * 2
                    val bitmap = RainChartBitmap.draw(
                        context, points, chartWidth.value, chartHeight.value,
                        lightText = style.lightText(dark),
                        highContrast = style.isSeeThrough,
                    )
                    Image(
                        ImageProvider(bitmap),
                        contentDescription = "Grafiek met verwachte neerslag",
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    )
                }
            }
        }

        /** Titel en regel eronder, afhankelijk van de toestand. */
        private fun texts(snapshot: WidgetSnapshot?, points: List<RainPoint>): Pair<String, String> {
            if (snapshot == null) return "Nog geen gegevens" to "Tik op ↻ om te laden"
            val updated = if (snapshot.fetchedAtMillis > 0) {
                "bijgewerkt ${formatClock(Instant.ofEpochMilli(snapshot.fetchedAtMillis))}"
            } else {
                ""
            }
            val place = if (snapshot.isFallback) "De Bilt · " else ""
            val failed = if (snapshot.problem == WidgetSnapshot.Problem.FAILED) " · geen verbinding" else ""
            return when {
                snapshot.problem == WidgetSnapshot.Problem.NO_KEY -> "Geen KNMI-key" to "Vul je key in de app in"
                snapshot.problem == WidgetSnapshot.Problem.OUTSIDE_AREA -> "Buiten het radargebied" to ""
                points.isEmpty() && snapshot.problem == WidgetSnapshot.Problem.FAILED ->
                    "Geen actuele verwachting" to (snapshot.message ?: "Geen verbinding met het KNMI")
                points.isEmpty() -> "Geen actuele verwachting" to "Tik op ↻ om te verversen"
                else -> rainSummary(points) to "$place$updated$failed"
            }
        }
    }
}

/** Ververs-knop in de widget. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WidgetUpdateWorker.runOnce(context)
    }
}

class RainWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = RainWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdateWorker.schedule(context)
        WidgetUpdateWorker.runOnce(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdateWorker.cancel(context)
    }
}
