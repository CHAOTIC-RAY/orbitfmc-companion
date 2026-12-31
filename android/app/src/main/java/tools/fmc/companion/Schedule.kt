package tools.fmc.companion

import android.app.*
import android.content.*
import android.os.Build
import java.time.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal fun withinWindow(now:Int,start:Int,end:Int)=if(start>end)now>=start || now<end else now in start until end
private fun Context.plan()=getSharedPreferences("schedule8",0)
internal fun quiet(c:Context):Boolean {
    val p=c.plan()
    return p.getBoolean("quiet",false) && withinWindow(LocalTime.now().toSecondOfDay()/60,p.getInt("from",1380),p.getInt("to",420))
}
private fun hm(n:Int)=LocalTime.of(n/60,n%60).toString()
private fun schedule(c:Context){
    val p=c.plan()
    val key=PendingIntent.getBroadcast(c,12,Intent(c,OrbitReminder::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val alarm=c.getSystemService(AlarmManager::class.java)
    if(!p.getBoolean("enabled",false)){alarm.cancel(key);return}
    val now=ZonedDateTime.now()
    val at=now.with(LocalTime.parse(hm(p.getInt("time",540))))
    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,(if(at>now)at else at.plusDays(1)).toInstant().toEpochMilli(),key)
}
class OrbitReminder:BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){
        val p=c.plan()
        if(!p.getBoolean("enabled",false))return
        if(i.action==null)runCatching{
            val n=c.getSystemService(NotificationManager::class.java)
            n.createNotificationChannel(NotificationChannel("daily","Reminders",NotificationManager.IMPORTANCE_HIGH))
            n.notify(121,Notification.Builder(c,"daily").setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Orbit reminder").setContentText(p.getString("text","Reminder")).setAutoCancel(true).build())
        }
        runCatching{schedule(c)}
    }
}
@Composable internal fun SchedulePanel(){
    val c=LocalContext.current
    val p=c.plan()
    var message by remember{mutableStateOf(p.getString("text","")?:"")}
    var daily by remember{mutableStateOf(p.getBoolean("enabled",false))}
    var mute by remember{mutableStateOf(p.getBoolean("quiet",false))}
    var time by remember{mutableIntStateOf(p.getInt("time",540))}
    var from by remember{mutableIntStateOf(p.getInt("from",1380))}
    var to by remember{mutableIntStateOf(p.getInt("to",420))}
    var edit by remember{mutableStateOf(false)}
    var note by remember{mutableStateOf("")}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){if(!it)note="Allow notifications for reminders"}
    fun pick(n:Int,change:(Int)->Unit){TimePickerDialog(c,{_,h,m->change(60*h+m)},n/60,n%60,true).show()}
    Tile("Reminders & quiet hours",listOfNotNull(if(daily)"Daily · "+hm(time) else null,if(mute)"Quiet · "+hm(from)+" – "+hm(to) else null,note.ifBlank{null}).joinToString("\n"),Modifier.fillMaxWidth(),{edit=!edit}){
        if(!edit)TextButton({edit=true}){Text("Edit schedule")}
        else{
            Row{TextButton({pick(time){time=it}},Modifier.weight(1f)){Text("Daily at "+hm(time))};Switch(daily,{daily=it})}
            OutlinedTextField(message,{message=it.take(100)},label={Text("Reminder")},singleLine=true)
            Text("Android may delay reminders. Allow Studio notifications in Nothing X to mirror them.",color=muted)
            Row{Text("Quiet hours",Modifier.weight(1f).padding(top=12.dp));Switch(mute,{mute=it})}
            Row{TextButton({pick(from){from=it}}){Text("From "+hm(from))};TextButton({pick(to){to=it}}){Text("Until "+hm(to))}}
            Text("Pauses automatic weather updates and Ride auto-open. Watch sleep settings stay unchanged.",color=muted)
            Button({
                p.edit().putString("text",message).putBoolean("enabled",daily).putInt("time",time)
                    .putBoolean("quiet",mute).putInt("from",from).putInt("to",to).apply()
                note=runCatching{schedule(c);"Saved"}.getOrDefault("Check phone alarm settings")
                if(daily && Build.VERSION.SDK_INT>=33)permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                edit=false
            },enabled=(!daily || message.isNotBlank()) && (!mute || from!=to)){Text("Save")}
        }
    }
}
