@file:Suppress("MissingPermission")
package tools.fmc.companion

import android.Manifest
import android.bluetooth.*
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

internal fun callMatch(watch:String?,name:String?,classic:Boolean):Boolean {
    if(watch==null || name==null || !classic || !compatible(watch,false))return false
    return name.equals(watch,true) || name.equals("$watch Call",true) || name.equals("$watch Calls",true)
}

@Composable internal fun WatchCalls(name:String?,tick:Long,model:AppModel,start:()->Unit){
    val c=LocalContext.current
    val allowed=granted(c,Manifest.permission.BLUETOOTH_CONNECT)
    val adapter=c.getSystemService(BluetoothManager::class.java).adapter
    var profile by remember{mutableStateOf<BluetoothProfile?>(null)}
    var expanded by remember{mutableStateOf(false)}
    val enabled=allowed && runCatching{adapter?.isEnabled==true}.getOrDefault(false)
    DisposableEffect(enabled,adapter){
        var disposed=false
        val listener=object:BluetoothProfile.ServiceListener{
            override fun onServiceConnected(type:Int,p:BluetoothProfile){
                if(disposed)runCatching{adapter?.closeProfileProxy(type,p)} else profile=p
            }
            override fun onServiceDisconnected(type:Int){profile=null}
        }
        if(enabled)runCatching{adapter?.getProfileProxy(c.applicationContext,listener,BluetoothProfile.HEADSET)}
        onDispose{
            disposed=true
            profile?.let{runCatching{adapter?.closeProfileProxy(BluetoothProfile.HEADSET,it)}}
            profile=null
        }
    }
    val status=remember(tick,profile,name,enabled){
        runCatching{
            fun matches(d:BluetoothDevice)=callMatch(name,d.name,d.type==BluetoothDevice.DEVICE_TYPE_CLASSIC || d.type==BluetoothDevice.DEVICE_TYPE_DUAL)
            when{
                !allowed->"Allow Nearby devices"
                !enabled->"Bluetooth is off"
                name==null->"Pair the watch first"
                profile?.connectedDevices?.any{callMatch(name,it.name,true)}==true->"Call audio connected · $name"
                adapter?.bondedDevices?.any(::matches)==true->"Paired · Call audio unconfirmed"
                else->"Set up the Bluetooth calls connection"
            }
        }.getOrDefault("Check Android Bluetooth settings")
    }
    val prefs=Ride.settings(c)
    var selected by remember{mutableStateOf(prefs.getString("ring",null))}
    val id=model.loader?.watchId
    val ready=id!=null && model.loader?.apps?.values?.any{it.name=="vela-nav" && it.version>=5}==true
    val on=selected!=null && (id==null || selected==id)
    val setup=withBluetooth{c.openOrbit(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}
    Tile("Watch calls",status,Modifier.fillMaxWidth(),{expanded=!expanded}){
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            Text("Incoming call screen",Modifier.weight(1f))
            Switch(on,{value->
                selected=if(value)id else null
                prefs.edit().putString("ring",selected).apply()
                if(value && !model.services)start()
            },enabled=ready||on)
        }
        if(!ready)Text("Check watch and install Vela Nav 5 for the optional call screen.",color=muted)
        if(on || expanded)Text("Orbit 05 uses the Vela screen for incoming calls. Answer and decline require notification access and compatible English phone buttons. Only enable on a trusted watch. Call audio uses Android Bluetooth.",color=muted)
        if(on && !osAllows(c,"media"))TextButton({c.openOrbit(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Notification access")}
        if(expanded)Text("Enable Bluetooth calls on the watch. In Android Bluetooth, select the matching watch for calls, approve pairing and enable Phone calls. Test with an incoming call. Use the watch Phone app to dial.",color=muted)
        Row{
            TextButton(setup){Text("Bluetooth settings")}
            TextButton({expanded=!expanded}){Text(if(expanded)"Hide" else "Setup steps")}
        }
    }
}

internal fun callAction(label:String)=when(label.trim().lowercase()){
    "answer","accept","answer call"->1
    "decline","reject","decline call","reject call"->2
    else->0
}
internal data class RingActions(val id:String,val answer:android.app.PendingIntent,val decline:android.app.PendingIntent)
internal class WatchRing {
    private var visible:RingActions?=null
    private var nonce=ByteArray(0)
    private var used=false
    private var generation=0
    @Synchronized fun poll(c:android.content.Context,id:String):RideDrive? {
        val next=if(Ride.settings(c).getString("ring",null)==id) NotificationWatcher.ringing(c) else null
        if(next!=visible){
            visible=next
            nonce=java.security.SecureRandom().generateSeed(8)
            used=false
            generation++
        }
        return if(next==null)null else RideDrive("ring-$generation",RideCue("Incoming call",0),ring=nonce)
    }
    @Synchronized fun tap(c:android.content.Context,id:String,data:ByteArray){
        val before=visible?:return
        if(used || Ride.settings(c).getString("ring",null)!=id || !validTap(data,nonce))return
        if(NotificationWatcher.ringing(c)!=before)return
        used=true
        runCatching{(if(data[2].toInt()==1)before.answer else before.decline).send()}
    }
}
internal fun validTap(data:ByteArray,nonce:ByteArray)=nonce.size==8 && data.size==11 &&
    data[0].toInt()==67 && data[1].toInt()==56 && data[2].toInt() in 1..2 &&
    data.copyOfRange(3,11).contentEquals(nonce)
