package com.daynotedaily.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.YearMonth

@Composable fun CalendarGrid(m: DayModel, period: Records) {
    val month=YearMonth.parse(m.month)
    val offset=month.atDay(1).dayOfWeek.value-1
    val days=month.lengthOfMonth()
    val marked=period.journals.map { it.date }+period.tasks.map { it.due }+period.expenses.map { it.date } + (m.data.life?.items.orEmpty().map {it.date}) + (m.data.life?.days.orEmpty().map {it.date})
    Panel {
        Row {
            "MTWTFSS".forEach { Text(it.toString(),Modifier.weight(1f),textAlign=TextAlign.Center,fontSize=12.sp,color=Muted) }
        }
        Column {
            repeat((days+offset+6)/7) { week ->
                Row {
                    repeat(7) { col ->
                        val n=week*7+col-offset+1
                        if(n !in 1..days) Spacer(Modifier.weight(1f))
                        else {
                            val day=month.atDay(n).toString()
                            val selected=m.selected==day
                            val bg=if(selected) Sage else if(day==m.day) Mint else Color.Transparent
                            Column(Modifier.weight(1f).padding(1.dp).clip(CircleShape).background(bg).clickable {m.selected=day}.padding(vertical=5.dp),
                                horizontalAlignment=Alignment.CenterHorizontally) {
                                Text(n.toString(),fontSize=14.sp,lineHeight=20.sp,color=if(selected) Color.White else Ink)
                                Box(Modifier.size(5.dp).background(if(day in marked) (if(selected) Sand else Sage) else Color.Transparent,CircleShape))
                            }
                        }
                    }
                }
            }
        }
        Hint("A dot marks a day with saved records.")
    }
}
@Composable fun HistoryScreen(m: DayModel) {
    var yearly by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf("All moods") }
    val c=LocalContext.current
    val period=remember(m.data,m.month,yearly) { m.data.period(if(yearly) m.month.take(4) else m.month) }
    val day=m.data.period(m.selected)
    val note=day.journals.firstOrNull()
    LazyColumn(contentPadding=margins,verticalArrangement=gap) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionTitle("History") }
                TextButton(onClick={pickDate(c,m.selected) { yearly=false; m.month=it.take(7); m.selected=it }}) { Text("Jump to date") }
            }
        }
        item { Choice(listOf("Monthly","Yearly"), if(yearly) "Yearly" else "Monthly") { yearly=it=="Yearly" } }
        item {
            MonthNav(m.month,yearly) { m.month=it; m.selected=if(m.day.startsWith(it)) m.day else "$it-01" }
        }
        if(!yearly) {
            item { SmartMonthlyReport(m.data,m.month,m.day) }
            item { LifeReportPanel(m.data,m.month,m.day) }
            item { CalendarGrid(m,period) }
            item {
                Panel {
                    Label(m.selected.pretty().uppercase(),Sage)
                    if(note!=null) {
                        if(note.mood.isNotBlank()) Strong(note.mood)
                        Text(note.preview,maxLines=3,overflow=TextOverflow.Ellipsis,color=Ink)
                        if(note.photos.isNotEmpty()) Hint("Photos: ${note.photos.size}")
                    }
                    Primary(if(note==null) "Write entry" else "Open entry",Icons.AutoMirrored.Outlined.MenuBook) { m.navigate(Page.Journal,m.selected) }
                    day.tasks.forEach { TaskLine(it,m) }
                    day.expenses.forEach { MoneyLine(it,m) }
                    val life=m.data.life ?: LifeData()
                    val checks=life.days.count {it.date==m.selected}
                    val records=life.items.filter {it.date==m.selected}
                    if(checks>0 || records.isNotEmpty()) {
                        HorizontalDivider()
                        Label("LIFE MANAGER")
                        Hint("$checks habit check-ins · ${records.size} other records")
                        records.groupBy {it.kind}.forEach { (kind,items) -> Hint("${kind.name.lowercase().replaceFirstChar {it.uppercase()}}: ${items.size}") }
                        TextButton(onClick={m.navigate(Page.LifeHub)}) {Text("Open life manager")}
                    }
                }
            }
        }
        if(yearly) item {
            Panel {
                Label("YEARLY REPORT",Sage)
                Strong("${period.journals.size} journal entries  •  ${period.photos.size} photos")
                Hint("${period.done} of ${period.tasks.size} tasks due in this period completed")
                val mood=period.journals.map { it.mood }.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
                if(mood.isNotEmpty()) Hint(mood.entries.joinToString("   ") { "${it.key} × ${it.value}" })
                HorizontalDivider()
                Totals(period)
                Strong("Balance   "+(period.income-period.spent).rs())
                val categories=period.expenses.filter { it.kind=="Expense" }.groupBy { it.category }
                    .mapValues { (_,items)->items.sumOf { it.amount } }.toList().sortedByDescending { it.second }
                if(categories.isNotEmpty()) Label("SPENDING BY CATEGORY")
                categories.forEach { (cat,sum) ->
                    Row { Text(cat,Modifier.weight(1f),color=Muted,fontSize=14.sp); Text(sum.rs(),color=Ink,fontSize=14.sp) }
                }
            }
        }
        item { Insights(m.data,period,if(yearly) m.month.take(4) else m.month) }
        if(yearly) items((1..12).toList()) { n ->
            val key=YearMonth.of(m.month.take(4).toInt(),n).toString()
            val data=period.period(key)
            Panel(Modifier.clip(corners).clickable { m.month=key; m.selected=key+"-01"; yearly=false }) {
                Strong(key.monthName()+"  ›")
                Hint("${data.journals.size} entries  •  ${data.done}/${data.tasks.size} tasks  •  ${(data.income-data.spent).rs()}")
            }
        }
        else if(period.journals.isNotEmpty()) {
            item { Label("ALL ENTRIES THIS MONTH"); SearchField(query,{query=it},"Search journal text")
                FilterRow(listOf("All moods")+moods,mood){mood=it} }
            val shown=period.journals.filter {it.matches(query)&&(mood=="All moods"||it.mood==mood)}
            if(shown.isEmpty()) item { Hint("No matching entries. Change search or mood.") }
            items(shown,key={it.date}) { n ->
                Panel(Modifier.clip(corners).clickable { m.navigate(Page.Journal,n.date) }) {
                    Strong(n.date.pretty("EEE, d MMM")+"    "+n.mood)
                    Text(n.preview,maxLines=2,overflow=TextOverflow.Ellipsis,color=Muted)
                }
            }
        }
    }
}
