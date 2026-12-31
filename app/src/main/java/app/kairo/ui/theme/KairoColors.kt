package app.kairo.ui.theme

import androidx.compose.runtime.Immutable
import android.annotation.SuppressLint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.android.material.color.utilities.Blend
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.TonalPalette
import app.kairo.data.model.ListColor

/**
 * Kairo's own color tokens (docs/03-design-system.md, canvas m3e.css), next to MaterialTheme.colorScheme.
 * Neutral surfaces don't map to the same M3 role in light and dark (light item = white =
 * surfaceContainerLowest, dark item = surfaceContainer), so screens read these names.
 */
@SuppressLint("RestrictedApi")
@Immutable
data class KairoColors(
    val bg: Color,          // screen background
    val item: Color,        // grouped containers, cards, rows
    val itemHigh: Color,    // nested / raised items
    val navBg: Color,       // floating nav, toolbars
    val chip: Color,        // connected groups, list chips (canvas --chip)
    val searchBg: Color,    // search bar (canvas --search-bg)
    val itemPress: Color,   // pressed row (canvas --item-press)
    val chartBlue: Color,   // canvas --cb: chart bars, week busy bars
    val chartGreen: Color,  // canvas --cg: the picked / goal-beating bar
    val floatShadow: Color, // shadow under floating nav, FAB, toolbars
    val prioHigh: Color,
    val prioMed: Color,
    val prioLow: Color,
    private val accents: Map<ListColor, Color>,     // list accent (dots, shapes)
    private val containers: Map<ListColor, Color>,  // list container (chips, list icons)
    private val onContainers: Map<ListColor, Color>,
) {
    fun accent(c: ListColor) = accents.getValue(c)
    fun container(c: ListColor) = containers.getValue(c)
    fun onContainer(c: ListColor) = onContainers.getValue(c)

    /**
     * These tokens fitted to the current colour scheme, the way Material 3 handles app-specific
     * colours ("custom colors" + harmonization, m3 color guide; MDC's Blend.harmonize):
     * - Each list colour keeps its own hue family but turns toward primary, at most 15°, and its
     *   roles come from one tonal palette at the same tones M3 gives the accent roles
     *   (dark: 80 / container 30 / on 90; light: 40 / 90 / 10). So Coral stays coral and Violet
     *   stays violet, yet under a green theme they all lean green and sit together.
     * - Priority colours turn the same way (red stays red, as MDC does for error by default).
     * - Chart bars take primary; the "good" bar and income stay green (harmonized), since green
     *   means money in.
     * Surface tokens follow the scheme's tonal ladder (design-system color.md).
     */
    fun themed(scheme: androidx.compose.material3.ColorScheme, dark: Boolean): KairoColors {
        val p = scheme.primary.toArgb()
        fun turn(c: Color) = Color(Blend.harmonize(c.toArgb(), p))
        val pal = ListColor.entries.associateWith { lc ->
            val h = Hct.fromInt(Blend.harmonize(KeyColors.getValue(lc).toArgb(), p))
            TonalPalette.fromHueAndChroma(h.hue, h.chroma)
        }
        fun tones(t: Int) = pal.mapValues { Color(it.value.tone(t)) }
        val acc = tones(if (dark) 80 else 40)
        return copy(
            // Darker dynamic surface ladder matching the Focus tab across all screens:
            // screen = scheme.surface, cards/segmented rows = surfaceContainer (dark) / Lowest (light),
            // raised/nested = High (dark) / Low (light), chips/pressed = Highest.
            bg = scheme.surface,
            item = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest,
            itemHigh = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
            navBg = scheme.surfaceContainer,
            chip = scheme.surfaceContainerHighest,
            searchBg = scheme.surfaceContainerHigh,
            itemPress = scheme.surfaceContainerHighest,
            chartBlue = scheme.primary, chartGreen = acc.getValue(ListColor.Green),
            prioHigh = turn(prioHigh), prioMed = turn(prioMed), prioLow = turn(prioLow),
            accents = acc, containers = tones(if (dark) 30 else 90), onContainers = tones(if (dark) 90 else 10),
        )
    }
}

// Key colour per list: the light accents (tone 40), where each hue is at its fullest.
private val KeyColors = mapOf(
    ListColor.Indigo to Color(0xFF3351D3), ListColor.Coral to Color(0xFFAB3514), ListColor.Amber to Color(0xFF7C5800),
    ListColor.Green to Color(0xFF006E24), ListColor.Teal to Color(0xFF006A6A), ListColor.Pink to Color(0xFFAE236D),
    ListColor.Violet to Color(0xFF753FC1),
)

private fun m(vararg p: Pair<ListColor, Long>) = p.associate { it.first to Color(it.second) }

val KairoDarkColorTokens = KairoColors(
    bg = Color(0xFF0E0E0E), item = Color(0xFF1F1F1F), itemHigh = Color(0xFF2A2A2A), navBg = Color(0xFF2A2A2A),
    chip = Color(0xFF2A2A2A), searchBg = Color(0xFF262626), itemPress = Color(0xFF2A2A2A),
    chartBlue = Color(0xFFA8C7FA), chartGreen = Color(0xFF6DD58C),
    floatShadow = Color(0x99000000),
    // Canvas prioRing: high = error, medium = Amber, low = Indigo.
    prioHigh = Color(0xFFFF9F99), prioMed = Color(0xFFFEBB2A), prioLow = Color(0xFFB9C3FF),
    accents = m(
        ListColor.Indigo to 0xFFB9C3FF, ListColor.Coral to 0xFFFFB4A1, ListColor.Amber to 0xFFFEBB2A,
        ListColor.Green to 0xFF7EDB82, ListColor.Teal to 0xFF5DD9D8, ListColor.Pink to 0xFFFFB0CE,
        ListColor.Violet to 0xFFD7BAFF,
    ),
    containers = m(
        ListColor.Indigo to 0xFF0D35BB, ListColor.Coral to 0xFF891E00, ListColor.Amber to 0xFF5E4200,
        ListColor.Green to 0xFF005319, ListColor.Teal to 0xFF004F4F, ListColor.Pink to 0xFF8C0054,
        ListColor.Violet to 0xFF5D22A7,
    ),
    onContainers = m(
        ListColor.Indigo to 0xFFDEE1FF, ListColor.Coral to 0xFFFFDBD2, ListColor.Amber to 0xFFFFDEA8,
        ListColor.Green to 0xFF99F89C, ListColor.Teal to 0xFF7DF5F5, ListColor.Pink to 0xFFFFD9E5,
        ListColor.Violet to 0xFFEDDCFF,
    ),
)

val KairoLightColorTokens = KairoColors(
    bg = Color(0xFFF1F1F1), item = Color(0xFFFFFFFF), itemHigh = Color(0xFFF3F3F3), navBg = Color(0xFFFFFFFF),
    chip = Color(0xFFE2E2E2), searchBg = Color(0xFFE2E2E2), itemPress = Color(0xFFE8E8E8),
    chartBlue = Color(0xFF0B57D0), chartGreen = Color(0xFF146C2E),
    floatShadow = Color(0x470A0D28),
    prioHigh = Color(0xFFB31B25), prioMed = Color(0xFF7C5800), prioLow = Color(0xFF3351D3),
    accents = m(
        ListColor.Indigo to 0xFF3351D3, ListColor.Coral to 0xFFAB3514, ListColor.Amber to 0xFF7C5800,
        ListColor.Green to 0xFF006E24, ListColor.Teal to 0xFF006A6A, ListColor.Pink to 0xFFAE236D,
        ListColor.Violet to 0xFF753FC1,
    ),
    containers = m(
        ListColor.Indigo to 0xFFDEE1FF, ListColor.Coral to 0xFFFFDBD2, ListColor.Amber to 0xFFFFDEA8,
        ListColor.Green to 0xFF99F89C, ListColor.Teal to 0xFF7DF5F5, ListColor.Pink to 0xFFFFD9E5,
        ListColor.Violet to 0xFFEDDCFF,
    ),
    onContainers = m(
        ListColor.Indigo to 0xFF001258, ListColor.Coral to 0xFF3C0800, ListColor.Amber to 0xFF271900,
        ListColor.Green to 0xFF002106, ListColor.Teal to 0xFF002020, ListColor.Pink to 0xFF3E0022,
        ListColor.Violet to 0xFF280056,
    ),
)
