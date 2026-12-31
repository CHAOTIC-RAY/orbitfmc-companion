package tools.fmc.companion

import android.content.*
import android.media.AudioManager
import android.media.session.*
import android.provider.Settings
import android.provider.AlarmClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import tools.fmc.companion.wire.le32
import kotlinx.coroutines.delay
import java.time.*

internal fun sessionRank(pkg:String, playing:Boolean) =
    (if(playing) 2 else 0) + (if(pkg=="com.spotify.music") 1 else 0)

internal fun orbitSession(c:Context):MediaController? = runCatching {
    c.getSystemService(MediaSessionManager::class.java)
        .getActiveSessions(ComponentName(c,NotificationWatcher::class.java))
        .maxByOrNull { sessionRank(it.packageName,it.playbackState?.state==PlaybackState.STATE_PLAYING) }
}.getOrNull()

internal data class Snapshot(val steps:Long,val goal:Long,val bpm:Int,val battery:Int)
internal fun decodeSnapshot(m:ByteArray):Snapshot? {
    if(m.size!=17 || !m.copyOfRange(0,3).contentEquals("O1H".toByteArray())) return null
    val b=m[16].toInt() and 255
    if(b in 101..254) return null
    return Snapshot(m.le32(7),m.le32(11),m[15].toInt() and 255,if(b==255)-1 else b)
}
private fun Context.device()=getSharedPreferences("orbit-device",0)
private fun Context.readings(id:String)=getSharedPreferences("orbit-readings-$id",0)
internal fun orbitPacket(c:Context,watchId:String,owner:String,m:ByteArray):ByteArray? {
    if(owner=="orbit-player" && m.size==4 && m[2].toInt()==86 &&
        Grants(c).of(owner)["media"]==true && osAllows(c,"media")) {
        val dir=when(m[3].toInt()){5->AudioManager.ADJUST_RAISE;6->AudioManager.ADJUST_LOWER;else->return null}
        runCatching { c.getSystemService(AudioManager::class.java).adjustStreamVolume(AudioManager.STREAM_MUSIC,dir,0) }
    }
    if(owner!="orbit-health")return null
    val r=decodeSnapshot(m) ?: return null
    val saved=c.device().getBoolean("health-$watchId",false) && c.readings(watchId).edit()
        .putLong("time",System.currentTimeMillis()).putLong("steps",r.steps).putLong("goal",r.goal)
        .putInt("bpm",r.bpm).putInt("battery",r.battery).commit()
    return "O1A".toByteArray()+m.copyOfRange(3,7)+byteArrayOf(if(saved)1 else 0)
}
internal val panel=Color(0xff1d1d1e)
internal val muted=Color(0xffb5b5b9)
internal val red=Color(0xffff393e)
@Composable internal fun Tick():Long {
    var t by remember{mutableLongStateOf(System.currentTimeMillis())}
    LaunchedEffect(Unit){while(true){delay(2000);t=System.currentTimeMillis()}}
    return t
}
@Composable fun OrbitHeader(health:Boolean,select:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().background(Color.Black).padding(16.dp,14.dp),horizontalArrangement=Arrangement.spacedBy(20.dp)){
        listOf("My devices","Health").forEachIndexed{i,s->
            Text(s,Modifier.clickable{select(i==1)},color=if(health==(i==1))Color.White else muted,fontFamily=FontFamily.Serif,fontSize=23.sp)
        }
    }
}
@Composable internal fun Tile(label:String,detail:String,mod:Modifier=Modifier,click:(()->Unit)?=null,body:@Composable ColumnScope.()->Unit={}){
    Column(mod.background(panel,RoundedCornerShape(24.dp)).then(if(click!=null)Modifier.clickable(onClick=click) else Modifier).padding(17.dp)){
        Text(label,color=Color.White,fontSize=17.sp)
        if(detail.isNotEmpty())Text(detail,color=muted,fontSize=14.sp)
        body()
    }
}
internal fun Context.openOrbit(i:Intent){
    runCatching{startActivity(i)}.onFailure{android.widget.Toast.makeText(this,"No compatible app found",0).show()}
}
@Composable private fun Dial(t:Long){
    val time=Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())
    Canvas(Modifier.size(175.dp,223.dp)){
        val r=size.width*.46f
        val metal=Brush.linearGradient(listOf(Color.DarkGray,Color.LightGray,Color.White,Color.Gray,Color.DarkGray))
        drawRoundRect(metal,Offset(center.x-r*.61f,0f),Size(r*1.22f,size.height),CornerRadius(18f))
        drawCircle(metal,r)
        drawCircle(Color.Black,r*.86f)
        fun point(i:Float,d:Float):Offset {
            val a=i*Math.PI/30
            return center+Offset(kotlin.math.sin(a).toFloat(),-kotlin.math.cos(a).toFloat())*(r*d)
        }
        for(i in 0..59) drawLine(if(i%5==0)Color.White else Color.Gray,point(i.toFloat(),.79f),point(i.toFloat(),if(i%5==0).7f else .76f),r*.012f)
        drawLine(Color.White,center,point(time.hour*5+time.minute/12f,.44f),r*.07f,StrokeCap.Round)
        drawLine(Color.White,center,point(time.minute.toFloat(),.66f),r*.047f,StrokeCap.Round)
        drawLine(red,center,point(time.second.toFloat(),.74f),r*.018f)
        drawCircle(red,r*.04f)
    }
}
@Composable fun DeviceDashboard(model:AppModel,nav:Nav,check:()->Unit,start:()->Unit,health:()->Unit){
    val c=LocalContext.current
    val t=Tick()
    val prefs=c.device()
    val id=prefs.getString("id",null)
    val data=c.readings(id.orEmpty())
    val b=data.getInt("battery",-1)
    val access=osAllows(c,"media")
    val enabled=Grants(c).of("orbit-player")["media"]==true
    val session=if(access && enabled)orbitSession(c) else null
    val playing=session?.playbackState?.state==PlaybackState.STATE_PLAYING
    Column(Modifier.fillMaxWidth().background(Color.Black).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
        Dial(t)
        Text(prefs.getString("name",null)?:"CMF Watch Pro 2",color=Color.White,fontFamily=FontFamily.Serif,fontSize=21.sp)
        Text((if(RpcService.connected())"Bridge online" else "Bridge offline")+(if(b>=0)"  ·  $b% at last sync" else ""),color=muted)
        Row{
            TextButton(check){Text("Check watch")}
            if(!model.services)TextButton(start){Text("Start bridge")}
        }
        Tile("Orbit Music",when{
            !enabled->"Enable playback and volume control for Orbit Music 5."
            !access->"Android notification access lets Studio see notifications and control media."
            session==null->"No media session. Play a song in Spotify on this phone."
            else->session.packageName+" · "+(if(playing)"Playing" else "Paused")+"\n"+(session.metadata?.description?.title?:"Unknown track")
        },Modifier.fillMaxWidth()){
            if(session!=null) Row {
                TextButton({session.transportControls.skipToPrevious()}){Text("Previous")}
                TextButton({if(playing)session.transportControls.pause() else session.transportControls.play()}){Text(if(playing)"Pause" else "Play")}
                TextButton({session.transportControls.skipToNext()}){Text("Next")}
            }
            if(enabled && !access)TextButton({c.openOrbit(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Notification access")}
            Row {
                TextButton({Grants(c).set("orbit-player","media",!enabled);if(!enabled && !model.services)start()}){Text(if(enabled)"Disable" else "Enable Orbit Music")}
                TextButton({c.openOrbit(c.packageManager.getLaunchIntentForPackage("com.spotify.music")?:Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://open.spotify.com")))}){Text("Spotify")}
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Tile("Dial gallery","Faces & ZIP",Modifier.weight(1f),{nav.tab=0})
            Tile("Apps","Install & update",Modifier.weight(1f),{nav.tab=2})
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Tile("Health","Steps & pulse",Modifier.weight(1f),health)
            Tile("Widgets","Edit layout",Modifier.weight(1f),{nav.widgets=true})
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Tile("Reminder","Phone alarm",Modifier.weight(1f),{c.openOrbit(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_SKIP_UI,false))})
            Tile("Bluetooth","Paired devices",Modifier.weight(1f),{c.openOrbit(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))})
        }
    }
}

@Composable fun HealthDashboard(model:AppModel,nav:Nav){
    val c=LocalContext.current
    val tick=Tick()
    val prefs=c.device()
    val id=prefs.getString("id",null)
    val data=c.readings(id.orEmpty())
    val time=data.getLong("time",0)
    val today=android.text.format.DateUtils.isToday(time)
    val steps=data.getLong("steps",0)
    val goal=data.getLong("goal",0)
    val hr=data.getInt("bpm",0)
    val start=withBluetooth{model.switchServices(true)}
    var show by remember{mutableStateOf(prefs.getBoolean("showPhone",true))}
    val enabled=prefs.getBoolean("health-$id",false)
    Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
        Tile(if(today)"Today’s activities" else "Watch activities",if(time>0)"Last sync · "+java.text.DateFormat.getDateTimeInstance(3,3).format(java.util.Date(time)) else "No readings yet",Modifier.fillMaxWidth()){
            Box(Modifier.fillMaxWidth().height(156.dp),contentAlignment=Alignment.Center){
                Canvas(Modifier.size(140.dp)){
                    val stroke=Stroke(10.dp.toPx(),cap=StrokeCap.Round)
                    drawCircle(Color(0xff393939),style=stroke)
                    if(goal>0)drawArc(red,-90f,360f*(steps.toFloat()/goal).coerceIn(0f,1f),false,style=stroke)
                }
                Column(horizontalAlignment=Alignment.CenterHorizontally){
                    Text(if(time>0)steps.toString() else "—",color=Color.White,fontSize=26.sp)
                    Text(if(goal>0)"of $goal" else "Steps",color=muted)
                }
            }
            Text("Pulse  ·  "+(if(hr>0)"$hr bpm" else "No reading"),color=Color.White)
        }
        Tile("Orbit Health",if(id==null)"Check your watch under My devices first." else "Install Orbit Health from Apps. Tap Sync with Studio on the watch to save the latest steps, pulse and battery on this phone.",Modifier.fillMaxWidth()){
            if(id!=null)Row(verticalAlignment=Alignment.CenterVertically){
                Text("Allow watch sync",Modifier.weight(1f),color=Color.White)
                Switch(enabled,{prefs.edit().putBoolean("health-$id",it).apply();if(it && !model.services)start()})
            }
            Row{
                TextButton({nav.tab=2}){Text("Apps")}
                if(!model.services)TextButton(start){Text("Start bridge")}
                if(time!=0L)TextButton({data.edit().clear().apply()}){Text("Clear reading")}
            }
        }
        if(android.os.Build.VERSION.SDK_INT>=34){
            if(show)PhoneHealth(tick/60000)
            TextButton({show=!show;prefs.edit().putBoolean("showPhone",show).apply()}){
                Text(if(show)"Hide phone records" else "Show phone records")
            }
        }
    }
}
