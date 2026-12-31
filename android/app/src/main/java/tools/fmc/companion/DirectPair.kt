@file:Suppress("MissingPermission")
package tools.fmc.companion

import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import tools.fmc.companion.wire.*

internal const val DIRECT_ADDRESS="orbit-direct-address"
internal val stockAccess=Mutex()
internal fun directEnabled(c:Context)=c.getSharedPreferences("orbit-device",0).getBoolean("direct",false)
internal fun compatible(name:String?,classic:Boolean)=!classic && name!=null &&
    Regex("""^CMF Watch Pro 2(?:[- ].*)?$""",RegexOption.IGNORE_CASE).matches(name.trim())

internal fun targetAddress(stored:String?,direct:Boolean):String? {
    if(!direct)return null
    return requireNotNull(stored?.takeIf{it.matches(Regex("([0-9A-F]{2}:){5}[0-9A-F]{2}"))}){
        "Choose your watch again in Direct pairing"
    }
}
internal data class Nearby(val name:String,val device:BluetoothDevice,val source:String)

private suspend fun discover(c:Context,show:(Nearby)->Unit)=coroutineScope {
    val manager=c.getSystemService(BluetoothManager::class.java)
    val adapter=manager.adapter
    if(adapter==null || !adapter.isEnabled)throw BleError.off
    fun add(d:BluetoothDevice,n:String?,kind:String){
        if(compatible(n,d.type==BluetoothDevice.DEVICE_TYPE_CLASSIC))show(Nearby(n!!.trim(),d,kind))
    }
    for(d in adapter.bondedDevices)add(d,d.name,"Paired to phone")
    for(d in manager.getConnectedDevices(BluetoothProfile.GATT))add(d,d.name,"Connected")
    val scanner=adapter.bluetoothLeScanner ?: throw BleError.off
    val failure=CompletableDeferred<Int>()
    val callback=object:ScanCallback(){
        override fun onScanResult(type:Int,r:ScanResult){
            if(this@coroutineScope.isActive)runCatching{add(r.device,r.scanRecord?.deviceName?:r.device.name,"Nearby")}
        }
        override fun onScanFailed(code:Int){failure.complete(code)}
    }
    scanner.startScan(null,ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),callback)
    try{
        withTimeoutOrNull(12000){failure.await()}?.let{error("Bluetooth scan failed ($it). Wait and try again.")}
    }finally{runCatching{scanner.stopScan(callback)}}
}

private suspend fun requestBond(d:BluetoothDevice){
    if(d.bondState==BluetoothDevice.BOND_BONDED)return
    if(d.bondState==BluetoothDevice.BOND_NONE)check(d.createBond()){"Android could not start pairing. Try Orbit pairing alone."}
    withTimeout(45000){
        var started=false
        while(d.bondState!=BluetoothDevice.BOND_BONDED){
            if(d.bondState==BluetoothDevice.BOND_BONDING)started=true
            else check(!started){"Android pairing stopped. You can try Orbit pairing alone."}
            delay(300)
        }
    }
}

private suspend fun attach(c:Context,model:AppModel,w:Nearby,bond:Boolean,report:(String)->Unit){
    check(!model.installing && !model.isChecking && !WatchLink.busy){"Finish the current watch operation first."}
    val resume=model.services
    if(resume)RpcService.stop(c)
    try{
        withTimeout(6000){while(RpcService.connected())delay(150)}
        if(bond){
            report("Approve Android pairing on the phone and watch.")
            requestBond(w.device)
        }
        report("Connecting to "+w.name+"…")
        withStockSession(c,model.store,selected=w.device,before={link->
            check(link.watchId==sha256Hex(w.device.address).take(16))
            report("Accept the link on your watch if prompted.")
        }){_,link->
            val id=requireNotNull(link.watchId)
            check(model.store["stock-$id"]!=null)
            model.store[DIRECT_ADDRESS]=w.device.address
            c.getSharedPreferences("orbit-device",0).edit().putString("id",id).putString("name",w.name).putBoolean("direct",true).apply()
            report("Orbit pairing confirmed. Checking watch…")
        }
    }finally{
        if(resume)RpcService.start(c)
    }
}

@Composable internal fun DirectPair(model:AppModel,start:()->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var open by remember{mutableStateOf(false)}
    var working by remember{mutableStateOf(false)}
    var bond by remember{mutableStateOf(false)}
    var scan by remember{mutableStateOf<Job?>(null)}
    var note by remember{mutableStateOf("")}
    var current by remember{mutableStateOf<Nearby?>(null)}
    val found=remember{mutableStateMapOf<String,Nearby>()}
    val search=withBluetooth{
        if(!working){
            open=true
            scan?.cancel()
            current=null
            found.clear()
            note="Searching for Watch Pro 2…"
            scan=scope.launch{
                try{
                    discover(c){found[it.device.address]=it}
                    note=if(found.isEmpty())"Wake the watch, keep it nearby and close other companion apps." else "Select your watch."
                }catch(e:CancellationException){throw e}
                catch(e:Exception){note=e.message?:"Check Nearby devices access"}
            }
        }
    }
    val linked=directEnabled(c)
    Tile("Direct pairing",if(linked) "Orbit manages this watch · "+DirectState.message else "Connect your CMF Watch Pro 2 directly to Studio.",Modifier.fillMaxWidth()){
        TextButton(search,enabled=!model.installing && !model.isChecking){Text(if(linked)"Reconnect or change watch" else "Pair watch")}
        if(linked && !model.services)TextButton(start){Text("Start bridge")}
    }
    if(!open)return
    fun close(){if(!working){scan?.cancel();open=false}}
    AlertDialog(onDismissRequest={close()},title={Text("Pair with Orbit")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            Text(note)
            if(working)LinearProgressIndicator(Modifier.fillMaxWidth())
            else if(current==null){
                found.values.forEach{w->
                    TextButton({scan?.cancel();current=w;note=w.name+" · "+w.device.address.takeLast(5)}){
                        Text(w.name+"\n"+w.source+" · "+w.device.address.takeLast(5))
                    }
                }
            }else{
                Text("Close Nothing X before pairing. Orbit may replace its watch connection. This does not erase the watch or install firmware.")
                Row{Checkbox(bond,{bond=it});Text("Also request Android Bluetooth pairing")}
                Text("Leave this off for a watch already paired to Android. If direct pairing fails, try it on.")
            }
        }
    },dismissButton={TextButton({close()},enabled=!working){Text("Cancel")}},confirmButton={
        val w=current
        if(w==null)TextButton(search){Text("Scan again")}
        else if(!working)Button({
            working=true
            scope.launch{
                try{
                    attach(c,model,w,bond){note=it}
                    DirectState.message="Checking connection"
                    open=false
                    model.check()
                    if(!model.services)start()
                }catch(e:TimeoutCancellationException){note="Timed out. Wake the watch and approve pairing, then retry."}
                catch(e:CancellationException){throw e}
                catch(e:Exception){note="Pairing stopped. "+(e.message?:"Close other companion apps and retry.")}
                finally{working=false}
            }
        }){Text("Pair with Orbit")}
    })
}
internal object DirectState{
    var message by mutableStateOf("Ready")
}
