package io.github.wouter075.zwerk.domain

enum class WidgetTextColor { THEME, LIGHT, DARK }

/** Uiterlijk van de widget. */
data class WidgetStyle(
    /** 0 = dekkend, 100 = alleen tekst en grafiek. */
    val transparency: Int = 0,
    val textColor: WidgetTextColor = WidgetTextColor.THEME,
) {
    /** Vanaf hier telt vooral de achtergrondfoto, dus mag de gebruiker de tekstkleur kiezen. */
    val isSeeThrough: Boolean get() = transparency >= SEE_THROUGH_FROM

    /** De gekozen tekstkleur, alleen als de widget doorzichtig genoeg is. */
    val effectiveTextColor: WidgetTextColor get() = if (isSeeThrough) textColor else WidgetTextColor.THEME

    /** true voor lichte tekst; [darkTheme] beslist als de kleur het thema volgt. */
    fun lightText(darkTheme: Boolean): Boolean = when (effectiveTextColor) {
        WidgetTextColor.THEME -> darkTheme
        WidgetTextColor.LIGHT -> true
        WidgetTextColor.DARK -> false
    }

    companion object {
        const val SEE_THROUGH_FROM = 50
    }
}
