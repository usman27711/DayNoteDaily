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
            (t.trigger() ?: Long.MAX_VALUE)<=System.currentTimeMillis() -> m.toast("Choose a future time or switch off the reminder")
            else -> m.saveTask(t.copy(title=t.title.trim()))
        }
    }, if(edit) { { m.ask("Delete this task?") { m.deleteTask(t) } } } else null) {
        Field("Task name",t.title) { t=t.copy(title=it) }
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
        }
        IconButton(onClick={m.taskForm=t}) { Icon(Icons.Outlined.Edit,"Edit task",Modifier.size(18.dp),tint=Muted) }
    }
}
@Composable fun TasksScreen(m: DayModel) {
    val tasks=m.data.tasks
    LazyColumn(contentPadding=margins,verticalArrangement=gap) {
        item { SectionTitle("My tasks","${m.data.done} of ${tasks.size} completed") }
        item { Primary("Add task",Icons.Outlined.Add) { m.taskForm=TaskItem() } }
        if(tasks.isEmpty()) item { Empty(Icons.Outlined.CheckCircle,"Plan your next step","Add a task with a due date and an optional reminder.") }
        listOf(false,true).forEach { done ->
            val group=tasks.filter { it.done==done }
            if(group.isNotEmpty()) {
                item { Label(if(done) "COMPLETED" else "TO DO") }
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
    LazyColumn(contentPadding=margins,verticalArrangement=gap) {
        item { SectionTitle("Money","Income and expenses in PKR") }
        item { MonthNav(m.month) {m.month=it} }
        item {
            Panel {
                Label("MONTHLY BALANCE")
                Text((data.income-data.spent).rs(),fontSize=26.sp,fontWeight=FontWeight.Bold,color=Ink)
                Totals(data)
            }
        }
        item {
            Primary("Add record",Icons.Outlined.Add) {
                m.moneyForm=Expense(date=if(m.month==m.day.take(7)) m.day else m.month+"-01")
            }
        }
        if(data.expenses.isEmpty()) item { Empty(Icons.Outlined.Payments,"No records this month","Add income or expenses to see your balance.") }
        else item { Label("RECORDS   •   TAP TO EDIT") }
        items(data.expenses,key={it.id}) { e -> Panel { MoneyLine(e,m) } }
    }
}
