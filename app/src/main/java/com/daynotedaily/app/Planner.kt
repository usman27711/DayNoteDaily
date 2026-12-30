package com.daynotedaily.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import java.math.BigDecimal
import java.time.*

@Composable fun Editor(title: String, busy: Boolean, close: ()->Unit, save: ()->Unit,
                       delete: (()->Unit)?=null, body: @Composable ColumnScope.()->Unit) {
    Dialog(onDismissRequest={if(!busy) close()},properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.widthIn(max=540.dp).fillMaxWidth().padding(16.dp).imePadding(),shape=corners,color=Color.White) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Strong(title,Modifier.weight(1f))
                    IconButton(onClick=close) { Icon(Icons.Outlined.Close,"Cancel") }
                }
                body()
                Primary("Save",Icons.Outlined.Check,!busy,save)
                if(delete!=null) TextButton(onClick=delete,modifier=Modifier.fillMaxWidth()) { Text("Delete",color=Clay) }
            }
        }
    }
}
@Composable fun Field(label: String, value: String, money: Boolean=false, change: (String)->Unit) {
    OutlinedTextField(value,change,Modifier.fillMaxWidth(),singleLine=true,label={Text(label)},
        keyboardOptions=KeyboardOptions(keyboardType=if(money) KeyboardType.Decimal else KeyboardType.Text),
        shape=RoundedCornerShape(14.dp))
}
@Composable fun Choice(options: List<String>, selected: String, choose: (String)->Unit) {
    Row(Modifier.fillMaxWidth().background(Color(0xffe9ede6),RoundedCornerShape(16.dp)).padding(4.dp)) {
        options.forEach { text ->
            val active=text==selected
            Text(text,Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(if(active) Sage else Color.Transparent)
                .clickable { choose(text) }.padding(vertical=11.dp),color=if(active) Color.White else Ink,
                fontSize=14.sp,fontWeight=FontWeight.Medium,textAlign=TextAlign.Center)
        }
    }
}
@Composable fun TaskEditor(m: DayModel, original: TaskItem) {
    val c=LocalContext.current
    var t by remember(original) { mutableStateOf(original) }
    val edit=original.id>0
    Editor(if(edit) "Edit task" else "New task",m.busy,{m.taskForm=null},{
        when {
            t.title.isBlank() -> m.toast("Enter a task name")
            t.title.length>150 || t.category.length>100 || t.details.length>10000 -> m.toast("Title, category or details are too long")
            (t.trigger() ?: Long.MAX_VALUE)<=System.currentTimeMillis() -> m.toast("Choose a future time or switch off the reminder")
            else -> m.saveTask(t.copy(title=t.title.trim(),category=t.category.trim().ifBlank {"General"},details=t.details.trim()))
        }
    }, if(edit) { { m.ask("Delete this task?") { m.deleteTask(t) } } } else null) {
        Field("Task name",t.title) { t=t.copy(title=it) }
        Field("Category",t.category) { t=t.copy(category=it) }
        Label("PRIORITY")
        Choice(taskPriorities,t.priority) { t=t.copy(priority=it) }
        OutlinedTextField(t.details,{t=t.copy(details=it)},Modifier.fillMaxWidth(),label={Text("Details / next action")},minLines=2)
        Label("DUE DATE")
        DateButton(t.due) { t=t.copy(due=it) }
        if(!t.done) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Strong("Remind me",Modifier.weight(1f))
                Switch(t.alarm.isNotEmpty(),{ on -> t=t.copy(alarm=if(on) LocalTime.now().plusHours(1).withSecond(0).withNano(0).toString() else "") })
            }
            if(t.alarm.isNotEmpty()) {
                OutlinedButton(onClick={pickTime(c,t.alarm) { t=t.copy(alarm=it) }},modifier=Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Schedule,null); Spacer(Modifier.width(8.dp)); Text(t.alarm.clock())
                }
                if(!m.allowed) Hint("Turn on notifications in Settings to receive reminders.", Clay)
            }
        }
    }
}
@Composable fun TaskLine(t: TaskItem,m: DayModel) {
    Row(Modifier.fillMaxWidth().clickable { m.taskForm=t },verticalAlignment=Alignment.CenterVertically) {
        Checkbox(t.done,{ m.saveTask(t.copy(done=it)) },colors=CheckboxDefaults.colors(checkedColor=Sage))
        Column(Modifier.weight(1f)) {
            Text(t.title,color=if(t.done) Muted else Ink,fontWeight=FontWeight.Medium,
                textDecoration=if(t.done) TextDecoration.LineThrough else TextDecoration.None)
            val date=if(t.due==m.day) "Today" else t.due.pretty("d MMM yyyy")
            Hint(date+if(t.alarm.isNotBlank()) "  •  "+t.alarm.clock() else "",if(!t.done && t.due<m.day) Clay else Muted)
            Hint("${t.category} · ${t.priority} priority",if(t.priority=="High" && !t.done) Clay else Muted)
            if(t.details.isNotBlank()) Text(t.details,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis,color=Muted)
        }
        IconButton(onClick={m.taskForm=t}) { Icon(Icons.Outlined.Edit,"Edit task",Modifier.size(18.dp),tint=Muted) }
    }
}
@Composable fun TasksScreen(m: DayModel) {
    val tasks=m.data.tasks
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var category by remember { mutableStateOf("All categories") }
    val states=listOf("Overdue","Today","Upcoming","Completed")
    val visible=tasks.filter { it.matches(query) && (filter=="All"||it.state(m.day)==filter) &&
        (category=="All categories"||it.category==category) }
    LazyColumn(contentPadding=margins,verticalArrangement=gap) {
        item { SectionTitle("Task planner","Manage priorities, deadlines and reminders.") }
        item { Panel {
            Strong("${m.data.done} of ${tasks.size} completed")
            if(tasks.isNotEmpty()) LinearProgressIndicator(progress={m.data.done.toFloat()/tasks.size},modifier=Modifier.fillMaxWidth())
            states.forEach { state -> Hint("$state: ${tasks.count {it.state(m.day)==state}}",if(state=="Overdue") Clay else Muted) }
        } }
        item { Primary("Add task",Icons.Outlined.Add) { m.taskForm=TaskItem() } }
        item { SearchField(query,{query=it},"Search tasks") }
        item { FilterRow(listOf("All")+states,filter) { filter=it } }
        if(tasks.map {it.category}.distinct().isNotEmpty()) item {
            FilterRow(listOf("All categories")+tasks.map {it.category}.distinct().sorted(),category) { category=it }
        }
        if(visible.isEmpty()) item { Empty(Icons.Outlined.CheckCircle,if(tasks.isEmpty()) "Plan your next step" else "No matching tasks","Add a task or change the filters.") }
        states.forEach { state ->
            val group=visible.filter {it.state(m.day)==state}.sortedWith(compareByDescending<TaskItem> {taskPriorities.indexOf(it.priority)}.thenBy {it.due})
            if(group.isNotEmpty()) {
                item { Label(state.uppercase()+"  ·  "+group.size) }
                items(group,key={ it.id }) { t -> Panel { TaskLine(t,m) } }
            }
        }
    }
}
@Composable fun ExpenseEditor(m: DayModel, original: Expense) {
    var e by remember(original) { mutableStateOf(original) }
    var amount by remember(original) { mutableStateOf(if(e.amount==0L) "" else BigDecimal.valueOf(e.amount,2).toPlainString()) }
    val edit=e.id>0
    Editor(if(edit) "Edit record" else "New record",m.busy,{m.moneyForm=null},{
        val n=amount.trim().rupeesToPaisa()
        when {
            n==null -> m.toast("Enter a positive amount, e.g. 150.50")
            e.title.isBlank() -> m.toast("Add a description")
            else -> m.saveExpense(e.copy(title=e.title.trim(),amount=n,category=e.category.trim().ifEmpty { "General" }))
        }
    }, if(edit) { { m.ask("Delete this money record?") { m.deleteExpense(e) } } } else null) {
        Choice(listOf("Expense","Income"),e.kind) { e=e.copy(kind=it) }
        Field("Amount (Rs)",amount,true) { amount=it }
        Field("Description",e.title) { e=e.copy(title=it) }
        Field("Category",e.category) { e=e.copy(category=it) }
        DateButton(e.date) { e=e.copy(date=it) }
    }
}
@Composable fun MonthNav(month: String, yearly: Boolean=false, change: (String)->Unit) {
    val period=YearMonth.parse(month)
    val increment=if(yearly) 12L else 1L
    Row(Modifier.fillMaxWidth().background(Color.White,corners),verticalAlignment=Alignment.CenterVertically) {
        IconButton(onClick={change(period.minusMonths(increment).toString())},enabled=period.year>1) {
            Icon(Icons.Outlined.ChevronLeft,"Previous",tint=Sage)
        }
        Text(if(yearly) month.take(4) else month.monthName(),Modifier.weight(1f),textAlign=TextAlign.Center,color=Ink,fontWeight=FontWeight.SemiBold)
        IconButton(onClick={change(period.plusMonths(increment).toString())},enabled=period.year<9999) {
            Icon(Icons.Outlined.ChevronRight,"Next",tint=Sage)
        }
    }
}
@Composable fun Totals(data: Records) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf("Income" to data.income,"Expenses" to data.spent).forEachIndexed { i,(label,sum) ->
            Column(Modifier.weight(1f)) {
                Hint(label)
                Strong(sum.rs(),color=if(i==0) Sage else Clay)
            }
        }
    }
    val total=data.income+data.spent
    Row(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Mint)) {
        if(total>0) {
            if(data.income>0) Box(Modifier.fillMaxHeight().weight(data.income.toFloat()/total).background(Sage))
            if(data.spent>0) Box(Modifier.fillMaxHeight().weight(data.spent.toFloat()/total).background(Clay))
        }
    }
}
@Composable fun MoneyLine(e: Expense,m: DayModel) {
    Row(Modifier.fillMaxWidth().clickable { m.moneyForm=e }.padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Strong(e.title); Hint(e.category+"  •  "+e.date.pretty("d MMM"))
        }
        val income=e.kind=="Income"
        Text((if(income) "+ " else "− ")+e.amount.rs(),color=if(income) Sage else Clay,fontWeight=FontWeight.SemiBold,
            fontSize=14.sp,modifier=Modifier.widthIn(max=150.dp),textAlign=TextAlign.End)
    }
}
@Composable fun ExpensesScreen(m: DayModel) {
    val data=remember(m.data,m.month) { m.data.period(m.month) }
    var query by remember {mutableStateOf("")}
    var kind by remember {mutableStateOf("All")}
    var cat by remember(m.month) {mutableStateOf("All categories")}
    val visible=data.expenses.filter {it.matches(query) && (kind=="All"||it.kind==kind) && (cat=="All categories"||it.category==cat)}
    LazyColumn(contentPadding=margins,verticalArrangement=gap) {
        item { SectionTitle("Money manager","Income, expenses and budgets in PKR") }
        item { MonthNav(m.month) {m.month=it} }
        item { Panel {
            Label("MONTHLY BALANCE")
            Text((data.income-data.spent).rs(),fontSize=26.sp,fontWeight=FontWeight.Bold,color=Ink)
            Totals(data)
            Hint("${data.expenses.size} transactions · Average expense ${data.average.rs()}")
            Primary("Manage budgets",Icons.Outlined.AccountBalanceWallet) {m.navigate(Page.Budgets)}
        } }
        if(data.spent>0) item { Panel {
            Label("EXPENSE BREAKDOWN",Sage)
            data.expenses.categoryTotals().forEach { (name,sum) ->
                Row { Strong(name,Modifier.weight(1f));Strong(sum.rs()) }
                LinearProgressIndicator(progress={sum.toFloat()/data.spent},modifier=Modifier.fillMaxWidth())
            }
        } }
        item { Primary("Add record",Icons.Outlined.Add) { m.moneyForm=Expense(date=if(m.month==m.day.take(7)) m.day else m.month+"-01") } }
        item { SearchField(query,{query=it},"Search transactions") }
        item { FilterRow(listOf("All","Income","Expense"),kind){kind=it} }
        item { FilterRow(listOf("All categories")+data.expenses.map {it.category}.distinct().sorted(),cat){cat=it} }
        if(visible.isEmpty()) item { Empty(Icons.Outlined.Payments,"No matching records","Add an income or expense or change filters.") }
        else item { Hint("${visible.size} matching transactions · Net ${(visible.filter{it.kind=="Income"}.sumOf{it.amount}-visible.filter{it.kind=="Expense"}.sumOf{it.amount}).rs()}") }
        visible.groupBy {it.date}.toSortedMap(compareByDescending {it}).forEach { (date,records) ->
            item { Label(date.pretty().uppercase()) }
            items(records,key={it.id}) { e -> Panel { MoneyLine(e,m) } }
        }
    }
}
