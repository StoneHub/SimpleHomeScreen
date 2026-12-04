package com.stonecode.simplehomescreen.domain

enum class AppSortMode { SMART, MOST_USED, LAST_USED, ALPHABETICAL, ICON_COLOR }

/**
 * An icon's dominant color. Hue is 0-360; colorful icons sort around the color wheel and
 * near-grey icons (low saturation) sort after them, light to dark.
 */
data class IconColor(val hue: Float, val saturation: Float, val lightness: Float) {
    val isNeutral: Boolean get() = saturation < NEUTRAL_SATURATION

    private companion object {
        const val NEUTRAL_SATURATION = 0.18f
    }
}

data class SortableApp(
    val id: String,
    val label: String,
    val usage: AppUsage? = null,
    val color: IconColor? = null,
)

object AppSortOrder {
    fun sort(apps: List<SortableApp>, mode: AppSortMode, nowMillis: Long): List<SortableApp> {
        val byLabel = compareBy<SortableApp, String>(String.CASE_INSENSITIVE_ORDER) { it.label }.thenBy { it.id }
        val comparator: Comparator<SortableApp> = when (mode) {
            AppSortMode.ALPHABETICAL -> byLabel
            AppSortMode.MOST_USED -> compareByDescending<SortableApp> { it.usage?.launchCount ?: 0 }.then(byLabel)
            AppSortMode.LAST_USED ->
                compareByDescending<SortableApp> { it.usage?.lastUsedAtMillis ?: Long.MIN_VALUE }.then(byLabel)
            AppSortMode.SMART ->
                compareByDescending<SortableApp> { app -> app.usage?.let { UsageRanking.score(it, nowMillis) } ?: 0.0 }
                    .then(byLabel)
            AppSortMode.ICON_COLOR -> compareBy<SortableApp> { it.color == null }
                .thenBy { it.color?.isNeutral == true }
                .thenBy { app -> app.color?.let { if (it.isNeutral) -it.lightness else it.hue } ?: 0f }
                .then(byLabel)
        }
        return apps.sortedWith(comparator)
    }
}
