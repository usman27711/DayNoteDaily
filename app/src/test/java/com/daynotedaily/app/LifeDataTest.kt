package com.daynotedaily.app

import org.junit.Assert.*
import org.junit.Test

class LifeDataTest {
    @Test fun streakIncludesYesterdayUntilTodayIsChecked() {
        val habit=LifeItem(kind=LifeKind.HABIT,title="Read",date="2026-12-01")
        val data=LifeData(listOf(habit), listOf(HabitDay(habit.id,"2026-12-27"),HabitDay(habit.id,"2026-12-28")))
        assertEquals(2,data.checked().streak(habit.id,"2026-12-29"))
        assertEquals(0,data.streak(habit.id,"2026-12-30"))
        assertFalse(data.completed(habit.id,"2026-12-29"))
    }
    @Test fun budgetsUseOnlyMatchingExpensesAndMonth() {
        val budget=LifeItem(kind=LifeKind.BUDGET,title="Food",category="Food",date="2026-12-01",target=10000)
        val expenses=listOf(
            Expense(amount=2500,category="food",date="2026-12-02"),
            Expense(amount=900,kind="Income",category="Food",date="2026-12-02"),
            Expense(amount=800,category="Travel",date="2026-12-02"),
            Expense(amount=700,category="Food",date="2026-11-02")
        )
        assertEquals(2500L,budget.checked().budgetSpent(expenses))
        assertEquals(3300L,budget.copy(category="").budgetSpent(expenses))
    }
    @Test fun invalidProgressCannotBeSaved() {
        val goal=LifeItem(kind=LifeKind.GOAL,title="Book",value=8,target=5)
        assertTrue(runCatching { goal.checked() }.isFailure)
        assertEquals(5L,goal.copy(value=5).checked().value)
    }
    @Test fun backupRejectsOrphanHabitAndDuplicateWellness() {
        val wellness=LifeItem(kind=LifeKind.WELLNESS,title="Wellness",category="Okay",date="2026-12-02")
        assertTrue(runCatching {LifeData(listOf(wellness,wellness.copy(id=java.util.UUID.randomUUID().toString()))).checked()}.isFailure)
        assertTrue(runCatching {LifeData(days=listOf(HabitDay(wellness.id,"2026-12-02"))).checked()}.isFailure)
    }
}
