package tools.fmc.companion

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable internal fun RidePanel(model:AppModel,nav:Nav,start:()->Unit,tick:Long) {
    val c=LocalContext.current
    val prefs=Ride.settings(c)
    val state=model.loader
    val id=state?.watchId
    val v=state?.apps?.values?.find{it.name=="vela-nav"}?.version?:0L
    val ready=id!=null && v>=4 && !state.figos
    var enabledId by remember{mutableStateOf(prefs.getString("watch",null))}
    val enabled=enabledId!=null && (id==null || enabledId==id)
    val access=osAllows(c,"media")
    val online=RpcService.connected()
    var destination by remember{mutableStateOf("")}
    val available=remember(tick/30000) {
        (velaPackages+MAPS).filter{c.packageManager.getLaunchIntentForPackage(it)!=null}
    }
    val test=Ride.testing()
    val info=when{
        id==null->"Check watch to see the installed Vela Nav version."
        !ready->"Install Vela Nav 5 from Apps. Auto-open needs Orbit 05 firmware."
        !online->"Start the bridge and wait for the watch to connect."
        test->Ride.message
        !enabled->"Open Vela Nav automatically when a drive begins."
        !access->"Allow notification access to detect navigation and read turns."
        else->Ride.message
    }
    Tile("Vela Ride",info,Modifier.fillMaxWidth()){
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Auto-open on watch",Modifier.weight(1f),color=androidx.compose.ui.graphics.Color.White)
            Switch(enabled,{on->
                enabledId=if(on)id else null
                prefs.edit().putString("watch",enabledId).apply()
                if(on){Ride.message="Ready for navigation";start()}else Ride.cancelTest()
            },enabled=ready||enabled)
        }
        if(!ready)TextButton({nav.tab=2}){Text("Watch apps")}
        if(enabled && !access) TextButton({c.openOrbit(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Notification access")}
        if(ready){
            Row {
                TextButton({if(test)Ride.cancelTest() else {Ride.test(requireNotNull(id));if(!online)start()}}){Text(if(test)"Stop test" else "Test auto-open")}
                if(!online)TextButton(start){Text("Start bridge")}
            }
        }
        if(enabled){
            Text("Studio reads ongoing Vela and Google Maps directions locally. Android grants access to all notifications. Turn off Vela’s own watch link to avoid conflicts.",color=muted,style=MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(destination,{destination=it.take(180)},Modifier.fillMaxWidth(),singleLine=true,label={Text("Destination")},colors=OutlinedTextFieldDefaults.colors(unfocusedTextColor=androidx.compose.ui.graphics.Color.White,focusedTextColor=androidx.compose.ui.graphics.Color.White))
            if(available.isEmpty())Text("Install Vela or Google Maps to calculate routes.",color=muted)
            available.forEach { pkg->
                val name=when(pkg){"com.chaoslab.vela"->"Vela Ride";MAPS->"Google Maps";"app.vela"->"Vela";else->"Vela Watch"}
                TextButton({
                    val url=if(destination.isBlank())null else Intent(Intent.ACTION_VIEW,Uri.parse("google.navigation:q="+Uri.encode(destination.trim()))).setPackage(pkg)
                    (url?.takeIf{it.resolveActivity(c.packageManager)!=null}?:c.packageManager.getLaunchIntentForPackage(pkg))?.let{c.openOrbit(it)}
                }){ Text(if(destination.isBlank())"Open $name" else "Navigate with $name") }
            }
        }
    }
}
