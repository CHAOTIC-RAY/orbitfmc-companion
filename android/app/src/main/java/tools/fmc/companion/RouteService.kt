@file:Suppress("MissingPermission")
package tools.fmc.companion

import android.app.*
import android.content.*
import android.location.*
import android.os.*
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.*
import kotlinx.coroutines.*

internal object RouteSession {
    var road by mutableStateOf<Road?>(null)
    var here by mutableStateOf<Geo?>(null)
    var fix by mutableStateOf<Fix?>(null)
    var active by mutableStateOf(false)
    var note by mutableStateOf("")
    var sound by mutableStateOf(true)
    @Volatile var drive:RideDrive?=null
    fun stop(c:Context){c.stopService(Intent(c,RouteService::class.java));drive=null;active=false;fix=null}
}
class RouteService:Service(),LocationListener {
    private val lm by lazy{getSystemService(LocationManager::class.java)}
    private val manager by lazy{getSystemService(NotificationManager::class.java)}
    private var speech:TextToSpeech?=null
    private var ready=false
    private var last=""
    private var off=0
    private val runId=SystemClock.elapsedRealtime()
    private var notified=0L
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    private fun card(text:String):Notification {
        val flags=PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open=PendingIntent.getActivity(this,811,Intent(this,MainActivity::class.java).putExtra("orbitRide",true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),flags)
        val stop=PendingIntent.getService(this,812,Intent(this,RouteService::class.java).setAction("stop"),flags)
        return Notification.Builder(this,"ride90").setSmallIcon(R.drawable.ic_watch).setOngoing(true)
            .setContentTitle("OrbitRide").setContentText(text).setContentIntent(open).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null,"End ride",stop).build()).build()
    }
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="stop" || RouteSession.road==null){stopSelf();return START_NOT_STICKY}
        try{
            manager.createNotificationChannel(NotificationChannel("ride90","OrbitRide navigation",NotificationManager.IMPORTANCE_LOW))
            startForeground(809,card("Finding your location"))
            check(lm.isProviderEnabled(LocationManager.GPS_PROVIDER)){"Enable GPS to start navigation."}
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1200L,1f,this)
            speech=TextToSpeech(this){ready=it==TextToSpeech.SUCCESS}
            RouteSession.active=true;RouteSession.note="Waiting for GPS"
        }catch(e:Exception){RouteSession.note=e.message?:"Allow precise location";stopSelf()}
        return START_NOT_STICKY
    }
    override fun onLocationChanged(l:Location){
        val s=RouteSession
        val road=s.road?:return
        if(!s.active || l.accuracy>65)return
        val pos=Geo(l.latitude,l.longitude)
        s.here=pos
        val f=road.locate(pos,s.fix?.idx?:0)
        if(f.offset>65){
            s.drive=null;s.note="Off route · Replan from your location"
            manager.notify(809,card(s.note));return
        }
        s.fix=f;s.note=""
        val cue=f.cue
        s.drive=RideDrive("studio-$runId",cue)
        val text=meters(cue.meters.toDouble())+" · "+cue.label
        val key=cue.label+if(cue.meters<55)"near" else "far"
        if(s.sound && ready && last!=key && cue.meters<500){
            speech?.speak(text,TextToSpeech.QUEUE_FLUSH,null,key);last=key
        }
        if(SystemClock.elapsedRealtime()-notified>3000){manager.notify(809,card(text));notified=SystemClock.elapsedRealtime()}
        if(f.remaining<18 && f.offset<25 && off++==0){
            s.note="Arrived at "+road.end.name
            scope.launch{delay(4500);stopSelf()}
        }
    }
    override fun onProviderDisabled(provider:String){RouteSession.drive=null;RouteSession.note="GPS disabled"}
    override fun onDestroy(){
        scope.cancel()
        runCatching{lm.removeUpdates(this)}
        speech?.shutdown()
        RouteSession.active=false;RouteSession.drive=null;RouteSession.fix=null
        super.onDestroy()
    }
}
