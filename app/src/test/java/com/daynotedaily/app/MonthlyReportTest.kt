package com.daynotedaily.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthlyReportTest {
    private val month = YearMonth.parse("2024-02")
    private fun report(data:Records, date:String="2024-03-01") =
        monthlyReport(data,month,LocalDate.parse(date))

    @Test fun emptyAndFuturePeriods() {
        val empty = report(Records())
        assertTrue(empty.empty)
        assertEquals(29,empty.elapsedDays)
        assertEquals(0f,empty.consistency,0f)
        assertEquals(0f,empty.taskProgress,0f)
        assertEquals(0,report(Records(),"2024-01-31").elapsedDays)
    }

    @Test fun boundariesAmountsAndTasks() {
        val data=Records(
            journals=listOf(Journal("2024-02-28",mood=moods[0]),Journal("2024-02-29",mood=moods[1]),
                Journal("2024-03-01",mood=moods[2]),Journal("2024-02-10"),Journal("bad",mood=moods[1])),
            tasks=listOf(TaskItem(due="2024-02-01",done=true),TaskItem(due="2024-02-29"),
                TaskItem(due="2024-03-01",done=true)),
            expenses=listOf(Expense(date="2024-02-01",amount=12501,kind="Income"),
                Expense(date="2024-02-29",amount=2751,category="Food"),
                Expense(date="2024-02-01",amount=300,category="Food"),
                Expense(date="2024-01-31",amount=4000),Expense(date="2024-03-01",amount=9999)))
        val result=report(data)
        assertEquals(2,result.loggedDays)
        assertEquals(2,result.longestStreak)
        assertEquals(2,result.moodTotal)
        assertEquals(1,result.moodCounts.toMap()[moods[0]])
        assertEquals(12501L,result.income)
        assertEquals(3051L,result.spent)
        assertEquals(9450L,result.balance)
        assertEquals(listOf("Food" to 3051L),result.categories)
        assertEquals(4000L,result.previousSpent)
        assertTrue(result.previousHasExpenses)
        assertEquals(2,result.tasks)
        assertEquals(1,result.done)
        assertEquals(0.5f,result.taskProgress,0f)
        assertEquals(5,data.journals.size)
        assertEquals(5,data.expenses.size)
        assertEquals(result, report(data))
    }

    @Test fun currentMonthUsesElapsedDaysAndUniqueEntries() {
        val notes=listOf(Journal("2024-02-01",mood="Custom"),Journal("2024-02-01",mood="Custom"),
            Journal("2024-02-02",photos=listOf("one")),Journal("2024-02-04",mood=moods[1]), Journal("2024-02-07",mood=moods[1]))
        val result=report(Records(journals=notes),"2024-02-06")
        assertEquals(4,result.loggedDays)
        assertEquals(2,result.longestStreak)
        assertEquals(1,result.photos)
        assertEquals(1,result.moodCounts.toMap()["Custom"])
        assertEquals(0.5f,result.consistency,0f)
    }
}
