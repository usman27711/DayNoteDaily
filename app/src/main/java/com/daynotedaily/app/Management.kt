package com.daynotedaily.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

val taskPriorities = listOf("Low","Normal","High")
fun TaskItem.state(day:String) = when {
    done -> "Completed"
    due < day -> "Overdue"
    due == day -> "Today"
    else -> "Upcoming"
}
fun TaskItem.matches(query:String) = listOf(title,category,priority,details).any { it.contains(query,true) }
fun Expense.matches(query:String) = listOf(title,category,kind,date).any { it.contains(query,true) }
fun Journal.matches(query:String) = (answers+listOf(mood,date)).any { it.contains(query,true) }
fun List<Expense>.categoryTotals():List<Pair<String,Long>> = filter { it.kind=="Expense" }.groupBy {it.category.ifBlank {"General"}}
    .map { (category,records) -> category to records.sumOf {it.amount} }.sortedByDescending {it.second}
data class LifeOverview(val habitChecks:Int,val habitOpportunities:Int,val habits:Int,val wellnessDays:Int,
    val notesCreated:Int,val budgets:Int,val exceeded:Int,val goalsDone:Int,val goals:Int,val checklistDone:Int,val checklist:Int)
fun Records.lifeOverview(month:String,asOf:String):LifeOverview {
    val l=life ?: LifeData()
    val period=YearMonth.parse(month)
    val first=period.atDay(1)
    val last=minOf(period.atEndOfMonth(),LocalDate.parse(asOf))
    val habits=l.of(LifeKind.HABIT)
    val eligible=habits.filter { last>=first && LocalDate.parse(it.date)<=last }
    val starts=eligible.associate { it.id to maxOf(first,LocalDate.parse(it.date)) }
    val checks=l.days.count { day -> starts[day.id]?.let { LocalDate.parse(day.date) in it..last } ?: false }
    val opportunities=starts.values.sumOf { start -> if(start>last) 0 else (last.toEpochDay()-start.toEpochDay()+1).toInt() }
    val budgets=l.of(LifeKind.BUDGET).filter { it.date.startsWith(month) }
    val goals=l.of(LifeKind.GOAL)
    val list=l.of(LifeKind.CHECKLIST)
    return LifeOverview(checks,opportunities,eligible.size,l.of(LifeKind.WELLNESS).count { it.date.startsWith(month) && it.date<=asOf },
        l.of(LifeKind.NOTE).count {it.date.startsWith(month)},budgets.size,budgets.count {it.budgetSpent(expenses)>it.target},
        goals.count {it.value==it.target},goals.size,list.count {it.value==1L},list.size)
}
@Composable fun SearchField(query:String,change:(String)->Unit, hint:String="Search records") {
    OutlinedTextField(query,change,Modifier.fillMaxWidth(),singleLine=true,label={Text(hint)},leadingIcon={Icon(Icons.Outlined.Search,null)},
        trailingIcon={if(query.isNotBlank()) IconButton(onClick={change("")}) {Icon(Icons.Outlined.Close,"Clear search")}})
}
@Composable fun FilterRow(options:List<String>,selected:String,choose:(String)->Unit) {
    LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(options.distinct()) { option ->
            FilterChip(selected=selected==option,onClick={choose(option)},label={Text(option)})
        }
    }
}
@Composable fun Metric(label:String,value:String) {
    Column(verticalArrangement=Arrangement.spacedBy(2.dp)) { Hint(label);Strong(value) }
}
@Composable fun LifeReportPanel(all:Records,month:String,day:String) {
    val overview=remember(all,month,day) { all.lifeOverview(month,day) }
    Panel {
        SectionTitle("Life manager report",month.monthName())
        Label("MONTHLY ACTIVITY",Sage)
        Strong("${overview.habitChecks} / ${overview.habitOpportunities} habit check-ins")
        if(overview.habitOpportunities>0) LinearProgressIndicator(progress={overview.habitChecks.toFloat()/overview.habitOpportunities},modifier=Modifier.fillMaxWidth())
        Hint("${overview.habits} eligible habits · ${overview.wellnessDays} wellness days · ${overview.notesCreated} notes created")
        Strong("${overview.exceeded} of ${overview.budgets} budgets exceeded",color=if(overview.exceeded>0) Clay else Sage)
        HorizontalDivider()
        Label("CURRENT SNAPSHOT • NOT HISTORICAL",Sage)
        Strong("Goals: ${overview.goalsDone} / ${overview.goals} achieved")
        Strong("Checklists: ${overview.checklistDone} / ${overview.checklist} complete")
    }
}
