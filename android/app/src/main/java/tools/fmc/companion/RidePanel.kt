package tools.fmc.companion

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

internal fun displayReady(model:AppModel)=model.loader?.let { l->
    !l.figos && l.apps.values.any{it.name=="vela-nav" && it.version>=5}
}==true

@Composable internal fun SharedDisplaySetup(model:AppModel){
    if(displayReady(model))return
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var note by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    val install=withBluetooth{scope.launch{
        busy=true
        try {
            note="Checking watch…"
            model.check().join()
            if(!displayReady(model)){
                val l=checkNotNull(model.loader){"Check the watch connection and patched firmware, then retry."}
                check(!l.figos){"This watch display needs the FMC loader."}
                val item=withContext(Dispatchers.IO){
                    catalog(c.assets.open("Orbit-apps.txt").bufferedReader().use{it.readText()}).single{it.id=="vela-nav"}
                }
                note="Sending OrbitRide…"
                AppUpdates.error=null
                AppUpdates.orbit(c,model,item)
                AppUpdates.error?.let{error(it.message)}
                note="Checking installation…"
                model.check().join()
                check(displayReady(model)){"Return to the clock and check the watch again."}
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){note=e.message?:"Setup failed. Try again."}
        finally{busy=false}
    }}
    Text("Calls, music and directions share one watch display. Studio includes it. Return to your watch face before setup.",color=muted)
    AppUpdates.progress["vela-nav"]?.let{LinearProgressIndicator(progress={it.toFloat()},modifier=Modifier.fillMaxWidth())}
    if(note.isNotEmpty())Text(note,color=amber)
    Button(onClick=install,enabled=!busy && !model.installing && !model.isChecking && AppUpdates.progress.isEmpty()){
        Text(if(busy)"Setting up…" else "Set up watch display")
    }
}

@Composable internal fun RidePanel(model:AppModel,start:()->Unit,tick:Long) {
    val c=LocalContext.current
    val prefs=Ride.settings(c)
    val id=model.loader?.watchId
    val ready=displayReady(model)&&id!=null
    var choice by remember{mutableStateOf(prefs.getString("watch",null))}
    val enabled=choice!=null && (id==null || choice==id)
    val test=Ride.testing()
    val online=RpcService.connected()
    Tile("Watch directions",when{
        !ready->"Phone navigation works independently."
        !online->"Bridge offline"
        test||enabled->Ride.message
        else->"Ready · Orbit 05 required for auto-open"
    },Modifier.fillMaxWidth()){
        SharedDisplaySetup(model)
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Auto-open on watch",Modifier.weight(1f))
            Switch(enabled,{on->
                choice=if(on)id else null
                prefs.edit().putString("watch",choice).apply()
                if(on){Ride.message="Ready for navigation";if(!online)start()}else Ride.cancelTest()
            },enabled=ready||enabled)
        }
        if(ready){
            TextButton({if(test)Ride.cancelTest() else {Ride.test(requireNotNull(id));if(!online)start()}}){
                Text(if(test)"End test" else "Test on watch")
            }
            if(!online)TextButton(start){Text("Start bridge")}
        }
        if(enabled && !osAllows(c,"media")){
            Text("Optional notification access also lets Studio mirror Google Maps and Vela directions.",color=muted)
            TextButton({c.openOrbit(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Notification access")}
        }
    }
}
