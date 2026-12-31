package app.vela

import app.vela.core.nav.NavSession
import app.vela.device.DeviceNavFrame
import app.vela.device.watch.WatchDrive
import app.vela.device.watch.WatchNav
import tools.fmc.companion.StudioRide
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

/** Consume the same session used by the handset and Android Auto. */
internal fun connectOrbit(session:NavSession) = CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate).launch {
    try {
        session.state.collect { state ->
            val frame=DeviceNavFrame.of(state)
            if(!frame.active) {
                StudioRide.stop()
                return@collect
            }
            val label=WatchDrive.line(frame,state.destinationLabel)
            val imperial=app.vela.ui.Units.imperial.value
            val snapshot=WatchDrive.state(frame,state.arrived,imperial,app.vela.ui.Clock24.on.value,
                false,0,null,0f,0,true)
            StudioRide.publish(label,frame.maneuver,frame.distanceM,imperial){seq->
                val bytes=WatchNav.state(seq+1,snapshot)
                // Orbit 05's compact turn screen uses bit seven.
                bytes[4]=(bytes[4].toInt() or 128).toByte()
                listOf(WatchNav.text(seq,label),bytes)
            }
        }
    } finally {StudioRide.stop()}
}
