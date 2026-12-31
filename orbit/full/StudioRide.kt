package tools.fmc.companion

import android.content.Context
import android.content.Intent
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

/** All traffic goes through the companion's existing BLE session. */
object StudioRide {
    @Volatile internal var drive:RideDrive?=null
    @Volatile private var sequence=0L
    fun stop(){drive=null}
    fun publish(label:String,turn:Int,meters:Int,imperial:Boolean,frames:suspend (Int,Boolean)->List<ByteArray>){
        if(drive==null)sequence++
        drive=RideDrive("orbitride-$sequence",RideCue(label,turn,meters.coerceIn(0,65535),imperial),nativeFrames=frames)
    }
    fun settings(c:Context) = Intent(c,MainActivity::class.java)
        .putExtra("orbitRide",true).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

class StudioFileProvider:androidx.core.content.FileProvider()

@Composable internal fun RideScreen(model:AppModel){
    val c=LocalContext.current
    val now=Tick()
    val notify=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){model.switchServices(true)}
    val start=withBluetooth{notify.launch(Manifest.permission.POST_NOTIFICATIONS)}
    val drive=StudioRide.drive
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        item { Text("OrbitRide",fontSize=32.sp,fontWeight=FontWeight.Bold) }
        item {
            Tile(drive?.cue?.label?.ifBlank{"Navigating"}?:"Explore the map",
                 drive?.cue?.let{"${it.meters} m · Guidance active"}?:"Search places, plan a route or download offline maps.",Modifier.fillMaxWidth()){
                Spacer(Modifier.height(14.dp))
                Button({c.openOrbit(Intent().setClassName(c,"app.vela.MainActivity").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))},Modifier.fillMaxWidth()){
                    Text(if(drive!=null)"Resume navigation" else "Open map")
                }
            }
        }
        item {RidePanel(model,start,now)}
        item {Text("Navigation powered by Vela · Map and routing services use Vela’s privacy settings.",color=muted,fontSize=13.sp)}
    }
}
