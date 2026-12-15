package io.github.andru1001.centi.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.andru1001.centi.data.EventType

@Immutable
data class CentiColors(
    val cardFace: Color,
    val bubbleBg: Color,
    val bubbleBorder: Color,
    val bubbleText: Color,
    val highlight: Color,
    val centiBody: Color,
    val headerStart: Color,
    val headerEnd: Color,
    val onHeader: Color,
    val eventAccent: Color,
    val eventStripe: Color,
    val onEventStripe: Color,
    val dark: Boolean,
)

val LocalCentiColors = staticCompositionLocalOf<CentiColors> { error("sin tema") }

val LightCentiColors = CentiColors(
    cardFace = Color(0xFFFFFDF9),
    bubbleBg = Color(0xFFFFFFFF),
    bubbleBorder = Color(0xFFE7E0EC),
    bubbleText = Color(0xFF1D1B20),
    highlight = Color(0xFF6D28D9),
    centiBody = Color(0xFF6D28D9),
    headerStart = Color(0xFF6D28D9),
    headerEnd = Color(0xFF8B5CF6),
    onHeader = Color(0xFFFFFFFF),
    eventAccent = Color(0xFF6E6496),
    eventStripe = Color(0xFF6E6496),
    onEventStripe = Color(0xFFFFFFFF),
    dark = false,
)

val DarkCentiColors = CentiColors(
    cardFace = Color(0xFF221E2B),
    bubbleBg = Color(0xFF2B2633),
    bubbleBorder = Color(0xFF4A4458),
    bubbleText = Color(0xFFE6E0E9),
    highlight = Color(0xFFD2BBFF),
    centiBody = Color(0xFFD2BBFF),
    headerStart = Color(0xFF4C1D95),
    headerEnd = Color(0xFF5B21B6),
    onHeader = Color(0xFFF3EDFF),
    eventAccent = Color(0xFFC8BEEB),
    eventStripe = Color(0xFF463E66),
    onEventStripe = Color(0xFFE6DEFF),
    dark = true,
)

data class CourseColor(
    val name: String,
    val light: Color,
    val dark: Color,
    val darkStripe: Color,
    val onDarkStripe: Color,
) {
    fun accent(dark: Boolean) = if (dark) this.dark else light
    fun stripe(dark: Boolean) = if (dark) darkStripe else light
    fun onStripe(dark: Boolean) = if (dark) onDarkStripe else Color.White
}

object CourseColors {
    val palette: List<CourseColor> = listOf(
        CourseColor("Rojo", Color(0xFFD7263D), Color(0xFFFF8A96), Color(0xFF7D1426), Color(0xFFFFD9DE)),
        CourseColor("Azul", Color(0xFF1E6FD9), Color(0xFF8DB8FF), Color(0xFF0B3F86), Color(0xFFD8E6FF)),
        CourseColor("Verde", Color(0xFF0B8457), Color(0xFF5FD8A3), Color(0xFF00522F), Color(0xFFB6F2D3)),
        CourseColor("Naranja", Color(0xFFBD4E00), Color(0xFFFFB27A), Color(0xFF6F2E00), Color(0xFFFFDBC8)),
        CourseColor("Rosa", Color(0xFFC2337A), Color(0xFFFF8DC4), Color(0xFF741546), Color(0xFFFFD8E9)),
        CourseColor("Turquesa", Color(0xFF0B7A8C), Color(0xFF5CD2E6), Color(0xFF004E5A), Color(0xFFBDEFF7)),
        CourseColor("Ámbar", Color(0xFF8F6500), Color(0xFFE8C25A), Color(0xFF4F3800), Color(0xFFFFE7A8)),
        CourseColor("Oliva", Color(0xFF5B7A0E), Color(0xFFB6D96B), Color(0xFF344A00), Color(0xFFDDF2B0)),
    )

    fun of(index: Int): CourseColor = palette[Math.floorMod(index, palette.size)]
}

/** Colores de los chips de abreviatura de tipo (claro / oscuro). */
object TypeColors {
    private val light = mapOf(
        EventType.EE to Color(0xFFC62828), EventType.PR to Color(0xFFB45309), EventType.LB to Color(0xFFA16207),
        EventType.TI to Color(0xFF1D4ED8), EventType.IF to Color(0xFF0E7490), EventType.SU to Color(0xFF7E22CE),
        EventType.EC to Color(0xFF15803D), EventType.PP to Color(0xFFBE185D), EventType.TA to Color(0xFF475569),
    )
    private val dark = mapOf(
        EventType.EE to Color(0xFFFF8A80), EventType.PR to Color(0xFFFFC07A), EventType.LB to Color(0xFFF2CC60),
        EventType.TI to Color(0xFF93B4FF), EventType.IF to Color(0xFF67D4EA), EventType.SU to Color(0xFFD8B4FE),
        EventType.EC to Color(0xFF7EDC9C), EventType.PP to Color(0xFFF9A8D4), EventType.TA to Color(0xFFB6C2D3),
    )

    fun of(type: EventType, dark: Boolean): Color =
        (if (dark) this.dark else light)[type] ?: if (dark) Color(0xFFC8BEEB) else Color(0xFF6E6496)
}
