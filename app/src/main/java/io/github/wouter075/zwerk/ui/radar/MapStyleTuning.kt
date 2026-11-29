package io.github.wouter075.zwerk.ui.radar

import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.maps.Style

/**
 * Aanpassingen op de OpenFreeMap-stijlen, zodat de kaart goed samengaat met de radar.
 */
internal object MapStyleTuning {

    private const val LAND = "#2B2E34"
    private const val WATER = "#16181C"
    private const val ROAD = "#4A4F58"
    private const val BORDER = "#8A909A"
    private const val LABEL = "#E6E8EB"
    private const val LABEL_MINOR = "#A3A9B2"
    private const val HALO = "#000000"

    /** Plaatsnamen in het Nederlands, met de lokale naam als terugval. */
    fun useDutchNames(style: Style) {
        val dutch = Expression.coalesce(Expression.get("name:nl"), Expression.get("name"))
        style.layers.filterIsInstance<SymbolLayer>()
            // Donker: place_*, water_name. Licht (positron): label_*, water_name_*.
            .filter { it.id.startsWith("place_") || it.id.startsWith("label_") || it.id.startsWith("water_name") }
            .forEach { it.setProperties(PropertyFactory.textField(dutch)) }
    }

    /**
     * De donkere stijl is bijna zwart: wegen (#000) schijnen hard door de regen heen en
     * plaatsnamen zijn nauwelijks leesbaar. Maak land lichter dan water, wegen rustig grijs,
     * verberg ruis (gebouwen, spoor, bos) en maak namen licht met een donkere rand.
     */
    fun tuneDark(style: Style) {
        for (layer in style.layers) {
            val id = layer.id
            when (layer) {
                is BackgroundLayer -> layer.setProperties(PropertyFactory.backgroundColor(LAND))
                is FillLayer -> when {
                    id == "water" -> layer.setProperties(PropertyFactory.fillColor(WATER))
                    else -> layer.setProperties(PropertyFactory.visibility(Property.NONE))
                }
                is LineLayer -> when {
                    id == "waterway" -> layer.setProperties(PropertyFactory.lineColor(WATER))
                    id.startsWith("boundary") -> layer.setProperties(
                        PropertyFactory.lineColor(BORDER),
                        PropertyFactory.lineOpacity(1f),
                    )
                    id.endsWith("_casing") -> layer.setProperties(PropertyFactory.visibility(Property.NONE))
                    id.startsWith("highway") -> layer.setProperties(
                        PropertyFactory.lineColor(ROAD),
                        PropertyFactory.lineOpacity(0.8f),
                    )
                    else -> layer.setProperties(PropertyFactory.visibility(Property.NONE))
                }
                is SymbolLayer -> {
                    val minor = id.startsWith("highway") || id == "water_name"
                    layer.setProperties(
                        PropertyFactory.textColor(if (minor) LABEL_MINOR else LABEL),
                        PropertyFactory.textHaloColor(HALO),
                        PropertyFactory.textHaloWidth(1.5f),
                        PropertyFactory.textOpacity(if (minor) 0.6f else 1f),
                    )
                }
            }
        }
    }
}
