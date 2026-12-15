package io.github.andru1001.centi.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import io.github.andru1001.centi.data.Event
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Snackbar y ámbito del NavHost: sobreviven al cambio de pestaña. */
data class TaskCompletionHost(val host: SnackbarHostState, val scope: CoroutineScope)

val LocalTaskCompletion = staticCompositionLocalOf<TaskCompletionHost> {
    error("LocalTaskCompletion no proporcionado")
}

/**
 * Devuelve la acción "completar": háptica, borrado inmediato y Snackbar con "Deshacer"
 * que reinserta la tarea con el mismo id.
 */
@Composable
fun rememberCompleteTask(
    complete: (Event) -> Unit,
    restore: (Event) -> Unit,
): (Event) -> Unit {
    val completion = LocalTaskCompletion.current
    val haptic = LocalHapticFeedback.current
    val currentComplete by rememberUpdatedState(complete)
    val currentRestore by rememberUpdatedState(restore)
    return remember(completion, haptic) {
        { event: Event ->
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            currentComplete(event)
            completion.scope.launch {
                completion.host.currentSnackbarData?.dismiss()
                val result = completion.host.showSnackbar(
                    message = "“${event.title}” completada",
                    actionLabel = "Deshacer",
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) currentRestore(event)
            }
            Unit
        }
    }
}
