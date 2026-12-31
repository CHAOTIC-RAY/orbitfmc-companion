package tools.fmc.companion

import android.content.*
import android.media.AudioManager
import android.media.session.*
import android.provider.Settings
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
@Composable fun DeviceDashboard(model:AppModel,nav:Nav,start:()->Unit,page:String){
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
    Column(Modifier.fillMaxWidth().padding(16.dp)){
        when(page){
        "Direct pairing" -> DirectPair(model,start)
        "Watch calls" -> WatchCalls(prefs.getString("name",null),t,model,start)

        "Reminders & quiet hours" -> SchedulePanel()
        "Software Update" -> Section { OrbitSettings() }
        "Orbit Music" -> Tile("Orbit Music",when{
            !enabled->"Enable playback and volume control for Orbit Music 7."
            !access->"Android notification access lets Studio see notifications and control media."
            session==null->"No media session. Play a song in Spotify on this phone."
            else->session.packageName+" · "+(if(playing)"Playing" else "Paused")+"\n"+(session.metadata?.description?.title?:"Unknown track")
        },Modifier.fillMaxWidth()){
            if(session!=null) Row {
                TextButton({session.transportControls.skipToPrevious()}){Text("Previous")}
                TextButton({if(playing)session.transportControls.pause() else session.transportControls.play()}){Text(if(playing)"Pause" else "Play")}
                TextButton({session.transportControls.skipToNext()}){Text("Next")}
            }
            SharedDisplaySetup(model)
            if(enabled)MusicOptions(c,session,t,model)
            if(enabled && !access)TextButton({c.openOrbit(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Notification access")}
            Row {
                TextButton({Grants(c).set("orbit-player","media",!enabled);if(!enabled && !model.services)start()}){Text(if(enabled)"Disable" else "Enable Orbit Music")}
                TextButton({c.openOrbit(c.packageManager.getLaunchIntentForPackage("com.spotify.music")?:Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://open.spotify.com")))}){Text("Spotify")}
            }
        }
        else -> Unit
        }
    }
}
