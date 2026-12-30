package com.daynotedaily.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.TextStyle
import java.util.Locale

val corners = RoundedCornerShape(21.dp)
val gap = Arrangement.spacedBy(14.dp)
val margins = PaddingValues(start=17.dp,top=10.dp,end=17.dp,bottom=32.dp)
fun pickDate(c: Context, day: String, select: (String)->Unit) {
    val d=LocalDate.parse(day)
    DatePickerDialog(c,{ _,y,m,n -> select(LocalDate.of(y,m+1,n).toString()) },
        d.year,d.monthValue-1,d.dayOfMonth).show()
}
fun pickTime(c: Context, time: String, select: (String)->Unit) {
    val t=LocalTime.parse(time)
    TimePickerDialog(c,{ _,h,m -> select(LocalTime.of(h,m).toString()) },t.hour,t.minute,false).show()
}
@Composable fun SectionTitle(title: String, subtitle: String="") {
    Column {
        Text(title,fontFamily=FontFamily.Serif,fontSize=27.sp,lineHeight=33.sp,color=Ink,fontWeight=FontWeight.Bold)
        if(subtitle.isNotEmpty()) Text(subtitle,color=Muted,fontSize=14.sp,lineHeight=21.sp)
    }
}
@Composable fun Panel(modifier: Modifier=Modifier, content: @Composable ColumnScope.()->Unit) {
    Column(modifier.fillMaxWidth().background(Color.White,corners).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
}
@Composable fun Label(text: String,color: Color=Muted) {
    Text(text,color=color,fontWeight=FontWeight.SemiBold,letterSpacing=1.sp,fontSize=11.sp,lineHeight=15.sp)
}
@Composable fun Hint(text: String, color: Color=Muted) {
    Text(text,color=color,fontSize=13.sp,lineHeight=19.sp)
}
@Composable fun Strong(text: String,modifier: Modifier=Modifier,color: Color=Ink) {
    Text(text,modifier,color=color,fontSize=16.sp,lineHeight=22.sp,fontWeight=FontWeight.SemiBold)
}
@Composable fun Primary(text: String, icon: ImageVector, enabled: Boolean=true, click: ()->Unit) {
    Button(onClick=click,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(15.dp)) {
        Icon(icon,null,Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)); Text(text)
    }
}
@Composable fun Empty(icon: ImageVector, title: String, hint: String) {
    Panel {
        Icon(icon,null,Modifier.size(29.dp),tint=Sage)
        Strong(title); Hint(hint)
    }
}
@Composable fun ActionTile(text: String, icon: ImageVector, modifier: Modifier, action: ()->Unit) {
    Row(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick=action)
        .heightIn(min=56.dp).padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
        Icon(icon,null,Modifier.size(21.dp),tint=Sage)
        Spacer(Modifier.width(8.dp))
        Text(text,fontWeight=FontWeight.SemiBold,fontSize=14.sp,color=Ink)
    }
}
@Composable fun DateButton(date: String, select: (String)->Unit) {
    val c=LocalContext.current
    OutlinedButton(onClick={pickDate(c,date,select)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(14.dp)) {
        Icon(Icons.Outlined.CalendarMonth,null,Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
        Text(date.pretty())
    }
}
@Composable fun Landscape(modifier: Modifier) {
    Canvas(modifier) {
        val w=size.width; val h=size.height
        drawRect(Brush.linearGradient(listOf(Sage,Sage.copy(alpha=.9f),Mint),Offset.Zero,Offset(w,h*0.55f)))
        drawCircle(Color(0x20ffe3a4),w*0.2f, Offset(w*.81f,h*.35f))
        drawCircle(Color(0x26ffe3a4),w*0.155f, Offset(w*.81f,h*.35f))
        drawCircle(Color(0xffffd68f),w*.112f,Offset(w*.81f,h*.35f))
        fun hill(start: Float, ctrl: Float, crest: Float, end: Float, tint: Long) {
            val p=Path().apply {
                moveTo(0f,start*h); cubicTo(.5f*w,ctrl*h,.73f*w,crest*h,w,end*h)
                lineTo(w,h); lineTo(0f,h);close()
            }
            drawPath(p,Color(tint))
        }
        hill(.75f,1.1f,.32f,.44f,0xff80ad8a)
        hill(.60f,.12f,.98f,.56f,0xff51886c)
        hill(.56f,1.14f,.54f,.57f,0xff326c58)
        hill(.89f,.49f,1.18f,.68f,0xff1d5348)
        for((x,base,scale) in listOf(Triple(.90f,.89f,.26f),Triple(.96f,.81f,.33f),Triple(.81f,.94f,.2f),Triple(.75f,.96f,.12f))) {
            repeat(3) { n ->
                val top = h*(base-scale+n*.22f*scale)
                val half = scale*h*(.16f+.045f*n)
                drawPath(Path().apply {
                    moveTo(x*w,top); lineTo(x*w-half,top+.53f*scale*h)
                    lineTo(x*w+half,top+.53f*scale*h); close()
                },Color(0xff123f38))
            }
        }
        hill(.88f,1.15f,1f,.76f,0xff103e37)
        drawRect(Brush.horizontalGradient(0f to Sage,.46f to Sage,.78f to Color.Transparent))
        for ((x,y) in listOf(.63f to .21f,.68f to .14f,.70f to .28f)) {
            drawPath(Path().apply {
                moveTo(x*w,y*h)
                relativeQuadraticTo(w*.012f,-h*.012f,w*.024f,h*.014f)
                relativeQuadraticTo(w*.007f,-h*.028f,w*.022f,-h*.03f)
            },Color(0xff154137),style=androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx(),cap=StrokeCap.Round))
        }
    }
}
@Composable fun Dashboard(m: DayModel) {
    val now=LocalDate.parse(m.day)
    val note=m.data.journals.find { it.date==m.day }
    val pending=m.data.tasks.filter { !it.done }
    val money=m.data.period(m.day.take(7))
    val greeting=when(LocalTime.now().hour) { in 5..11->"Good morning"; in 12..16->"Good afternoon"; else->"Good evening" }
    LazyColumn(contentPadding=margins,verticalArrangement=gap) {
        item {
            Column {
                Label(m.day.pretty("EEEE, d MMMM").uppercase(Locale.ENGLISH),Sage)
                Spacer(Modifier.height(4.dp))
                SectionTitle("$greeting, Usman")
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                val first=now.minusDays((now.dayOfWeek.value-1).toLong())
                repeat(7) { i ->
                    val date=first.plusDays(i.toLong())
                    val chosen=date==now
                    val color=if(chosen) Color.White else Ink
                    Column(Modifier.weight(1f).padding(horizontal=2.dp).clip(RoundedCornerShape(15.dp))
                        .background(if(chosen) Sage else Color.Transparent)
                        .clickable { m.navigate(Page.History,date.toString()) }.padding(vertical=7.dp),
                        horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT,Locale.ENGLISH),color=if(chosen) color else Muted,fontSize=11.sp)
                        Text(date.dayOfMonth.toString(),fontWeight=FontWeight.Bold,fontSize=16.sp,color=color)
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.size(5.dp).background(if(m.data.journals.any { it.date==date.toString() })
                            (if(chosen) Sand else Sage) else Color.Transparent,CircleShape))
                    }
                }
            }
        }
        item {
            Box(Modifier.fillMaxWidth().clip(corners).clickable { m.navigate(Page.Journal) }) {
                Landscape(Modifier.matchParentSize())
                Column(Modifier.padding(19.dp).fillMaxWidth(.71f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Label("TODAY’S JOURNAL",Mint)
                    Text(if(note==null) "Aaj ka din\nkaisa raha?" else "Entry saved",color=Color.White,fontFamily=FontFamily.Serif,
                        fontSize=25.sp,lineHeight=29.sp,fontWeight=FontWeight.Bold)
                    if(note!=null) Text(note.preview,color=Cream,maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=14.sp)
                    Row(Modifier.background(Sand,CircleShape).padding(horizontal=15.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Edit,null,Modifier.size(16.dp),tint=Ink); Spacer(Modifier.width(7.dp))
                        Text(if(note==null) "Write entry" else "View & edit",color=Ink,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                ActionTile("Add task",Icons.Outlined.AddTask,Modifier.weight(1f)) { m.taskForm=TaskItem() }
                ActionTile("Add record",Icons.Outlined.Payments,Modifier.weight(1f)) { m.moneyForm=Expense() }
            }
        }
        item {
            LifeDashboard(m)
        }
        item {
            Panel {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Strong("Tasks",Modifier.weight(1f))
                    TextButton(onClick={m.navigate(Page.Tasks)},contentPadding=PaddingValues(0.dp)) { Text("See all  ›") }
                }
                if(pending.isEmpty()) Hint(if(m.data.tasks.isEmpty()) "No tasks yet. Add one to plan your day." else "All tasks complete.")
                pending.take(3).forEach { t -> TaskLine(t,m) }
            }
        }
        item {
            Panel(Modifier.clip(corners).clickable { m.navigate(Page.Money) }) {
                Label(m.day.pretty("MMMM").uppercase(Locale.ENGLISH)+"  •  BALANCE",Sage)
                Text((money.income-money.spent).rs(),fontWeight=FontWeight.Bold,fontSize=25.sp,color=Ink)
                Totals(money)
            }
        }
        item {
            ActionTile("Smart Monthly Life Report",Icons.Outlined.Insights,Modifier.fillMaxWidth()) { m.navigate(Page.History) }
        }
        item {
            Row(Modifier.fillMaxWidth().clip(corners).clickable { m.navigate(Page.Settings) }.padding(12.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Outlined.Notifications,null,tint=Sage)
                Spacer(Modifier.width(10.dp))
                Hint(when { !m.allowed->"Notifications off • Open settings"; m.time.isEmpty()->"Set a daily reminder"; else->"Daily reminder at ${m.time.clock()}" })
            }
        }
    }
}
