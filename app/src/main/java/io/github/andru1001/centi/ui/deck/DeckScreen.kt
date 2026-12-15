@file:OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.deck

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import android.os.SystemClock
import kotlinx.coroutines.delay
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.centi.CentiBubble
import io.github.andru1001.centi.centi.AnimatedCenti
import io.github.andru1001.centi.centi.CentiMode
import io.github.andru1001.centi.centi.CentiMessage
import io.github.andru1001.centi.centi.CentiTapPhrases
import io.github.andru1001.centi.centi.BubbleAction
import io.github.andru1001.centi.centi.TapCounter
import io.github.andru1001.centi.centi.TapReaction
import io.github.andru1001.centi.centi.rememberCentiController
import io.github.andru1001.centi.centi.CentiSpeech
import io.github.andru1001.centi.centi.SpeechContext
import io.github.andru1001.centi.centi.SpeechTask
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.ui.components.LocalTaskCompletion
import io.github.andru1001.centi.ui.components.TaskActionsSheet
import io.github.andru1001.centi.ui.components.shortValue
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.ui.components.rememberCompleteTask
import io.github.andru1001.centi.ui.components.rememberPermissionsMissing
import io.github.andru1001.centi.ui.tasks.TasksViewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.min

private val STRIPE = STRIPE_HEIGHT

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** ¿El toque cae sobre el botón "Confirmar fecha" de la tarjeta frontal? */
private fun hitConfirm(layer: LayoutCoordinates?, button: LayoutCoordinates?, offset: Offset): Boolean {
    if (layer == null || button == null || !layer.isAttached || !button.isAttached) return false
    return layer.localBoundingBoxOf(button, clipBounds = false).contains(offset)
}

/** Globo temporal del easter egg (el `nonce` reinicia el temporizador al repetir el mismo texto). */
private data class TapBubble(val text: String, val durationMs: Long, val nonce: Long)

@Composable
fun DeckScreen(
    onEditEvent: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: TasksViewModel = viewModel(factory = TasksViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val hiddenUntil by viewModel.centiHiddenUntil.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshToday() }

    val completion = LocalTaskCompletion.current
    val celebration by completion.vm.celebration.collectAsStateWithLifecycle()
    val permissionsMissing = rememberPermissionsMissing()
    val haptic = LocalHapticFeedback.current
    val completeTask = rememberCompleteTask()
    val scope = rememberCoroutineScope()
    val deck = rememberDeckState()

    var filterKey by rememberSaveable { mutableStateOf("all") }
    var topId by rememberSaveable { mutableStateOf<Long?>(null) }
    var lastIndex by rememberSaveable { mutableIntStateOf(0) }
    var tapIndex by rememberSaveable { mutableIntStateOf(0) }
    var sheetEvent by remember { mutableStateOf<Event?>(null) }
    var datePickerFor by remember { mutableStateOf<Event?>(null) }
    var confirmCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var layerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val coordsSink: (LayoutCoordinates) -> Unit = remember { { c -> confirmCoords = c } }

    val cycle = ui.cycle
    val chipCourses = remember(ui.pending, ui.courses, cycle) {
        val withPending = ui.pending.mapNotNull { it.courseId }.toSet()
        ui.courses.values
            .filter { cycle != null && it.cycleId == cycle.id && it.id in withPending }
            .sortedBy { it.id }
    }
    val hasEvents = remember(ui.pending) { ui.pending.any { !it.type.isAcademic } }
    val requested = DeckFilter.fromKey(filterKey)
    val filter: DeckFilter = when {
        requested is DeckFilter.Course && chipCourses.none { it.id == requested.id } -> DeckFilter.All
        requested == DeckFilter.Events && !hasEvents -> DeckFilter.All
        else -> requested
    }

    val tasks = remember(ui.pending, filter) {
        ui.pending.filter { filter.matches(it.courseId, it.type.isAcademic) }
    }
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

    val centi = rememberCentiController()
    LaunchedEffect(celebration?.eventId) {
        if (celebration != null) centi.play(CentiMode.HAPPY)
    }
    val advance: () -> Unit = {
        if (ids.isNotEmpty()) {
            centi.play(CentiMode.WALK)
            val next = nextIndex(topIndex, ids.size)
            topId = ids[next]
            lastIndex = next
        }
    }
    val currentAdvance by rememberUpdatedState(advance)
    val currentTop by rememberUpdatedState(topEvent)
    val currentOnEdit by rememberUpdatedState(onEditEvent)
    val currentComplete by rememberUpdatedState(completeTask)
    val currentN by rememberUpdatedState(n)

    // Centi: contexto del globo y mensaje.
    val speechCtx = remember(ui, celebration) {
        SpeechContext(
            now = ui.now,
            pending = ui.pending.map {
                SpeechTask(
                    id = it.id,
                    title = it.title,
                    courseShort = it.courseId?.let { id -> ui.courses[id]?.shortName },
                    type = it.type,
                    due = it.dueDate,
                    weightPercent = if (it.valueKind == ValueKind.PERCENT) it.value else null,
                    dateEstimated = it.dateEstimated,
                    createdOn = Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).toLocalDate(),
                    stepsTotal = ui.subtaskProgress[it.id]?.total ?: 0,
                    stepsDone = ui.subtaskProgress[it.id]?.done ?: 0,
                )
            },
            justCompletedCount = celebration?.doneAfter,
            risks = ui.risks,
            cycleStartEpochDay = ui.cycle?.startEpochDay,
            cycleWeeks = ui.cycle?.weeks,
        )
    }
    LaunchedEffect(celebration?.eventId) { tapIndex = 0 }
    val baseMessage = remember(speechCtx, tapIndex) { CentiSpeech.message(speechCtx, tapIndex) }
    val tapCounter = remember { TapCounter() }
    var angrySeq by rememberSaveable { mutableIntStateOf(0) }
    var reaction by remember { mutableStateOf<TapBubble?>(null) }
    LaunchedEffect(reaction) {
        val r = reaction
        if (r != null) {
            delay(r.durationMs)
            if (reaction == r) reaction = null
        }
    }
    val message = reaction?.let { CentiMessage("TAP", it.text) } ?: baseMessage
    val bubbleHidden = (hiddenUntil?.let { it >= ui.today.toEpochDay() } ?: false) && reaction == null
    val nextMessage: () -> Unit = { tapIndex++ }
    // Toque sobre Centi: siguiente mensaje, cosquillas (4-9 toques) o enojo (10 toques en 5 s).
    val onCentiTap: () -> Unit = {
        val r = tapCounter.register(SystemClock.uptimeMillis())
        when (r.reaction) {
            TapReaction.NONE -> nextMessage()
            TapReaction.TICKLE -> reaction = TapBubble(CentiTapPhrases.tickle(r.count), 1_500L, SystemClock.uptimeMillis())
            TapReaction.ANGRY -> {
                centi.play(CentiMode.ANGRY)
                reaction = TapBubble(CentiTapPhrases.angry(angrySeq), 3_000L, SystemClock.uptimeMillis())
                angrySeq++
            }
        }
    }
    // Toque sobre el globo: según la acción del mensaje.
    val onBubbleClick: () -> Unit = {
        when (message.action) {
            BubbleAction.NEXT -> nextMessage()
            BubbleAction.OPEN_EVENT -> message.eventId?.let { onEditEvent(it) } ?: nextMessage()
            BubbleAction.OPEN_SHEET -> {
                val target = ui.pending.firstOrNull { it.id == message.eventId }
                if (target != null) sheetEvent = target else nextMessage()
            }
        }
    }
    val hideCenti: () -> Unit = {
        viewModel.hideCentiUntilTomorrow(ui.today)
        scope.launch {
            completion.host.currentSnackbarData?.dismiss()
            completion.host.showSnackbar("Centi se calla hasta mañana")
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        DeckHeader(permissionsMissing = permissionsMissing, onOpenSettings = onOpenSettings)
        Spacer(Modifier.height(4.dp))
        DeckCycleLine(
            cycle = cycle,
            today = ui.today,
            cardText = if (n > 0) "${topIndex + 1} de $n" else null,
        )
        Spacer(Modifier.height(12.dp))
        DeckFilterChips(
            courses = chipCourses,
            hasEvents = hasEvents,
            selected = filter,
            onSelect = { filterKey = it.toKey() },
        )

        if (n == 0) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedCenti(
                    width = 176.dp,
                    controller = centi,
                    modifier = Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCentiTap,
                        onLongClick = hideCenti,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                if (!bubbleHidden) {
                    CentiBubble(message = message, onNext = onBubbleClick, onHide = hideCenti)
                } else {
                    Text(
                        stringResource(R.string.deck_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(96.dp))
        } else {
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp),
            ) {
                val density = LocalDensity.current
                val widthPx = with(density) { maxWidth.toPx() }
                val stripePx = with(density) { STRIPE.toPx() }
                val throwDistance = DeckState.THROW_DISTANCE_FRACTION * widthPx
                val back = min(n - 1, MAX_BACK)
                val reserve: Dp by animateDpAsState(STRIPE * back, label = "reserve")
                val visible = visibleIds(ids, topIndex, MAX_BACK + 2)

                for (d in visible.indices.reversed()) {
                    val event = byId[visible[d]] ?: continue
                    key(event.id) {
                        val returning = d == 0 && deck.phase == DeckPhase.RETURN
                        val faceAlpha: () -> Float = {
                            val p = if (deck.phase == DeckPhase.RETURN) 1f
                            else min(1f, abs(deck.offset.value.x) / throwDistance)
                            when {
                                d == 0 ->
                                    if (deck.phase == DeckPhase.RETURN && deck.returnTarget > 0) {
                                        1f - deck.returnProgress.value
                                    } else {
                                        1f
                                    }
                                d == 1 -> p
                                else -> 0f
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .zIndex(if (returning) -100f else -d.toFloat())
                                .padding(top = reserve)
                                .graphicsLayer {
                                    val o = deck.offset.value
                                    val ph = deck.phase
                                    val p = if (ph == DeckPhase.RETURN) 1f else min(1f, abs(o.x) / throwDistance)
                                    if (d == 0) {
                                        // Origen abajo (como en v2) para girar; en RETURN se compensa la escala
                                        // para que equivalga a escalar desde arriba, sin saltos.
                                        transformOrigin = TransformOrigin(0.5f, 1f)
                                        val rot = (o.x / widthPx * ROTATION_FACTOR).coerceIn(-MAX_ROTATION, MAX_ROTATION)
                                        if (ph == DeckPhase.RETURN) {
                                            val q = deck.returnProgress.value
                                            val t = deck.returnTarget
                                            val sc = lerp(1f, 1f - SCALE_STEP * t, q)
                                            translationX = lerp(o.x, 0f, q)
                                            translationY = lerp(o.y, -t * stripePx, q) - size.height * (1f - sc)
                                            rotationZ = lerp(rot, 0f, q)
                                            scaleX = sc
                                            scaleY = sc
                                            alpha = if (n - 1 > MAX_BACK) 1f - q else 1f
                                        } else {
                                            translationX = o.x
                                            translationY = o.y
                                            rotationZ = rot
                                        }
                                    } else {
                                        transformOrigin = TransformOrigin(0.5f, 0f)
                                        val dv = d - p
                                        translationY = -dv * stripePx
                                        val sc = 1f - SCALE_STEP * dv
                                        scaleX = sc
                                        scaleY = sc
                                        alpha = if (d == MAX_BACK + 1) p else 1f
                                    }
                                },
                        ) {
                            val course = event.courseId?.let { ui.courses[it] }
                            // Solo la frontal y la siguiente necesitan la cara completa.
                            if (d <= 1) {
                                DeckCardFace(
                                    event = event,
                                    course = course,
                                    today = ui.today,
                                    cycle = cycle,
                                    steps = ui.subtaskProgress[event.id],
                                    onConfirmCoords = if (d == 0) coordsSink else null,
                                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = faceAlpha() },
                                )
                            }
                            val depth = if (d == 0) maxOf(1, deck.returnTarget) else min(d, MAX_BACK)
                            DeckStripe(
                                event = event,
                                course = course,
                                depth = depth,
                                hiddenCount = if (d == MAX_BACK) maxOf(0, n - 1 - MAX_BACK) else 0,
                                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 1f - faceAlpha() },
                            )
                        }
                    }
                }

                // Capa de gestos estable: no depende de qué tarjeta esté arriba.
                val topCourse = topEvent?.courseId?.let { ui.courses[it] }
                val topDescription = topEvent?.let { e ->
                    listOfNotNull(
                        e.title,
                        topCourse?.name,
                        e.shortValue().takeIf { it.isNotEmpty() },
                        DateFormats.cardDate(e.dueDate),
                        DateFormats.relativeDue(e.dueDate, ui.today),
                    ).joinToString(", ")
                }.orEmpty()
                val nextLabel = stringResource(R.string.deck_next)
                val confirmLabel = stringResource(R.string.confirm_date)
                val doneLabel = stringResource(R.string.mark_completed)
                Box(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { layerCoords = it }
                        .pointerInput(widthPx) {
                            with(deck) {
                                detectDeckGestures(scope, widthPx, { currentN }) { currentAdvance() }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { offset ->
                                    if (deck.isIdle) {
                                        val top = currentTop
                                        if (top != null && top.dateEstimated && hitConfirm(layerCoords, confirmCoords, offset)) {
                                            datePickerFor = top
                                        } else if (top != null) {
                                            currentOnEdit(top.id)
                                        }
                                    }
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
                            contentDescription = topDescription
                            customActions = listOfNotNull(
                                if (topEvent?.dateEstimated == true) {
                                    CustomAccessibilityAction(confirmLabel) {
                                        datePickerFor = currentTop
                                        true
                                    }
                                } else null,
                                CustomAccessibilityAction(nextLabel) {
                                    deck.throwNow(scope, widthPx, currentN) { currentAdvance() }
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

            // Fila de Centi: abajo a la izquierda, con sitio a la derecha para el FAB.
            Row(
                Modifier.fillMaxWidth().height(96.dp).padding(start = 12.dp, end = 88.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedCenti(
                    width = 84.dp,
                    controller = centi,
                    modifier = Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCentiTap,
                        onLongClick = hideCenti,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                if (!bubbleHidden) {
                    CentiBubble(message = message, onNext = onBubbleClick, onHide = hideCenti, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    datePickerFor?.let { event ->
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = event.dueDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { datePickerFor = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        viewModel.confirmDate(event, Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    datePickerFor = null
                }) { Text(stringResource(R.string.action_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { datePickerFor = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    sheetEvent?.let { event ->
        TaskActionsSheet(
            event = event,
            course = event.courseId?.let { ui.courses[it] },
            today = ui.today,
            onDismiss = { sheetEvent = null },
            onComplete = completeTask,
            onEdit = { onEditEvent(it.id) },
        )
    }
}
