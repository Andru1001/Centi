package io.github.andru1001.centi.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.ui.tasks.CompletionViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Snackbar, ámbito y VM del NavHost: sobreviven al cambio de pestaña. */
data class TaskCompletionHost(
    val host: SnackbarHostState,
    val scope: CoroutineScope,
    val vm: CompletionViewModel,
)

val LocalTaskCompletion = staticCompositionLocalOf<TaskCompletionHost> {
    error("LocalTaskCompletion no proporcionado")
}

/**
 * Devuelve la acción "marcar como hecha": háptica, estado HECHA, petición de nota si la carta
 * es académica con peso en % y Snackbar con "Deshacer".
 */
@Composable
fun rememberCompleteTask(): (Event) -> Unit {
    val completion = LocalTaskCompletion.current
    val haptic = LocalHapticFeedback.current
    return remember(completion, haptic) {
        { event: Event ->
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            completion.vm.complete(event)
            if (event.type.isAcademic && event.valueKind == ValueKind.PERCENT && event.value != null) {
                completion.vm.gradePrompt.value = event
            }
            completion.scope.launch {
                completion.host.currentSnackbarData?.dismiss()
                val result = completion.host.showSnackbar(
                    message = "“${event.title}” hecha · ¡+1 pata!",
                    actionLabel = "Deshacer",
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) completion.vm.undo(event)
            }
            Unit
        }
    }
}
