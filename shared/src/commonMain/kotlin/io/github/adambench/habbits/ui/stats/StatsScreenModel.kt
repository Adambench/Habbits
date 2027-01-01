package io.github.adambench.habbits.ui.stats

import io.github.adambench.habbits.data.EntryDao
import io.github.adambench.habbits.data.HabitRepository
import io.github.adambench.habbits.domain.stats.Completion
import io.github.adambench.habbits.domain.stats.StatsCalculator
import io.github.adambench.habbits.domain.stats.StatsRange
import io.github.adambench.habbits.domain.stats.StatsSummary
import io.github.adambench.habbits.domain.stats.YearCalculator
import io.github.adambench.habbits.domain.stats.YearCounts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

class StatsScreenModel(
    private val repository: HabitRepository,
    private val entryDao: EntryDao,
    private val scope: CoroutineScope,
    private val today: () -> LocalDate,
) {
    private val _state = MutableStateFlow(
        StatsSummary(range = StatsRange.Month, from = today(), to = today()),
    )
    val state: StateFlow<StatsSummary> = _state.asStateFlow()

    private val _yearCounts = MutableStateFlow<YearCounts?>(null)
    val yearCounts: StateFlow<YearCounts?> = _yearCounts.asStateFlow()

    /** Null until a year is picked, so the default can follow the calendar. */
    private var year: Int? = null
    private var yearJob: Job? = null

    private var range = StatsRange.Month

    init {
        refresh()
    }

    fun select(range: StatsRange) {
        this.range = range
        refresh()
    }

    fun refresh() {
        scope.launch {
            val now = today()
            val summary = withContext(Dispatchers.Default) {
                // Habits from before history was recorded need one first, or
                // they fall back to reading today's status as their whole past.
                repository.backfillStatusHistory()
                val habits = repository.getHabits()
                val earliestDay = entryDao.earliestDate()
                val earliest = earliestDay?.let { LocalDate.fromEpochDays(it) }
                // Read from the window start rather than the whole table, so a
                // 30-day view does not scan years of history.
                val from = range.days
                    ?.let { now.minus(DatePeriod(days = it - 1)) }
                    ?: earliest
                    ?: now
                val rows = entryDao.getFrom(from.toEpochDays())
                StatsCalculator.compute(
                    habits = habits,
                    completions = rows.map {
                        Completion(LocalDate.fromEpochDays(it.date), it.habitId, it.value)
                    },
                    range = range,
                    today = now,
                    earliest = earliest,
                )
            }
            _state.value = summary
            // After the backfill above, so both views read the same history.
            refreshYear()
        }
    }

    fun selectYear(year: Int) {
        this.year = year
        refreshYear()
    }

    /** Only reads. Nothing here writes to the database. */
    private fun refreshYear() {
        yearJob?.cancel()
        yearJob = scope.launch {
            val now = today()
            _yearCounts.value = withContext(Dispatchers.Default) {
                val earliest = entryDao.earliestDate()?.let { LocalDate.fromEpochDays(it) }
                val shown = year ?: YearCalculator.defaultYear(now, earliest)
                val rows = entryDao.getFrom(LocalDate(shown, 1, 1).toEpochDays())
                YearCalculator.compute(
                    habits = repository.getHabits(),
                    completions = rows.map {
                        Completion(LocalDate.fromEpochDays(it.date), it.habitId, it.value)
                    },
                    year = shown,
                    today = now,
                    earliest = earliest,
                )
            }
        }
    }
}
