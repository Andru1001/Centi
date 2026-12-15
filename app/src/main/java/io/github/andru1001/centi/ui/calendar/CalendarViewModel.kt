package io.github.andru1001.centi.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** Primer día (lunes) de la cuadrícula de 6x7 para el mes dado. */
fun gridStart(month: YearMonth): LocalDate =
    month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    repository: EventRepository,
    courseRepository: CourseRepository,
) : ViewModel() {

    val courses: StateFlow<Map<Long, Course>> = courseRepository.observeAllCourses()
        .map { list -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate

    val eventsByDay: StateFlow<Map<LocalDate, List<Event>>> = _month
        .flatMapLatest { m ->
            val start = gridStart(m)
            repository.observePendingBetween(start, start.plusDays(41))
        }
        .map { events -> events.groupBy { it.dueDate } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val selectedEvents: StateFlow<List<Event>> = combine(eventsByDay, _selectedDate) { map, date ->
        map[date].orEmpty()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun previousMonth() = moveTo(_month.value.minusMonths(1))

    fun nextMonth() = moveTo(_month.value.plusMonths(1))

    private fun moveTo(month: YearMonth) {
        _month.value = month
        _selectedDate.value = if (month == YearMonth.now()) LocalDate.now() else month.atDay(1)
    }

    fun select(date: LocalDate) {
        _selectedDate.value = date
        val m = YearMonth.from(date)
        if (m != _month.value) _month.value = m
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                CalendarViewModel(container.repository, container.courseRepository)
            }
        }
    }
}
