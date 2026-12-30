package com.daynotedaily.app
import org.junit.Assert.*
import org.junit.Test
class ManagementTest {
    @Test fun taskGroupingAndSearch() {
        val t=TaskItem(title="Prepare",due="2026-12-28",category="Work",priority="High",details="Send invoice")
        assertEquals("Overdue",t.state("2026-12-29"))
        assertEquals("Today",t.state("2026-12-28"))
        assertEquals("Upcoming",t.state("2026-12-27"))
        assertEquals("Completed",t.copy(done=true).state("2026-12-29"))
        assertTrue(t.matches("invoice")); assertTrue(t.matches("work"))
    }
    @Test fun reportUsesElapsedHabitOpportunitiesAndCurrentSnapshots() {
        val habit=LifeItem(kind=LifeKind.HABIT,title="Read",date="2026-12-27")
        val goal=LifeItem(kind=LifeKind.GOAL,title="Goal",date="2026-12-01",value=4,target=4)
        val note=LifeItem(kind=LifeKind.NOTE,title="Idea",date="2026-12-27")
        val life=LifeData(listOf(habit,goal,note),listOf(HabitDay(habit.id,"2026-12-27"),HabitDay(habit.id,"2026-12-29")))
        val r=Records(life=life).lifeOverview("2026-12","2026-12-29")
        assertEquals(3,r.habitOpportunities);assertEquals(2,r.habitChecks);assertEquals(1,r.notesCreated);assertEquals(1,r.goalsDone)
        assertEquals(0,Records(life=life).lifeOverview("2027-01","2026-12-29").habitOpportunities)
    }
    @Test fun spendingBreakdownOmitsIncome() {
        val rows=listOf(Expense(amount=100,category="Food"),Expense(amount=200,category="Food"),Expense(amount=500,category="Food",kind="Income"),Expense(amount=50,category="Travel"))
        assertEquals(listOf("Food" to 300L,"Travel" to 50L),rows.categoryTotals())
    }
}
