package io.github.andru1001.centi.ui.deck

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

const val ROTATION_FACTOR = 18f
const val MAX_ROTATION = 20f
const val MAX_BACK = 4
const val SCALE_STEP = 0.035f
const val OUT_MS = 150
const val RETURN_MS = 260

/** Fase del gesto de la tarjeta superior. */
enum class DeckPhase { IDLE, DRAGGING, OUT, RETURN }

@Composable
fun rememberDeckState(): DeckState = remember { DeckState() }

/**
 * Estado del gesto de la tarjeta superior. Al lanzarla sale hacia un lado (OUT) y vuelve (RETURN) pasando
 * detrás de las demás hasta su sitio al fondo de la pila; al terminar se avanza la tarjeta superior.
 */
@Stable
class DeckState {
    val offset = Animatable(Offset.Zero, Offset.VectorConverter)
    val returnProgress = Animatable(0f)
    private val velocityTracker = VelocityTracker()

    /** Posición objetivo del dedo; evita leer el valor animado entre `snapTo` encolados. */
    private var target = Offset.Zero
    private var throwJob: Job? = null

    var phase by mutableStateOf(DeckPhase.IDLE)
        private set

    /** Lado al que se lanzó la tarjeta (+1 derecha, -1 izquierda). */
    var throwSign by mutableStateOf(1f)
        private set

    /** Fondo de la pila al que vuelve la tarjeta lanzada: min(n - 1, MAX_BACK). */
    var returnTarget by mutableStateOf(0)
        private set

    val isIdle: Boolean get() = phase == DeckPhase.IDLE && offset.value == Offset.Zero

    /** Pasa a la siguiente tarea con la misma secuencia que un lanzamiento (accesibilidad). */
    fun throwNow(scope: CoroutineScope, widthPx: Float, n: Int, onThrown: () -> Unit) {
        if (phase == DeckPhase.OUT || phase == DeckPhase.RETURN || phase == DeckPhase.DRAGGING) return
        launchThrow(scope, widthPx, n, direction = 1f, extraY = 0f, onThrown = onThrown)
    }

    private fun launchThrow(
        scope: CoroutineScope,
        widthPx: Float,
        n: Int,
        direction: Float,
        extraY: Float,
        onThrown: () -> Unit,
    ) {
        throwSign = direction
        returnTarget = minOf(n - 1, MAX_BACK).coerceAtLeast(0)
        phase = DeckPhase.OUT
        throwJob = scope.launch {
            offset.animateTo(
                Offset(direction * 0.62f * widthPx, offset.value.y + extraY),
                tween(OUT_MS, easing = FastOutLinearInEasing),
            )
            phase = DeckPhase.RETURN
            returnProgress.animateTo(1f, tween(RETURN_MS, easing = FastOutSlowInEasing))
            // Sin suspensión entre estas líneas: la tarjeta siguiente ya está arriba cuando se reinicia todo.
            onThrown()
            offset.snapTo(Offset.Zero)
            returnProgress.snapTo(0f)
            target = Offset.Zero
            phase = DeckPhase.IDLE
        }
    }

    suspend fun PointerInputScope.detectDeckGestures(
        scope: CoroutineScope,
        widthPx: Float,
        count: () -> Int,
        onThrown: () -> Unit,
    ) {
        val throwDistance = THROW_DISTANCE_FRACTION * widthPx
        val throwVelocity = 800.dp.toPx()
        val minFlingDistance = 24.dp.toPx()

        fun settle() {
            val x = offset.value.x
            val v = velocityTracker.calculateVelocity()
            val fling = abs(v.x) > throwVelocity && sign(v.x) == sign(x) && abs(x) > minFlingDistance
            if (abs(x) > throwDistance || fling) {
                val dir = if (x >= 0f) 1f else -1f
                launchThrow(scope, widthPx, count(), dir, v.y * 0.1f, onThrown)
            } else {
                phase = DeckPhase.IDLE
                scope.launch {
                    offset.animateTo(Offset.Zero, spring(dampingRatio = 0.6f, stiffness = 400f))
                    target = Offset.Zero
                }
            }
        }

        detectDragGestures(
            onDragStart = {
                if (phase == DeckPhase.OUT || phase == DeckPhase.RETURN) {
                    // Terminar al instante el lanzamiento pendiente.
                    throwJob?.cancel()
                    onThrown()
                    target = Offset.Zero
                    scope.launch {
                        offset.snapTo(Offset.Zero)
                        returnProgress.snapTo(0f)
                    }
                } else {
                    target = offset.value
                }
                phase = DeckPhase.DRAGGING
                velocityTracker.resetTracking()
            },
            onDragEnd = { settle() },
            onDragCancel = { settle() },
            onDrag = { change, dragAmount ->
                change.consume()
                target += dragAmount
                val t = target
                scope.launch { offset.snapTo(t) }
                velocityTracker.addPosition(change.uptimeMillis, change.position)
            },
        )
    }

    companion object {
        const val THROW_DISTANCE_FRACTION = 0.30f
    }
}
