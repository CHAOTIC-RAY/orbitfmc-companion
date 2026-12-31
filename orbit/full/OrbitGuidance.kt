package app.vela

// merge.py inserts the pinned Vela WatchService imports and map helpers here.
// UPSTREAM_IMPORTS
import app.vela.device.watch.*
import tools.fmc.companion.StudioRide
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.CancellationException

internal fun connectOrbit(session:NavSession, location:LocationProvider) =
    CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate).launch {
        var map: OrbitMap? = null
        try {
            session.state.collect { state ->
                val frame=DeviceNavFrame.of(state)
                if (!frame.active) {
                    map?.close()
                    map=null
                    StudioRide.stop()
                    return@collect
                }
                val live=map ?: OrbitMap(session,location).also{map=it}
                val label=WatchDrive.line(frame,state.destinationLabel)
                StudioRide.publish(label,frame.maneuver,frame.distanceM,app.vela.ui.Units.imperial.value) { seq,refresh ->
                    withContext(Dispatchers.Main.immediate) { live.packets(seq,refresh) }
                }
            }
        } finally { map?.close(); StudioRide.stop() }
    }

private class OrbitMap(val navSession:NavSession,val locationProvider:LocationProvider) {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var tracking:Job?=null
    private val ROADS_PER_TICK=8
    private val ROADS_RETRY_MS=30000L
    private val FIX_ACCURACY_M=50f
    private val MOVING_MPS=1.5f
    // UPSTREAM_FIELDS

    fun close(){scope.cancel()}

    private val batch=mutableListOf<ByteArray>()
    private fun send(build:(Int)->ByteArray):Int {
        batch.add(build(seq++ and 255))
        return WatchSession.OK
    }

    fun packets(first:Int, refresh:Boolean):List<ByteArray> {
        if(!scope.isActive || !DeviceNavFrame.of(navSession.state.value).active) return emptyList()
        if(tracking==null) tracking=scope.launch {
            locationProvider.updates().catch { android.util.Log.w("OrbitRide","Watch location unavailable") }
                .collect { fix ->
                    if(fix.latitude!=0.0 || fix.longitude!=0.0){
                        lastFix=fix
                        course=courseFor(fix)
                    }
                }
        }
        seq=first
        batch.clear()
        if(refresh) wantSnapshot=true
        push()
        return batch.toList()
    }

    // UPSTREAM_MAP
}
