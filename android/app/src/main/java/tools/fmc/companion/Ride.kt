package tools.fmc.companion

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import tools.fmc.companion.wire.*

internal val velaPackages=listOf("com.chaoslab.vela","com.arunk140.vela","app.vela")
internal const val MAPS="com.google.android.apps.maps"
internal fun rideSource(pkg:String,category:String?,channel:String?,ongoing:Boolean):Boolean {
    if(pkg in velaPackages)return ongoing && (channel in listOf("vela_nav_drive","vela_nav_turns","vela_nav") ||
        (category=="navigation" && channel?.contains("transit",true)!=true))
    return pkg==MAPS && ongoing && category=="navigation"
}
internal data class RideCue(val label:String,val turn:Int,val meters:Int=65535,val imperial:Boolean=false){
    fun frames(seq:Int,demo:Boolean):List<ByteArray>{
        val text="n1T".toByteArray()+seq.toByte()+utf8Cut(label,100)
        val state=ByteArray(28)
        "n1S".toByteArray().copyInto(state)
        state[3]=(seq+1).toByte()
        state[4]=(193 or (if(imperial)8 else 0)).toByte()
        state[5]=turn.toByte()
        state[6]=meters.toByte()
        state[7]=(meters ushr 8).toByte()
        if(demo)state[15]=1
        return listOf(text,state)
    }
}
private val distancePrefix=Regex("""^(?:in\s+)?(\d+(?:[.,]\d+)?)\s*(km|mi|ft|yd|m|miles?|meters?|metres?|feet)\b\s*[·•:–—,\-]?\s*""",RegexOption.IGNORE_CASE)
internal fun rideCue(title:String,body:String):RideCue?{
    val t=title.replace(Regex("[\\s\\p{Zs}]+")," ").trim()
    val match=distancePrefix.find(t)
    val unit=match?.groupValues?.get(2)?.lowercase()
    val imperial=unit in listOf("ft","feet","mi","mile","miles","yd")
    val factor=when(unit){"km"->1000.0;"ft","feet"->0.3048;"mi","mile","miles"->1609.344;"yd"->0.9144;else->1.0}
    val meters=match?.groupValues?.get(1)?.replace(',','.')?.toDoubleOrNull()?.let{(it*factor+0.5).toInt().coerceIn(0,65534)}?:65535
    val label=t.drop(match?.value?.length?:0).trim().ifBlank{body.trim()}.ifBlank{t}
    if(label.isBlank())return null
    val verb=label.lowercase().substringBefore(" onto ").substringBefore(" toward ").substringBefore(" then ")
    val turn=when{
        "roundabout" in verb ->11
        "u-turn" in verb || "u turn" in verb->10
        "arrived" in verb ->13
        Regex("""\b(left|right)\b""").containsMatchIn(verb) && Regex("""^(turn|bear|slight|sharp|keep|take|make|merge|exit|left\b|right\b)""").containsMatchIn(verb)->{
            val right=Regex("""\bright\b""").containsMatchIn(verb)
            when{ "keep" in verb->if(right)9 else 8
                "slight" in verb || "bear" in verb->if(right)5 else 2
                "sharp" in verb->if(right)7 else 4
                else->if(right)6 else 3 }
        }
        "straight" in verb ->1
        else->0
    }
    return RideCue(label,turn,meters,imperial)
}

internal data class RideDrive(val key:String,val cue:RideCue,val demo:Boolean=false,val ring:ByteArray?=null,val music:Boolean=false)
internal object Ride {
    @Volatile var message="Ready for navigation"
    @Volatile private var testId:String?=null
    @Volatile private var until=0L
    @Volatile private var shownAt=0L
    @Volatile private var slot=-1
    @Volatile private var requested=false
    fun test(id:String){
        testId=id
        until=SystemClock.elapsedRealtime()+20000
        message="Testing from the watch face…"
    }
    fun cancelTest(){until=0}
    fun testing()=SystemClock.elapsedRealtime()<until
    fun event(from:Int,data:ByteArray){
        if(from!=slot)return
        if(data.contentEquals("n1V".toByteArray()))shownAt=SystemClock.elapsedRealtime()
        if(data.contentEquals("n1Q".toByteArray()))requested=true
    }
    fun settings(c:Context)=c.getSharedPreferences("ride",0)
    private fun drive(c:Context,id:String,now:Long):RideDrive? {
        if(!quiet(c) && settings(c).getString("watch",null)==id){
            val current=RouteSession.drive ?: NotificationWatcher.navigation()
            if(current!=null){cancelTest();return current}
        }
        if(testId!=id || now>=until)return null
        return RideDrive("test-$until",if(until-now>10000)RideCue("Turn right onto Majeedhee Magu",6,220)
            else RideCue("Turn left onto Orchid Magu",3,65),true)
    }
    private suspend fun send(s:KSession,to:Int,data:ByteArray) {
        val result=s.call(Cmd.MSG,byteArrayOf(to.toByte())+data,2500)
        check(result.size==1 && result.u8(0)==Status.OK.code)
    }
    fun owns(from:Int)=slot>=0 && slot==from
    suspend fun monitor(c:Context,s:KSession,id:String,ringer:WatchRing) {
        var until=0L
        stream(s,{SystemClock.elapsedRealtime()},{delay(750)}) { now ->
            val active=drive(c,id,now) ?: ringer.poll(c,id)
            if(active!=null) active
            else if(autoMusic(c,id) && !quiet(c)){
                val playing=runCatching{orbitSession(c)?.playbackState?.state==android.media.session.PlaybackState.STATE_PLAYING}.getOrDefault(false)
                if(playing)until=now+12000
                if(now<until)RideDrive("now-playing",RideCue("Now playing",0),music=true) else null
            }else null
        }
    }
    fun autoMusic(c:Context,id:String)=c.getSharedPreferences("music-options",0).getString("auto",null)==id &&
        osAllows(c,"media") && Grants(c).of("orbit-player")["media"]==true

    internal suspend fun stream(s:KSession,clock:()->Long,wait:suspend ()->Unit,source:(Long)->RideDrive?) {
        var active:String?=null
        var previous:RideCue?=null
        var seq=0
        var last=0L
        var attempts=0
        var retryAt=0L
        var endedAt=0L
        var dismissed=false
        slot=-1
        while(currentCoroutineContext().isActive){
            wait()
            if(WatchLink.busy)continue
            try {
                val now=clock()
                val route=source(now)
                if(route==null){
                    if(active==null)continue
                    if(endedAt==0L)endedAt=now
                    if(now-endedAt<2200)continue
                    val old=slot
                    slot=-1
                    active=null
                    message="Ride ended"
                    if(old>=0)kLock.withLock {
                        if(!WatchLink.busy && s.ping().first==old)send(s,old,"n1X".toByteArray())
                    }
                    continue
                }
                endedAt=0L
                if(active!=route.key){
                    active=route.key
                    attempts=0;retryAt=0;previous=null;dismissed=false;last=0;shownAt=0;requested=false;slot=-1
                }
                if(!requested && previous==route.cue && now-last<2000)continue
                kLock.withLock {
                    if(WatchLink.busy)return@withLock
                    val (running,flags)=s.ping()
                    if(running==255){
                        if(slot>=0){dismissed=true;slot=-1}
                        if(dismissed){message="Closed on watch · Open OrbitRide to resume";return@withLock}
                        if(now<retryAt)return@withLock
                        if(attempts>=3){message="No launch confirmed · Check Orbit 05 and OrbitRide 5";return@withLock}
                        attempts++
                        retryAt=now+5000
                        val reply=s.call(Cmd.PING,"VELA/START/1".toByteArray(),3000)
                        message=when(reply.singleOrNull()?.toInt()){
                            Status.OK.code ->"Start sent · Waiting for watch"
                            Status.NO_APP.code ->"Install OrbitRide 5 in Apps"
                            Status.BUSY.code ->"Watch busy · Return to the clock"
                            else ->"Auto-open requires Orbit 05 · Open OrbitRide manually"
                        }
                        return@withLock
                    }
                    if(flags and 3!=1){message="Watch paused · Return to the clock";return@withLock}
                    if(slot!=running){
                        val info=s.call(Cmd.INFO,byteArrayOf(running.toByte()),3000)
                        val header=if(info.size>1 && info.u8(0)==0)parseHeader(info.copyOfRange(1,info.size))else null
                        if(header?.name!="vela-nav"){message="Another app is open · Return to clock";return@withLock}
                        if(header.version<(if(route.ring!=null || route.music)5L else 4L)){message="Update OrbitRide to v5 in Apps";return@withLock}
                        slot=running;shownAt=0;requested=true
                    }
                    val packets=if(route.music)listOf("M8Y".toByteArray()) else route.ring?.let{listOf(byteArrayOf(67,56)+it)} ?: route.cue.frames(seq,route.demo)
                    for(data in packets){send(s,running,data);seq=(seq+1) and 255}
                    previous=route.cue;last=now;requested=false
                    message=if(shownAt>0 && now-shownAt<15000)"Watch confirmed · "+route.cue.label
                        else "Sending directions · Waiting for display"
                }
            } catch(e:CancellationException){throw e}
            catch(_:Exception){message="Watch link interrupted · Retrying";delay(1200)}
        }
    }
}
