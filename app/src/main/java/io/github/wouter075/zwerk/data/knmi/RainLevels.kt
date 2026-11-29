package io.github.wouter075.zwerk.data.knmi

/**
 * Indeling van neerslagintensiteit (mm/u) in klassen voor de kaart.
 * Klasse 0 = droog of geen gegevens; klasse k (1..n) = intensiteit >= THRESHOLDS[k-1].
 */
object RainLevels {
    val THRESHOLDS = floatArrayOf(0.1f, 0.5f, 1f, 2f, 3f, 5f, 10f, 20f, 50f)

    /** ARGB-kleur per klasse; index 0 is transparant. */
    val COLORS = intArrayOf(
        0x00000000,
        0x9C9BD7FF.toInt(), // >= 0.1 lichtblauw
        0xB45FB4F5.toInt(), // >= 0.5
        0xC82E86E0.toInt(), // >= 1
        0xD21F5DC4.toInt(), // >= 2
        0xD7133C99.toInt(), // >= 3 donkerblauw
        0xDCF2D22E.toInt(), // >= 5 geel
        0xE1F2902E.toInt(), // >= 10 oranje
        0xE6E02D2D.toInt(), // >= 20 rood
        0xEBA82EBD.toInt(), // >= 50 paars
    )

    fun levelOf(mmPerHour: Float): Int {
        var level = 0
        for (i in THRESHOLDS.indices) if (mmPerHour >= THRESHOLDS[i]) level = i + 1
        return level
    }
}
