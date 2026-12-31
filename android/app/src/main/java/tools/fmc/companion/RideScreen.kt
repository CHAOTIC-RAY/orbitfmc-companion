@file:Suppress("MissingPermission","DEPRECATION")
package tools.fmc.companion

import android.Manifest.permission.*
import android.content.*
import android.location.*
import android.net.Uri
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import kotlin.coroutines.resume
import java.io.File

private fun RidePlace.json()=JSONObject().put("name",name).put("lat",pt.lat).put("lon",pt.lon).toString()
private fun decodePlace(s:String)=JSONObject(s).run{RidePlace(getString("name"),Geo(getDouble("lat"),getDouble("lon")))}
private suspend fun gps(c:Context):Geo=withTimeoutOrNull(30000){
    val lm=c.getSystemService(LocationManager::class.java)
    check(lm.isProviderEnabled(LocationManager.GPS_PROVIDER)){"Enable GPS and try again."}
    suspendCancellableCoroutine<Geo?>{cont->
        val cancel=CancellationSignal()
        cont.invokeOnCancellation{cancel.cancel()}
        lm.getCurrentLocation(LocationManager.GPS_PROVIDER,cancel,c.mainExecutor){l->cont.resume(l?.let{Geo(it.latitude,it.longitude)})}
    }
}?:error("No GPS fix. Try outdoors with precise location enabled.")
private suspend fun findPlaces(c:Context,q:String):List<RidePlace> = withContext(Dispatchers.IO){
    coordinates(q)?.let{return@withContext listOf(RidePlace(q,it))}
    check(Geocoder.isPresent()){"Search unavailable. Enter latitude, longitude."}
    Geocoder(c).getFromLocationName(q,5).orEmpty().filter{it.hasLatitude()&&it.hasLongitude()}.map{
        RidePlace(it.getAddressLine(0)?:it.featureName?:q,Geo(it.latitude,it.longitude))
    }.also{check(it.isNotEmpty()){"No results. Try adding a city or entering coordinates."}}
}

@Composable internal fun RideScreen(model:AppModel){
    val c=LocalContext.current
    val s=RouteSession
    val tick=Tick()
    val prefs=Ride.settings(c)
    val scope=rememberCoroutineScope()
    val notify=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){model.switchServices(true)}
    val start=withBluetooth{notify.launch(POST_NOTIFICATIONS)}
    var query by rememberSaveable{mutableStateOf("")}
    var mode by rememberSaveable{mutableStateOf(prefs.getString("mode","car")?:"car")}
    var results by remember{mutableStateOf(emptyList<RidePlace>())}
    var target by remember{mutableStateOf(s.road?.end)}
    var via by remember{mutableStateOf<RidePlace?>(null)}
    var status by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var saved by remember{mutableStateOf(prefs.getStringSet("saved",emptySet()).orEmpty().toSet())}
    val file=File(c.filesDir,"ride-last.json")
    var cached by remember{mutableStateOf(file.exists())}
    fun task(label:String,work:suspend ()->Unit){
        if(busy)return
        busy=true;status=label
        scope.launch{
            try{work();status=""}catch(e:CancellationException){throw e}
            catch(e:Exception){status=e.message?:"Unable to complete request"}
            finally{busy=false}
        }
    }
    fun select(p:RidePlace){if(!s.active && !busy){target=p;results=emptyList();query="";s.road=null;s.note="";status=""}}
    val location=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){out->
        if(out[ACCESS_FINE_LOCATION]==true)task("Getting GPS…"){s.here=gps(c)}
        else status="Allow precise location for guidance."
    }
    val road=s.road
    val fix=s.fix
    val point=target
    val list=rememberLazyListState()
    LaunchedEffect(s.active){if(s.active)list.scrollToItem(0)}
    LazyColumn(Modifier.fillMaxSize(),state=list,contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("OrbitRide",Modifier.weight(1f),fontSize=31.sp,fontWeight=FontWeight.Bold)
                if(s.active)Button({s.stop(c);s.note=""}){Text("End ride")}
                else TextButton({location.launch(arrayOf(ACCESS_COARSE_LOCATION,ACCESS_FINE_LOCATION))},enabled=!busy){Text("Locate me")}
            }
            if(!s.active)Text("Place search uses Android. Maps use OpenStreetMap. Planning sends route points to FOSSGIS routing.",color=muted,fontSize=12.sp)
            if(status.isNotEmpty())Text(status,color=amber)
            if(s.note.isNotEmpty())Text(s.note,color=amber)
        }
        if(s.active && fix!=null)item{
            Tile(meters(fix.cue.meters.toDouble())+" · "+fix.cue.label,meters(fix.remaining)+" remaining",Modifier.fillMaxWidth()){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Voice guidance",Modifier.weight(1f));Switch(s.sound,{s.sound=it})
                }
            }
        }
        if(!s.active && road==null)item{
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){StudioSearch(query,"Where to?"){query=it.take(160)}}
                TextButton({task("Searching…"){results=findPlaces(c,query.trim())}},enabled=!busy&&query.isNotBlank()){Text("Search")}
            }
            results.forEach{p->TextButton({select(p)}){Text(p.name)}}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("car" to "Drive","bike" to "Cycle","foot" to "Walk").forEach{(key,label)->
                    FilterChip(mode==key,{mode=key;prefs.edit().putString("mode",mode).apply()},{Text(label)})
                }
            }
            via?.let{TextButton({via=null}){Text("Remove stop · "+it.name)}}
        }
        if(road!=null||point!=null||s.here!=null)item{
            RideMap(road,s.here,point?.pt){p->select(RidePlace("%.5f, %.5f".format(java.util.Locale.US,p.lat,p.lon),p))}
            if(!s.active)Text("Hold the map to choose a destination",fontSize=12.sp,color=muted)
        }
        if(!s.active && point!=null && road==null)item{
            val entry=point.json()
            Tile(point.name,"",Modifier.fillMaxWidth()){
                Row{
                    TextButton({
                        saved=if(entry in saved)saved-entry else saved+entry
                        prefs.edit().putStringSet("saved",saved).apply()
                    }){Text(if(entry in saved)"Unsave" else "Save")}
                    TextButton({via=point;target=null}){Text("Set stop")}
                    TextButton({c.openOrbit(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                        point.name+" https://www.openstreetmap.org/?mlat="+point.pt.lat+"&mlon="+point.pt.lon),null))}){Text("Share")}
                }
                Button({
                    if(c.checkSelfPermission(ACCESS_FINE_LOCATION)!=0)location.launch(arrayOf(ACCESS_COARSE_LOCATION,ACCESS_FINE_LOCATION))
                    else task("Getting GPS and planning…"){
                        val from=gps(c);s.here=from
                        val (plan,json)=planRoad(from,point,mode,via?.pt)
                        s.road=plan
                        withContext(Dispatchers.IO){file.writeText(json)}
                        prefs.edit().putString("last",entry).putString("lastMode",mode).apply()
                        cached=true
                    }
                },enabled=!busy){Text(if(c.checkSelfPermission(ACCESS_FINE_LOCATION)==0)"Plan route" else "Allow precise location")}
            }
        }
        if(road!=null)item{
            Tile(road.end.name,meters(road.left.first())+" · "+(road.seconds/60).coerceAtLeast(1)+" min · "+road.mode,Modifier.fillMaxWidth()){
                if(!s.active)Row{
                    Button({
                        if(c.checkSelfPermission(ACCESS_FINE_LOCATION)!=0)location.launch(arrayOf(ACCESS_COARSE_LOCATION,ACCESS_FINE_LOCATION))
                        else runCatching{c.startForegroundService(Intent(c,RouteService::class.java))}.onFailure{status="Unable to start GPS service"}
                    }){Text("Start ride")}
                    TextButton({s.road=null;s.note="";target=road.end}){Text("Change route")}
                }
                Text("Routing by OSRM · FOSSGIS",fontSize=12.sp,color=muted)
            }
        }
        if(!s.active && road==null){
            if(cached)item{
                Row{
                    TextButton({task("Opening route…"){
                        val to=decodePlace(requireNotNull(prefs.getString("last",null)))
                        val m=prefs.getString("lastMode","car")?:"car"
                        s.road=withContext(Dispatchers.IO){parseRoad(file.readText(),m,to)}
                        target=to;via=null
                    }}){Text("Last route")}
                    TextButton({file.delete();prefs.edit().remove("last").apply();cached=false}){Text("Clear route history")}
                }
            }
            if(saved.isNotEmpty())item{Text("Saved places",fontWeight=FontWeight.Bold,fontSize=19.sp)}
            items(saved.toList()){v->val p=decodePlace(v);TextButton({select(p)}){Text(p.name)}}
        }
        item{RidePanel(model,start,tick)}
        if(road!=null){
            item{Text("Directions",fontWeight=FontWeight.Bold,fontSize=20.sp)}
            items(road.turns){t->Text(t.label,Modifier.padding(vertical=4.dp));HorizontalDivider()}
        }
    }
}
