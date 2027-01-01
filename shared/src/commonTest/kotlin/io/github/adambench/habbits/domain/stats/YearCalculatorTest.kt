package io.github.adambench.habbits.domain.stats

import io.github.adambench.habbits.domain.FrequencyType
import io.github.adambench.habbits.domain.Habit
import io.github.adambench.habbits.domain.HabitStatus
import io.github.adambench.habbits.domain.StatusChange
import io.github.adambench.habbits.domain.Weekdays
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class YearCalculatorTest {

    private val newYear = LocalDate(2027, 1, 1)
    private val earliest = LocalDate(2026, 1, 1)
    private val daily = Habit(id = "d", label = "Daily")
    private val fridays = Habit(
        id = "f", label = "Kahf",
        frequencyType = FrequencyType.Weekly, recurringDays = Weekdays.of(listOf(5)),
    )

    private fun done(id: String, vararg dates: LocalDate, value: Int? = null) =
        dates.map { Completion(it, id, value) }

    private fun compute(
        habits: List<Habit>,
        completions: List<Completion>,
        year: Int = 2026,
        today: LocalDate = newYear,
    ) = YearCalculator.compute(habits, completions, year, today, earliest)

    @Test
    fun january_opens_on_the_year_that_just_ended() {
        assertEquals(2026, YearCalculator.defaultYear(newYear, earliest))
        assertEquals(2027, YearCalculator.defaultYear(LocalDate(2027, 2, 1), earliest))
        assertEquals(2027, YearCalculator.defaultYear(newYear, newYear), "no data last year")
        assertEquals(2027, YearCalculator.defaultYear(newYear, null))
    }

    @Test
    fun only_the_chosen_year_is_counted_including_both_ends() {
        val log = done("d", LocalDate(2026, 1, 1), LocalDate(2026, 12, 31), newYear)
        val y = compute(listOf(daily), log)
        assertEquals(2, y.times)
        assertEquals(365, y.habits.single().due)
        assertEquals(1, y.months.first())
        assertEquals(1, y.months.last())
        assertEquals(1, compute(listOf(daily), log, year = 2027).times)
    }

    @Test
    fun off_schedule_and_archived_completions_still_count() {
        val old = daily.copy(
            id = "old", status = HabitStatus.Archived,
            statusHistory = listOf(StatusChange(earliest, HabitStatus.Archived)),
        )
        val y = compute(
            listOf(fridays, old),
            // A Friday and a Saturday, and one from the archived habit.
            done("f", LocalDate(2026, 9, 11), LocalDate(2026, 9, 12)) + done("old", LocalDate(2026, 3, 1)),
        )
        val kahf = y.habits.first { it.habit.id == "f" }
        assertEquals(2, kahf.times)
        assertEquals(1, kahf.doneWhenDue)
        assertEquals(52, kahf.due)
        assertEquals(1, y.habits.first { it.habit.id == "old" }.times)
        assertNull(y.habits.first { it.habit.id == "old" }.rate)
        assertEquals(3, y.times)
    }

    @Test
    fun highlights_follow_the_rate_not_the_count() {
        val everyFriday = (0 until 52).map { LocalDate.fromEpochDays(LocalDate(2026, 1, 2).toEpochDays() + it * 7) }
        val hundred = (0 until 100).map { LocalDate.fromEpochDays(earliest.toEpochDays() + it) }
        val y = compute(
            listOf(daily, fridays),
            done("f", *everyFriday.toTypedArray()) + done("d", *hundred.toTypedArray()),
        )
        assertEquals(listOf("d", "f"), y.habits.map { it.habit.id }, "sorted by raw count")
        assertEquals(listOf("f"), y.wentWell.map { it.habit.id })
        assertEquals(listOf("d"), y.needsWork.map { it.habit.id })
    }

    @Test
    fun an_unfinished_today_is_not_missed() {
        val y = compute(listOf(daily), emptyList(), today = LocalDate(2026, 1, 3))
        assertEquals(2, y.habits.single().due)
    }

    @Test
    fun amounts_are_added_up() {
        val quran = daily.copy(unit = "verses")
        val y = compute(listOf(quran), done("d", LocalDate(2026, 5, 1), LocalDate(2026, 5, 2), value = 50))
        assertEquals(100, y.habits.single().total)
        assertEquals(2, y.habits.single().months[4])
        assertEquals(2, y.activeDays)
    }
}
