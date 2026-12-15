@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.deck

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.ui.components.TaskActionsSheet
import io.github.andru1001.centi.ui.components.rememberCompleteTask
import io.github.andru1001.centi.ui.components.rememberPermissionsMissing
import io.github.andru1001.centi.ui.tasks.TasksViewModel
import kotlin.math.abs

private const val VISIBLE_CARDS = 4 // superior + 2 detrás + una que aparece con fundido
private const val SCALE_STEP = 0.06f

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

@Composable
fun DeckScreen(
    onEditEvent: (Long) -> Unit,
    onOpenPermissions: () -> Unit,
    viewModel: TasksViewModel = viewModel(factory = TasksViewModel.Factory),
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshToday() }

    val permissionsMissing = rememberPermissionsMissing()
    val haptic = LocalHapticFeedback.current
    val completeTask = rememberCompleteTask()
    val scope = rememberCoroutineScope()
    val deck = rememberDeckState()

    var topId by rememberSaveable { mutableStateOf<Long?>(null) }
    var lastIndex by rememberSaveable { mutableIntStateOf(0) }
    var throwCount by rememberSaveable { mutableIntStateOf(0) }
    var sheetEvent by remember { mutableStateOf<Event?>(null) }

    val ids = remember(tasks) { tasks.map { it.id } }
    val byId = remember(tasks) { tasks.associateBy { it.id } }
    val n = ids.size
    val topIndex = resolveTopIndex(ids, topId, lastIndex)
    SideEffect {
        val resolvedId = ids.getOrNull(topIndex)
        if (topId != resolvedId) topId = resolvedId
        if (lastIndex != topIndex) lastIndex = topIndex
    }
    val topEvent: Event? = ids.getOrNull(topIndex)?.let { byId[it] }

    val advance: () -> Unit = {
        throwCount++
        if (ids.isNotEmpty()) {
            val next = nextIndex(topIndex, ids.size)
            topId = ids[next]
            lastIndex = next
        }
    }
    val currentAdvance by rememberUpdatedState(advance)
    val currentTop by rememberUpdatedState(topEvent)
    val currentOnEdit by rememberUpdatedState(onEditEvent)
    val currentComplete by rememberUpdatedState(completeTask)

    // Con una sola tarea la carta "vuelve" al frente con una entrada animada.
    val entry = remember { Animatable(1f) }
    LaunchedEffect(throwCount) {
        if (throwCount > 0 && n == 1) {
            entry.snapTo(0.9f)
            entry.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 400f))
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenPermissions) {
                        if (permissionsMissing) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = stringResource(R.string.open_permissions),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        } else {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = stringResource(R.string.open_permissions),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (n == 0) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.deck_empty_title),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.deck_empty_text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val throwDistance = DeckState.THROW_DISTANCE_FRACTION * widthPx
                Column(Modifier.fillMaxSize()) {
                    Text(
                        text = "${topIndex + 1} / $n",
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 88.dp),
                    ) {
                        val visible = visibleIds(ids, topIndex, VISIBLE_CARDS)
                        for (d in visible.indices.reversed()) {
                            val event = byId[visible[d]] ?: continue
                            key(event.id) {
                                DeckCard(
                                    event = event,
                                    course = event.courseId?.let { courses[it] },
                                    today = today,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(-d.toFloat())
                                        .graphicsLayer {
                                            val o = deck.offset.value
                                            if (d == 0) {
                                                translationX = o.x
                                                translationY = o.y
                                                rotationZ = (o.x / widthPx * ROTATION_FACTOR)
                                                    .coerceIn(-MAX_ROTATION, MAX_ROTATION)
                                                transformOrigin = TransformOrigin(0.5f, 1f)
                                                scaleX = entry.value
                                                scaleY = entry.value
                                            } else {
                                                val progress = minOf(1f, abs(o.x) / throwDistance)
                                                val lift = 16.dp.toPx()
                                                val scale = mix(
                                                    1f - SCALE_STEP * d,
                                                    1f - SCALE_STEP * (d - 1),
                                                    progress,
                                                )
                                                scaleX = scale
                                                scaleY = scale
                                                translationY = mix(lift * d, lift * (d - 1), progress)
                                                alpha = if (d >= 3) progress else 1f
                                            }
                                        },
                                )
                            }
                        }

                        // Capa de gestos estable: no depende de qué carta esté arriba.
                        val topTitle = topEvent?.title.orEmpty()
                        val nextLabel = stringResource(R.string.deck_next)
                        val doneLabel = stringResource(R.string.mark_completed)
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pointerInput(widthPx) {
                                    with(deck) {
                                        detectDeckGestures(scope, widthPx) { currentAdvance() }
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = {
                                            if (deck.isIdle) currentTop?.let { currentOnEdit(it.id) }
                                        },
                                        onLongPress = {
                                            if (deck.isIdle) {
                                                currentTop?.let {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    sheetEvent = it
                                                }
                                            }
                                        },
                                    )
                                }
                                .semantics {
                                    contentDescription = topTitle
                                    customActions = listOf(
                                        CustomAccessibilityAction(nextLabel) {
                                            deck.throwNow(scope, widthPx) { currentAdvance() }
                                            true
                                        },
                                        CustomAccessibilityAction(doneLabel) {
                                            currentTop?.let { currentComplete(it) }
                                            true
                                        },
                                    )
                                },
                        )
                    }
                }
            }
        }
    }

    sheetEvent?.let { event ->
        TaskActionsSheet(
            event = event,
            course = event.courseId?.let { courses[it] },
            today = today,
            onDismiss = { sheetEvent = null },
            onComplete = completeTask,
            onEdit = { onEditEvent(it.id) },
        )
    }
}
