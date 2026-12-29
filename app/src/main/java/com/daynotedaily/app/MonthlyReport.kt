package com.daynotedaily.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.YearMonth

// Pure, read-only derived report. Tasks are grouped by due date, because the
// existing database stores completion status but not the completion timestamp.
data class MonthlyReport(
    val month: YearMonth, val loggedDays: Int, val elapsedDays: Int, val loggedElapsedDays: Int,
    val longestStreak: Int, val moodCounts: List<Pair<String, Int>>,
    val income: Long, val spent: Long, val tasks: Int, val done: Int,
    val photos: Int, val categories: List<Pair<String, Long>>,
    val previousSpent: Long, val previousHasExpenses: Boolean
) {
    val balance get() = income - spent
    val pending get() = tasks - done
    val moodTotal get() = moodCounts.sumOf { it.second }
    val consistency get() = if (elapsedDays == 0) 0f else (loggedElapsedDays.toFloat()/elapsedDays).coerceIn(0f,1f)
    val taskProgress get() = if (tasks == 0) 0f else done.toFloat()/tasks
    val empty get() = loggedDays == 0 && tasks == 0 && income == 0L && spent == 0L
    val tip get() = when {
        empty -> "Add a journal entry, task or money record to start your report."
        pending > 0 -> "Review your remaining ${pending} task(s) due this month."
        elapsedDays > 0 && loggedElapsedDays < elapsedDays -> "Try writing a short journal entry on more days."
        spent > income -> "Recorded expenses exceed recorded income this month."
        else -> "Keep recording your small wins and reviewing your progress."
    }
}

fun monthlyReport(all: Records, month: YearMonth, asOf: LocalDate): MonthlyReport {
    fun matches(date: String, target: YearMonth) =
        runCatching { YearMonth.from(LocalDate.parse(date)) == target }.getOrDefault(false)
    val notes = all.journals.filter { matches(it.date, month) && !it.empty }.distinctBy { it.date }
    val days = notes.map { LocalDate.parse(it.date) }.sorted()
    var streak = 0
    var longest = 0
    var previous: LocalDate? = null
    for (date in days) {
        streak = if (previous?.plusDays(1) == date) streak + 1 else 1
        longest = maxOf(longest, streak)
        previous = date
    }
    val moodGroups = notes.map { it.mood.trim() }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount()
    val counts = (moods + moodGroups.keys.filterNot { it in moods }.sorted()).distinct()
        .map { it to (moodGroups[it] ?: 0) }
    val tasks = all.tasks.filter { matches(it.due, month) }
    val money = all.expenses.filter { matches(it.date, month) }
    val spent = money.filter { it.kind == "Expense" }
    val older = all.expenses.filter { it.kind == "Expense" && matches(it.date, month.minusMonths(1)) }
    val elapsed = when {
        month < YearMonth.from(asOf) -> month.lengthOfMonth()
        month == YearMonth.from(asOf) -> asOf.dayOfMonth
        else -> 0
    }
    return MonthlyReport(month, days.size, elapsed, days.count { !it.isAfter(asOf) }, longest, counts,
        money.filter { it.kind == "Income" }.sumOf { it.amount }, spent.sumOf { it.amount },
        tasks.size, tasks.count { it.done }, notes.flatMap { it.photos }.toSet().size,
        spent.groupBy { it.category.ifBlank { "General" } }.map { (k,v) -> k to v.sumOf { it.amount } }
            .sortedWith(compareByDescending<Pair<String,Long>> { it.second }.thenBy { it.first }),
        older.sumOf { it.amount }, older.isNotEmpty())
}

@Composable fun SmartMonthlyReport(all: Records, month: String, asOf: String) {
    val report = remember(all,month,asOf) { monthlyReport(all, YearMonth.parse(month), LocalDate.parse(asOf)) }
    Panel {
        Label("SMART MONTHLY LIFE REPORT", Sage)
        Strong(month.monthName())
        Hint("A private, offline summary of your saved records.")
        if (report.empty) Hint("No activity recorded for this month yet.")

        Label("MONEY • PKR")
        ReportValue("Income", report.income.rs(), Sage)
        ReportValue("Expenses", report.spent.rs(), Clay)
        ReportValue("Net balance", report.balance.rs(), if(report.balance < 0) Clay else Sage)
        if (report.previousHasExpenses) {
            val delta = report.spent - report.previousSpent
            Hint(when {
                delta > 0 -> "${delta.rs()} more spent than the previous month."
                delta < 0 -> "${(-delta).rs()} less spent than the previous month."
                else -> "Spending unchanged from the previous month."
            })
        } else Hint("No earlier expenses recorded for comparison.")
        if (report.categories.isNotEmpty()) {
            Label("SPENDING BY CATEGORY")
            report.categories.forEach { (category, amount) -> ReportValue(category, amount.rs()) }
        }
        HorizontalDivider()

        Label("JOURNAL CONSISTENCY")
        ReportValue("Days recorded", "${report.loggedDays} / ${report.month.lengthOfMonth()}")
        if(report.elapsedDays > 0) {
            ReportBar(report.consistency, Sage)
            Hint("${(report.consistency*100).toInt()}% of elapsed days • ${report.elapsedDays} days elapsed")
        } else Hint("This month has not started yet.")
        ReportValue("Longest streak", "${report.longestStreak} days")
        ReportValue("Photo memories", "${report.photos}")
        HorizontalDivider()

        Label("MOOD OVERVIEW")
        if(report.moodTotal == 0) Hint("No moods logged yet.")
        else report.moodCounts.forEachIndexed { index, (mood,count) ->
            ReportValue(mood, "$count")
            ReportBar(count.toFloat()/report.moodTotal, if(index >= 3) Clay else Sage)
        }
        HorizontalDivider()

        Label("TASK PROGRESS")
        ReportValue("Completed", "${report.done} / ${report.tasks}")
        ReportBar(report.taskProgress,Sage)
        Hint(if(report.tasks==0) "No tasks due this month." else "${(report.taskProgress*100).toInt()}% complete • ${report.pending} remaining")
        Hint("Tasks are grouped by due date; completion dates are not recorded.")
        HorizontalDivider()
        Strong("Next step")
        Hint(report.tip)
    }
}
@Composable private fun ReportValue(label:String,value:String,color:Color=Ink) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label,Modifier.weight(1f),fontSize=14.sp,color=Muted)
        Text(value,fontSize=14.sp,fontWeight=FontWeight.SemiBold,color=color)
    }
}
@Composable private fun ReportBar(fraction:Float,color:Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Mint)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f,1f)).fillMaxHeight().background(color,CircleShape))
    }
}
