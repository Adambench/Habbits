package io.github.adambench.habbits.domain.stats

import io.github.adambench.habbits.domain.Habit
import io.github.adambench.habbits.domain.countsOn
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** How often one habit was done in a calendar year. */
data class HabitYear(
    val habit: Habit,
    /** Every time it was logged, whether or not it was due that day. */
    val times: Int,
    /** Days it was due and awake. An unfinished today is left out. */
    val due: Int,
    /** Of those [due] days, how many it was done on. */
    val doneWhenDue: Int,
    /** Sum of logged amounts for a measured habit; null for a plain check. */
    val total: Int?,
    /** [times] split by month, January first. Always twelve entries. */
    val months: List<Int>,
) {
    /** Null when it was never due, as for an archived habit. */
    val rate: Float? get() = if (due == 0) null else doneWhenDue.toFloat() / due
}

data class YearCounts(
    val year: Int,
    val firstYear: Int,
    val lastYear: Int,
    /** Most done first. */
    val habits: List<HabitYear>,
    /** Everything logged, by month, January first. */
    val months: List<Int>,
    /** Days with at least one habit done. */
    val activeDays: Int,
) {
    val times: Int get() = months.sum()

    private val rated: List<HabitYear>
        get() = habits.filter { it.due >= StatsSummary.MIN_SAMPLE }

    /** Judged by rate, not count: a Friday habit can never reach 365. */
    val wentWell: List<HabitYear>
        get() = rated.filter { it.rate!! >= GOOD_RATE }.sortedByDescending { it.rate }.take(HIGHLIGHTS)

    val needsWork: List<HabitYear>
        get() = rated.filter { it.rate!! < GOOD_RATE }.sortedBy { it.rate }.take(HIGHLIGHTS)

    companion object {
        const val GOOD_RATE = 0.7f
        const val HIGHLIGHTS = 3
    }
}

/**
 * Raw counts for one calendar year. Pure, like [StatsCalculator].
 *
 * Unlike the rates there, nothing logged is left out: a completion by an
 * archived habit, or on a day the habit was not due, still happened.
 */
object YearCalculator {

    /** In January the year worth looking at is the one that just ended. */
    fun defaultYear(today: LocalDate, earliest: LocalDate?): Int {
        val previous = today.year - 1
        val hasPrevious = earliest != null && earliest.year <= previous
        return if (today.month.ordinal == 0 && hasPrevious) previous else today.year
    }

    fun compute(
        habits: List<Habit>,
        completions: List<Completion>,
        year: Int,
        today: LocalDate,
        earliest: LocalDate?,
    ): YearCounts {
        val inYear = completions.filter { it.date.year == year }
        val byHabit = inYear.groupBy { it.habitId }

        val from = maxOf(LocalDate(year, 1, 1), earliest ?: today)
        val to = minOf(LocalDate(year, 12, 31), today)
        val dates = generateSequence(from) { it.plus(DatePeriod(days = 1)) }
            .takeWhile { it <= to }
            .toList()

        val counted = habits.map { habit ->
            val logged = byHabit[habit.id].orEmpty()
            val done = logged.mapTo(HashSet()) { it.date }
            val due = dates.filter { date ->
                // Today is not over, so it is not a miss yet.
                (date != today || date in done) && habit.countsOn(date, today, completed = date in done)
            }
            val values = logged.mapNotNull { it.value }
            HabitYear(
                habit = habit,
                times = logged.size,
                due = due.size,
                doneWhenDue = due.count { it in done },
                total = if (habit.isMeasured && values.isNotEmpty()) values.sum() else null,
                months = byMonth(logged),
            )
        }.filter { it.times > 0 || it.due > 0 }

        return YearCounts(
            year = year,
            firstYear = minOf(earliest?.year ?: today.year, today.year),
            lastYear = today.year,
            habits = counted.sortedByDescending { it.times },
            months = byMonth(inYear),
            activeDays = inYear.distinctBy { it.date }.size,
        )
    }

    private fun byMonth(completions: List<Completion>): List<Int> {
        val counts = IntArray(12)
        completions.forEach { counts[it.date.month.ordinal]++ }
        return counts.toList()
    }
}
