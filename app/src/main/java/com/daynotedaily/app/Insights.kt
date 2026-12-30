package com.daynotedaily.app

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.TextStyle
import java.util.Locale

fun previousPeriod(period:String)=if(period.length==4) Year.parse(period).minusYears(1).toString()
    else YearMonth.parse(period).minusMonths(1).toString()
val Records.streak:Int get() {
    var best=0;var count=0;var prev:LocalDate?=null
    for(day in journals.map{LocalDate.parse(it.date)}.distinct().sorted()) {
        count=if(prev?.plusDays(1)==day) count+1 else 1
        best=maxOf(best,count);prev=day
    }
    return best
}
val Records.completion:String get()=if(tasks.isEmpty()) "No tasks" else "${100L*done/tasks.size}% complete"
val Records.average:Long get()=spent/expenses.count{it.kind=="Expense"}.coerceAtLeast(1)
val Records.savings:String get()=if(income==0L) "No income" else String.format(Locale.US,"%.1f%%",100.0*(income-spent)/income)
fun Records.spendChange(previous:Records):String {
    val delta=spent-previous.spent
    return when {
        previous.spent==0L -> "No earlier expenses"
        delta==0L -> "No change"
        delta>0 -> delta.rs()+" more"
        else -> (-delta).rs()+" less"
    }
}
fun Records.buckets(key:String):List<Pair<String,Long>> {
    val year=key.length==4
    val count=if(year) 12 else (YearMonth.parse(key).lengthOfMonth()+6)/7
    val totals=LongArray(count)
    expenses.filter { it.kind=="Expense" && it.date.startsWith(key) }.forEach {
        val d=LocalDate.parse(it.date)
        totals[if(year) d.monthValue-1 else (d.dayOfMonth-1)/7]+=it.amount
    }
    return totals.mapIndexed { i,v ->
        (if(year) Month.of(i+1).getDisplayName(TextStyle.SHORT,Locale.ENGLISH) else
            "${1+7*i}–${minOf((i+1)*7,YearMonth.parse(key).lengthOfMonth())}") to v
    }
}

@Composable fun Insights(all:Records,period:Records,key:String) {
    val files=LocalFiles.current
    val earlier=all.period(previousPeriod(key))
    val bars=period.buckets(key)
    val max=bars.maxOf {it.second}.coerceAtLeast(1)
    Panel {
        Label("DAYNOTE PRO   /   INSIGHTS",Sage)
        Strong("Spending trend")
        bars.forEach { (label,amount) ->
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                Text(label,Modifier.width(46.dp),fontSize=13.sp,color=Muted)
                Box(Modifier.weight(1f).height(9.dp).clip(CircleShape).background(Mint)) {
                    Box(Modifier.fillMaxWidth(amount.toFloat()/max).fillMaxHeight().background(Sage,CircleShape))
                }
                Text(amount.rs(),fontSize=12.sp,color=Ink)
            }
        }
        HorizontalDivider()
        val rows=listOf("vs "+previousPeriod(key) to period.spendChange(earlier),
            "Average expense" to period.average.rs(),"Savings rate" to period.savings,
            "Best journal streak" to "${period.streak} days","Tasks due" to period.completion)
        rows.forEach { (title,value) ->
            Row { Text(title,Modifier.weight(1f),fontSize=13.sp,color=Muted)
                Text(value,fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=Ink) }
        }
        Primary("Save PDF report",Icons.Outlined.PictureAsPdf) { files.report(key) }
        Hint("Includes financial details and activity counts. Journal text and photos stay private. The PDF has no password.")
    }
}

fun Context.writeReport(uri:Uri,all:Records,key:String) {
    val data=all.period(key)
    val period=if(key.length==4) key else key.monthName()
    val forest=0xff165849.toInt()
    val ink=0xff20372e.toInt()
    val subtle=0xff536c61.toInt()
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val doc=PdfDocument()
    var number=0
    fun page()=doc.startPage(PdfDocument.PageInfo.Builder(595,842,++number).create())
    var sheet=page()
    fun line(s:String,x:Int,y:Int,size:Int=11,bold:Boolean=false,col:Int=ink,right:Boolean=false,limit:Int=500) {
        paint.textSize=size.toFloat()
        paint.typeface=if(bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.color=col;paint.textAlign=if(right) Paint.Align.RIGHT else Paint.Align.LEFT
        val clean=s.replace('\n',' ').replace('\r',' ')
        val n=paint.breakText(clean,true,limit.toFloat(),null)
        sheet.canvas.drawText(if(n<clean.length) clean.take(n)+"…" else clean,x.toFloat(),y.toFloat(),paint)
    }
    fun heading() {
        paint.color=forest
        sheet.canvas.drawRect(0f,0f,595f,96f,paint)
        line("DAYNOTE DAILY     /     PRO",36,34,11,true,-1)
        line(period,36,72,25,true,-1)
        line("Personal report",558,70,12,false,-1,true)
        line("Private     •     Generated "+today(),36,817,9,false,subtle)
        line("Page "+number,558,817,9,false,subtle,true)
    }
    heading()
    var y=132
    fun section(title:String) { line(title,36,y,15,true,forest);y+=24 }
    fun pair(title:String,value:String) {
        line(title,36,y,11,false,subtle,limit=290)
        line(value,558,y,11,true,ink,true,205);y+=21
    }
    fun next() { doc.finishPage(sheet);sheet=page();heading();y=132 }
    try {
        section("Money summary  /  PKR")
        pair("Income",data.income.rs());pair("Expenses",data.spent.rs());pair("Balance",(data.income-data.spent).rs())
        pair("Average expense",data.average.rs());pair("Savings rate",data.savings)
        pair("Spending vs "+previousPeriod(key),data.spendChange(all.period(previousPeriod(key))))
        y+=12;section("Activity")
        pair("Journal entries",data.journals.size.toString());pair("Photos",data.photos.size.toString())
        pair("Longest journal streak","${data.streak} days");pair("Tasks completed","${data.done} of ${data.tasks.size}")
        y+=12;section(if(key.length==4) "Expenses by month" else "Expenses by day range")
        val bars=data.buckets(key)
        val max=bars.maxOf { it.second }.coerceAtLeast(1)
        for((label,sum) in bars) {
            paint.color=0xffd1ebdf.toInt()
            sheet.canvas.drawRect(115f,y-10f,115f+250*sum.toFloat()/max,y.toFloat(),paint)
            pair(label,sum.rs())
        }
        if(key.length==7) {
            val report=all.lifeOverview(key,today())
            next();section("Life manager / monthly activity")
            pair("Habit check-ins","${report.habitChecks} / ${report.habitOpportunities}")
            pair("Wellness days",report.wellnessDays.toString())
            pair("Notes created",report.notesCreated.toString())
            pair("Budgets exceeded","${report.exceeded} / ${report.budgets}")
            y+=12;section("Current snapshot (not historical)")
            pair("Goals achieved","${report.goalsDone} / ${report.goals}")
            pair("Checklist items done","${report.checklistDone} / ${report.checklist}")
        }
        if(data.expenses.isNotEmpty()) {
            fun table() {
                next();section("Money records")
                line("Date",36,y,10,true);line("Description",123,y,10,true);line("Category",314,y,10,true)
                line("Amount (Rs)",558,y,10,true,ink,true);y+=24
            }
            table()
            for(e in data.expenses) {
                if(y>782) table()
                line(e.date,36,y,10,false,subtle);line(e.title,123,y,10,limit=175)
                line(e.category,314,y,10,false,subtle,limit=100)
                val income=e.kind=="Income"
                line((if(income) "+ " else "− ")+e.amount.rs().removePrefix("Rs "),558,y,10,true,
                    if(income) forest else 0xffa84431.toInt(),true)
                y+=22
            }
        }
        doc.finishPage(sheet)
        requireNotNull(contentResolver.openOutputStream(uri,"wt")).use {doc.writeTo(it)}
    } finally {doc.close()}
}
