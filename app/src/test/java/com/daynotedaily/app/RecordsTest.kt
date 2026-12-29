package com.daynotedaily.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
class RecordsTest {
    @Test fun amountsUsePaisa() {
        assertEquals(10L, "0.10".rupeesToPaisa())
        assertEquals(87505L, "875.05".rupeesToPaisa())
        assertEquals("Rs 10,321.99", 1032199L.rs())
        assertEquals("Rs -5", (-500L).rs())
        for(input in listOf("","-15","0","3.456","12a","NaN","3e2","10000000000"))
            assertNull(input.rupeesToPaisa())
    }
    @Test fun reportBoundaries() {
        val data=Records(
            listOf(Journal("2024-02-29"),Journal("2024-03-01")),
            listOf(TaskItem(due="2024-02-29",done=true),TaskItem(due="2024-03-01")),
            listOf(Expense(amount=60000,kind="Income",date="2024-02-01"),
                Expense(amount=950,date="2024-02-29"), Expense(amount=60,date="2024-03-01"),
                Expense(amount=500,date="2023-12-31")))
        val month=data.period("2024-02")
        assertEquals(59050L, month.income-month.spent)
        assertEquals(1,month.done)
        assertEquals(1,month.journals.size)
        assertEquals(1010L,data.period("2024").spent)
        assertTrue(data.period("2025").empty)
    }
    @Test fun dueAlarms() {
        val t=TaskItem(due="2028-02-29",alarm="20:00")
        val instant=LocalDateTime.parse("2028-02-29T20:00").atZone(ZoneId.systemDefault()).toInstant()
        assertEquals(instant.toEpochMilli(),t.trigger())
        assertNull(t.copy(done=true).trigger())
        assertNull(t.copy(alarm="").trigger())
        assertEquals("8:00 PM","20:00".clock())
    }
    @Test fun blankAndPhotoEntries() {
        val blank=Journal("2024-02-29")
        assertTrue(blank.empty)
        assertFalse(blank.copy(mood="Good").empty)
        assertEquals("Photo memory",blank.copy(photos=listOf("photo")).preview)
        assertEquals("Thu, 29 Feb 2024",blank.date.pretty())
    }
}
