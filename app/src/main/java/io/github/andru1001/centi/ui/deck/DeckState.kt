package io.github.andru1001.centi.ui.deck

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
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

@Composable
fun rememberDeckState(): DeckState = remember { DeckState() }

/** Estado del gesto de la carta superior: desplazamiento animable, velocidad y lanzamiento. */
@Stable
class DeckState {
    val offset = Animatable(Offset.Zero, Offset.VectorConverter)
    private val velocityTracker = VelocityTracker()

    /** Posición objetivo del dedo; evita leer el valor animado entre `snapTo` encolados. */
    private var target = Offset.Zero
    private var throwJob: Job? = null

    var throwing by mutableStateOf(false)
        private set
    var dragging by mutableStateOf(false)
        private set

    val isIdle: Boolean get() = !throwing && !dragging && offset.value == Offset.Zero

    /** Pasa a la siguiente carta con la misma animación que un lanzamiento. */
    fun throwNow(scope: CoroutineScope, widthPx: Float, onThrown: () -> Unit) {
        if (throwing) return
        launchThrow(scope, widthPx, direction = 1f, extraY = 0f, onThrown = onThrown)
    }

    private fun launchThrow(
        scope: CoroutineScope,
        widthPx: Float,
        direction: Float,
        extraY: Float,
        onThrown: () -> Unit,
    ) {
        throwing = true
        throwJob = scope.launch {
            offset.animateTo(
                Offset(direction * widthPx * 1.6f, offset.value.y + extraY),
                tween(220, easing = LinearOutSlowInEasing),
            )
            // Sin suspensión entre ambas: la carta nueva ya está arriba cuando se reinicia el offset.
            onThrown()
            offset.snapTo(Offset.Zero)
            target = Offset.Zero
            throwing = false
        }
    }

    suspend fun PointerInputScope.detectDeckGestures(
        scope: CoroutineScope,
        widthPx: Float,
        onThrown: () -> Unit,
    ) {
        val throwDistance = THROW_DISTANCE_FRACTION * widthPx
        val throwVelocity = 800.dp.toPx()
        val minFlingDistance = 24.dp.toPx()

        fun settle() {
            val x = offset.value.x
            val v = velocityTracker.calculateVelocity()
            val fling = abs(v.x) > throwVelocity && sign(v.x) == sign(x) && abs(x) > minFlingDistance
            dragging = false
            if (abs(x) > throwDistance || fling) {
                val dir = if (x >= 0f) 1f else -1f
                launchThrow(scope, widthPx, dir, v.y * 0.15f, onThrown)
            } else {
                scope.launch {
                    offset.animateTo(Offset.Zero, spring(dampingRatio = 0.6f, stiffness = 400f))
                    target = Offset.Zero
                }
            }
        }

        detectDragGestures(
            onDragStart = {
                if (throwing) {
                    // Terminar al instante el lanzamiento pendiente.
                    throwJob?.cancel()
                    throwing = false
                    onThrown()
                    target = Offset.Zero
                    scope.launch { offset.snapTo(Offset.Zero) }
                } else {
                    target = offset.value
                }
                dragging = true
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
