package com.daynotedaily.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import java.time.*
import java.util.concurrent.Executors

const val DAILY = "com.daynotedaily.app.DAILY"
const val TASK = "com.daynotedaily.app.TASK"
private const val CHANNEL = "daynote_daily"
val Context.preferences get() = getSharedPreferences("daynote", Context.MODE_PRIVATE)
val Context.dailyTime get() = preferences.getString("daily","20:00").orEmpty()
val Context.canNotify get() = (Build.VERSION.SDK_INT<33 ||
    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) &&
    getSystemService(NotificationManager::class.java)!!.areNotificationsEnabled() &&
    getSystemService(NotificationManager::class.java)!!.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
fun Context.createNotificationChannel() {
    val channel = NotificationChannel(CHANNEL,"Journal and tasks",NotificationManager.IMPORTANCE_DEFAULT)
    getSystemService(NotificationManager::class.java)!!.createNotificationChannel(channel)
}
fun TaskItem.trigger(): Long? = if (done || alarm.isBlank()) null else
    LocalDate.parse(due).atTime(LocalTime.parse(alarm)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

object Reminders {
    private fun update(c: Context, action: String, id: Long, time: Long?) {
        val am = c.getSystemService(AlarmManager::class.java)!!
        val intent = Intent(c,ReminderReceiver::class.java).setAction(action)
            .setData(android.net.Uri.parse("daynote://alarm/$id")).putExtra("id",id)
        val pi = PendingIntent.getBroadcast(c,0,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (time == null || time <= System.currentTimeMillis()) am.cancel(pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,pi)
    }
    fun daily(c: Context) {
        val time = c.dailyTime
        val whenDue = if (time.isBlank()) null else {
            val now = ZonedDateTime.now()
            val target = now.toLocalDate().atTime(LocalTime.parse(time)).atZone(now.zone)
            (if (target.isAfter(now)) target else target.plusDays(1)).toInstant().toEpochMilli()
        }
        update(c,DAILY,0,whenDue)
    }
    fun task(c: Context, t: TaskItem) = update(c,TASK,t.id,t.trigger())
    fun reschedule(c: Context) {
        daily(c)
        DayNoteDb.get(c).tasks().filter { it.trigger()!=null }.forEach { task(c,it) }
    }
    fun notify(c: Context, action: String, id: Long, message: String) {
        if (!c.canNotify) return
        val intent = Intent(c, MainActivity::class.java).setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(c,0,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(c,CHANNEL)
            .setSmallIcon(R.drawable.reminder).setContentTitle(if(action==DAILY) "DayNote Daily" else "Task reminder")
            .setContentText(message).setStyle(Notification.BigTextStyle().bigText(message))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(pi).setAutoCancel(true).build()
        c.getSystemService(NotificationManager::class.java)!!.notify("daynote-$id",1001,notification)
    }
}
class ReminderReceiver: BroadcastReceiver() {
    companion object { private val executor = Executors.newSingleThreadExecutor() }
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.applicationContext
        val pending = goAsync()
        executor.execute {
            try {
                c.createNotificationChannel()
                when(intent.action) {
                    DAILY -> {
                        Reminders.daily(c)
                        if(c.dailyTime.isNotEmpty()) Reminders.notify(c,DAILY,0,"Usman, aaj ka din record kar lo!")
                    }
                    TASK -> {
                        val id = intent.getLongExtra("id",-1)
                        DayNoteDb.get(c).tasks().firstOrNull { it.id==id }?.let { t ->
                            val whenDue = t.trigger()
                            if(whenDue!=null && whenDue <= System.currentTimeMillis()+1000)
                                Reminders.notify(c,TASK,id,if(c.preferences.contains("pin")) "Open DayNote to view this task" else t.title)
                        }
                    }
                    else -> Reminders.reschedule(c)
                }
            } finally { pending.finish() }
        }
    }
}
