package com.daynotedaily.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import java.time.YearMonth

val lifePages = listOf(Page.Habits,Page.Goals,Page.Notes,Page.Wellness,Page.Budgets,Page.Checklists)
private fun Page.kind() = when(this) {
    Page.Habits -> LifeKind.HABIT
    Page.Goals -> LifeKind.GOAL
    Page.Notes -> LifeKind.NOTE
    Page.Wellness -> LifeKind.WELLNESS
    Page.Budgets -> LifeKind.BUDGET
    else -> LifeKind.CHECKLIST
}
private data class Destination(val page: Page,val title: String,val detail: String,val icon: ImageVector)
private fun groups() = listOf(
    "Journal & memories" to listOf(Destination(Page.Journal,"Daily journal","Mood, photos and reflections",Icons.Outlined.Edit),
        Destination(Page.Notes,"Quick notes","Ideas, thoughts and lists",Icons.Outlined.Description)),
    "Productivity" to listOf(Destination(Page.Tasks,"Tasks & reminders","Plan your day",Icons.Outlined.CheckCircle),
        Destination(Page.Habits,"Habit tracker","Daily check-ins and streaks",Icons.Outlined.Repeat),
        Destination(Page.Goals,"Goals","Track your progress",Icons.Outlined.Flag),
        Destination(Page.Checklists,"Checklists","Shopping, travel and more",Icons.Outlined.List)),
    "Money" to listOf(Destination(Page.Money,"Income & expenses","Your daily transactions",Icons.Outlined.Payments),
        Destination(Page.Budgets,"Monthly budgets","Limits and actual spending",Icons.Outlined.AccountBalanceWallet)),
    "Wellbeing" to listOf(Destination(Page.Wellness,"Wellness log","Water, sleep and energy",Icons.Outlined.FavoriteBorder)),
    "Insights & security" to listOf(Destination(Page.History,"History & monthly report","Calendar, trends and PDF",Icons.Outlined.Insights),
        Destination(Page.Settings,"Settings & privacy","PIN, backup and themes",Icons.Outlined.Settings))
)
@Composable fun LifeDashboard(m: DayModel) {
    val life=m.data.life ?: LifeData()
    val habits=life.of(LifeKind.HABIT).filter { it.date <= m.day }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Strong("Your life manager",Modifier.weight(1f))
            TextButton(onClick={m.navigate(Page.LifeHub)}) { Text("All categories ›") }
        }
        Hint("${habits.count { life.completed(it.id,m.day) }} / ${habits.size} habits today · ${life.of(LifeKind.GOAL).count { it.value < it.target }} active goals")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            ActionTile("Habits",Icons.Outlined.Repeat,Modifier.weight(1f)) {m.navigate(Page.Habits)}
            ActionTile("Goals",Icons.Outlined.Flag,Modifier.weight(1f)) {m.navigate(Page.Goals)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            ActionTile("Notes",Icons.Outlined.Description,Modifier.weight(1f)) {m.navigate(Page.Notes)}
            ActionTile("Explore",Icons.Outlined.Apps,Modifier.weight(1f)) {m.navigate(Page.LifeHub)}
        }
    }
}
@Composable fun LifeHubScreen(m: DayModel) {
    var search by remember {mutableStateOf("")}
    val l=m.data.life ?: LifeData()
    fun info(page:Page)=when(page) {
        Page.Journal -> "${m.data.journals.size} entries"
        Page.Tasks -> "${m.data.tasks.count {!it.done}} pending"
        Page.Money -> "${m.data.period(m.day.take(7)).expenses.size} this month"
        Page.History -> "Monthly & yearly"
        Page.Settings -> "Privacy & backup"
        else -> "${l.of(page.kind()).size} records"
    }
    LazyColumn(contentPadding=margins,verticalArrangement=gap) {
        item { SectionTitle("Life manager","All your tools, organized in one place.") }
        item { SearchField(search,{search=it},"Find a feature") }
        groups().forEach { (title, destinations) ->
            val visible=destinations.filter {search.isBlank() || listOf(title,it.title,it.detail).any {t->t.contains(search,true)}}
            if(visible.isNotEmpty()) item {
                Panel {
                    Label(title.uppercase(),Sage)
                    visible.forEach { d ->
                        Row(Modifier.fillMaxWidth().clickable {m.navigate(d.page)}.padding(vertical=9.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).background(Mint,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center) {
                                Icon(d.icon,null,tint=Sage)
                            }
                            Column(Modifier.padding(horizontal=12.dp).weight(1f)) { Strong(d.title); Hint(d.detail); Hint(info(d.page),Sage) }
                            Icon(Icons.Outlined.ChevronRight,null,tint=Muted)
                        }
                    }
                }
            }
        }
    }
}
@Composable fun LifeScreen(m: DayModel) {
    val page=m.page
    val kind=page.kind()
    val life=m.data.life ?: LifeData()
    val d=groups().flatMap { it.second }.first { it.page==page }
    var search by remember { mutableStateOf("") }
    var month by remember { mutableStateOf(m.day.take(7)) }
    var editing by remember { mutableStateOf<LifeItem?>(null) }
    var habitDate by remember { mutableStateOf(m.day) }
    var category by remember {mutableStateOf("All categories")}
    var status by remember {mutableStateOf("All")}
    var sort by remember {mutableStateOf("Newest")}
    val statuses=when(kind) {
        LifeKind.HABIT->listOf("All","Pending","Done")
        LifeKind.GOAL,LifeKind.CHECKLIST->listOf("All","In progress","Completed")
        LifeKind.BUDGET->listOf("All","Within limit","Over limit")
        else->listOf("All")
    }
    fun state(i:LifeItem)=when(kind) {
        LifeKind.HABIT->if(life.completed(i.id,habitDate)) "Done" else "Pending"
        LifeKind.GOAL->if(i.value==i.target) "Completed" else "In progress"
        LifeKind.CHECKLIST->if(i.value==1L) "Completed" else "In progress"
        LifeKind.BUDGET->if(i.budgetSpent(m.data.expenses)>i.target) "Over limit" else "Within limit"
        else->"All"
    }
    val all=life.of(kind)
    val scoped=all.filter { (kind !in listOf(LifeKind.BUDGET,LifeKind.WELLNESS) || it.date.startsWith(month)) &&
        (kind!=LifeKind.HABIT || it.date<=habitDate) }
    val filtered=scoped.filter { (search.isBlank() || listOf(it.title,it.category,it.note,it.date).any { text -> text.contains(search,true) }) &&
        (category=="All categories" || it.category.ifBlank {"Uncategorized"}==category) &&
        (status=="All"||state(it)==status) }.let { list ->
            when(sort) {"A–Z"->list.sortedBy {it.title.lowercase()};"Oldest"->list.sortedBy {it.date};else->list.sortedByDescending {it.date}}
        }
    fun newItem():LifeItem {
        if(kind==LifeKind.WELLNESS) return all.firstOrNull { it.date==m.day } ?: LifeItem(kind=kind,title="Wellness",date=m.day,category="Okay")
        return LifeItem(kind=kind,date=if(kind==LifeKind.BUDGET) "$month-01" else m.day)
    }
    LazyColumn(contentPadding=margins,verticalArrangement=gap) {
        item {
            TextButton(onClick={m.navigate(Page.LifeHub)},contentPadding=PaddingValues(0.dp)) { Text("‹ All categories") }
            SectionTitle(d.title,d.detail)
        }
        if(kind in listOf(LifeKind.BUDGET,LifeKind.WELLNESS)) item {
            MonthNav(month) {month=it;category="All categories";status="All"}
            Panel {
                if(kind==LifeKind.BUDGET) {
                    Strong("Total expenses: ${m.data.period(month).spent.rs()}")
                    Hint("${scoped.count {state(it)=="Over limit"}} over limit · ${scoped.size} budgets")
                    Hint("Budgets may overlap; limits are evaluated individually.")
                } else {
                    Strong("${scoped.size} days logged")
                    if(scoped.isNotEmpty()) Hint("Average: ${scoped.map {it.value}.average().let {String.format(java.util.Locale.US,"%.1f",it)}} glasses · ${scoped.map {it.target}.average().toInt()} sleep minutes per logged day")
                    Hint("Only your recorded days are included.")
                }
            }
        }
        if(kind==LifeKind.HABIT) item {
            Panel {
                Label("CHECK-IN DATE")
                DateButton(habitDate) { if(it<=m.day) habitDate=it else m.toast("Choose today or an earlier date") }
                val eligible=all.filter { it.date<=habitDate }
                Strong("${eligible.count { life.completed(it.id,habitDate) }} of ${eligible.size} completed")
            }
        }
        item {
            Primary(if(kind==LifeKind.WELLNESS) "Log today's wellness" else "Add ${when(kind) {
                LifeKind.HABIT->"habit";LifeKind.GOAL->"goal";LifeKind.NOTE->"note";LifeKind.BUDGET->"budget";else->"checklist item"
            }}",Icons.Outlined.Add) { if(kind==LifeKind.WELLNESS) month=m.day.take(7); editing=newItem() }
        }
        if(kind in listOf(LifeKind.GOAL,LifeKind.CHECKLIST)) item { Panel {
            val done=scoped.count {state(it)=="Completed"}
            Strong("$done of ${scoped.size} completed")
            if(scoped.isNotEmpty()) LinearProgressIndicator(progress={done.toFloat()/scoped.size},modifier=Modifier.fillMaxWidth())
        } }
        item { SearchField(search,{search=it},"Search ${d.title.lowercase()}") }
        if(statuses.size>1) item { FilterRow(statuses,status){status=it} }
        if(kind!=LifeKind.WELLNESS) item {
            FilterRow(listOf("All categories")+scoped.map {it.category.ifBlank {"Uncategorized"}}.distinct().sorted(),category){category=it}
        }
        item { FilterRow(listOf("Newest","Oldest","A–Z"),sort){sort=it};Hint("${filtered.size} of ${scoped.size} records") }
        if(filtered.isEmpty()) item { Empty(d.icon,if(scoped.isEmpty()) "Nothing here yet" else "No matching records","Add a record or change filters.") }
        val grouped=if(kind in listOf(LifeKind.NOTE,LifeKind.GOAL,LifeKind.CHECKLIST,LifeKind.HABIT)) filtered.groupBy {it.category.ifBlank {"Uncategorized"}} else mapOf("" to filtered)
        grouped.forEach { (group,records) ->
        if(group.isNotBlank()) item { Label("$group · ${records.size}") }
        items(records,key={it.id}) { item ->
            Panel {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    if(kind==LifeKind.HABIT) Checkbox(checked=life.completed(item.id,habitDate),
                        enabled=habitDate>=item.date,onCheckedChange={m.toggleHabit(item,habitDate,it)})
                    if(kind==LifeKind.CHECKLIST) Checkbox(checked=item.value==1L,onCheckedChange={m.saveLife(item.copy(value=if(it) 1 else 0))})
                    Column(Modifier.weight(1f)) {
                        Strong(if(kind==LifeKind.WELLNESS) item.date.pretty() else item.title)
                        if(item.category.isNotBlank() && kind!=LifeKind.BUDGET) Hint(item.category)
                    }
                    IconButton(onClick={editing=item}) {Icon(Icons.Outlined.Edit,"Edit")}
                    IconButton(onClick={m.ask("Delete this record?") {m.deleteLife(item)}}) {Icon(Icons.Outlined.Delete,"Delete",tint=Clay)}
                }
                when(kind) {
                    LifeKind.HABIT -> Hint("Current streak: ${life.streak(item.id,m.day)} days · Started ${item.date.pretty("d MMM yyyy")}")
                    LifeKind.GOAL -> {
                        val ratio=(item.value.toDouble()/item.target).toFloat().coerceIn(0f,1f)
                        LinearProgressIndicator(progress={ratio},modifier=Modifier.fillMaxWidth())
                        Hint("${item.value} / ${item.target} · ${(ratio*100).toInt()}%")
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick={m.saveLife(item.copy(value=item.value-1))},enabled=item.value>0,modifier=Modifier.weight(1f)) { Text("− 1") }
                            Button(onClick={m.saveLife(item.copy(value=item.value+1))},enabled=item.value<item.target,modifier=Modifier.weight(1f)) { Text("+ 1") }
                        }
                    }
                    LifeKind.BUDGET -> {
                        val spent=item.budgetSpent(m.data.expenses)
                        Hint(if(item.category.isBlank()) "All categories" else item.category)
                        Strong("${spent.rs()} / ${item.target.rs()}")
                        LinearProgressIndicator(progress={(spent.toDouble()/item.target).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=if(spent>item.target) Clay else Sage)
                        Hint(if(spent>item.target) "Over by ${(spent-item.target).rs()}" else "${(item.target-spent).rs()} remaining",if(spent>item.target) Clay else Muted)
                    }
                    LifeKind.WELLNESS -> Hint("Water: ${item.value} glasses · Sleep: ${item.target/60}h ${item.target%60}m · Energy: ${item.category}")
                    else -> Unit
                }
                if(kind==LifeKind.HABIT) {
                    val days=(6 downTo 0).map {java.time.LocalDate.parse(habitDate).minusDays(it.toLong()).toString()}
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        days.forEach {day -> Column(horizontalAlignment=Alignment.CenterHorizontally) {
                            Hint(day.pretty("EEE"))
                            Icon(if(life.completed(item.id,day)) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                if(life.completed(item.id,day)) "Completed" else "Not completed",tint=if(life.completed(item.id,day)) Sage else Muted)
                        }}
                    }
                }
                if(kind in listOf(LifeKind.NOTE,LifeKind.GOAL,LifeKind.CHECKLIST)) Hint("Created ${item.date.pretty("d MMM yyyy")}")
                if(item.note.isNotBlank()) Text(item.note,fontSize=14.sp,color=Ink)
            }
        }
        }
    }
    editing?.let { item -> LifeEditor(m,item,all,onClose={editing=null}) { saved -> m.saveLife(saved);editing=null } }
}
@Composable private fun LifeEditor(m: DayModel,item: LifeItem,existing: List<LifeItem>,onClose:()->Unit,onSave:(LifeItem)->Unit) {
    var title by remember {mutableStateOf(item.title)}
    var category by remember {mutableStateOf(item.category)}
    var note by remember {mutableStateOf(item.note)}
    var date by remember {mutableStateOf(item.date)}
    var value by remember {mutableStateOf(item.value.toString())}
    var target by remember {mutableStateOf(if(item.kind==LifeKind.BUDGET) (if(item.target==0L) "" else java.math.BigDecimal.valueOf(item.target,2).toPlainString()) else if(item.target==0L && item.kind==LifeKind.GOAL) "" else item.target.toString())}
    var error by remember {mutableStateOf("")}
    val kind=item.kind
    AlertDialog(onDismissRequest=onClose,title={Text("${if(existing.any {it.id==item.id}) "Edit" else "New"} ${kind.name.lowercase()}")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            if(kind!=LifeKind.WELLNESS) OutlinedTextField(title,{title=it},label={Text("Title")},singleLine=true,modifier=Modifier.fillMaxWidth())
            if(kind!=LifeKind.WELLNESS) OutlinedTextField(category,{category=it},
                label={Text(if(kind==LifeKind.BUDGET) "Expense category (blank = all)" else "Category")},singleLine=true,modifier=Modifier.fillMaxWidth())
            if(kind==LifeKind.BUDGET) {
                val cats=m.data.expenses.filter { it.kind=="Expense" }.map { it.category }.distinct().sorted()
                if(cats.isNotEmpty()) Hint("Existing categories: ${cats.joinToString(", ")}")
                Hint("Month: ${date.take(7).monthName()}")
            }
            if(kind==LifeKind.WELLNESS) {
                DateButton(date) { if(it<=m.day) date=it else m.toast("Choose today or an earlier date") }
                Label("ENERGY")
                listOf("Low","Okay","Good","Great").forEach { e ->
                    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.clickable {category=e}) {
                        RadioButton(selected=category==e,onClick={category=e}); Text(e)
                    }
                }
                Hint("Personal log only; no health recommendations.")
            }
            if(kind in listOf(LifeKind.GOAL,LifeKind.WELLNESS)) OutlinedTextField(value,{value=it},singleLine=true,modifier=Modifier.fillMaxWidth(),
                label={Text(if(kind==LifeKind.WELLNESS) "Water (glasses)" else "Progress")},
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            if(kind in listOf(LifeKind.GOAL,LifeKind.WELLNESS,LifeKind.BUDGET)) OutlinedTextField(target,{target=it},singleLine=true,modifier=Modifier.fillMaxWidth(),
                label={Text(when(kind){LifeKind.WELLNESS->"Sleep (minutes)";LifeKind.BUDGET->"Monthly limit (Rs)";else->"Target"})},
                keyboardOptions=KeyboardOptions(keyboardType=if(kind==LifeKind.BUDGET) KeyboardType.Decimal else KeyboardType.Number))
            OutlinedTextField(note,{note=it},label={Text(if(kind==LifeKind.NOTE) "Note" else "Details (optional)")},minLines=2,modifier=Modifier.fillMaxWidth())
            if(error.isNotBlank()) Hint(error,Clay)
        }
    },confirmButton={TextButton(onClick={
        val saved=runCatching {
            val v=if(kind in listOf(LifeKind.GOAL,LifeKind.WELLNESS)) requireNotNull(value.toLongOrNull()) else item.value
            val t=when(kind) {LifeKind.BUDGET->requireNotNull(target.rupeesToPaisa());LifeKind.GOAL,LifeKind.WELLNESS->requireNotNull(target.toLongOrNull());else->item.target}
            val id=if(kind==LifeKind.WELLNESS) {
                // Editing a date cannot overwrite another existing day or move its record.
                require(existing.none { it.date==date && it.id!=item.id })
                item.id
            } else item.id
            item.copy(id=id,title=if(kind==LifeKind.WELLNESS) "Wellness" else title.trim(),category=category.trim(),note=note.trim(),date=date,value=v,target=t).checked()
        }.getOrNull()
        if(saved!=null) onSave(saved) else error="Check the title, amounts and date. A wellness entry can only be saved once per day."
    }) {Text("Save")}},dismissButton={TextButton(onClick=onClose){Text("Cancel")}})
}
