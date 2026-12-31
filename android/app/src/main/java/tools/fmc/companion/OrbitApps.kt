package tools.fmc.companion

import android.content.Context
import android.app.NotificationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.security.*
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import tools.fmc.companion.wire.*

internal data class OrbitItem(val id:String,val v:Long,val asset:String,val size:Int,val digest:String){
    val title get()=if(id=="vela-nav")"OrbitRide · Watch" else asset.substringBeforeLast('-').replace('-',' ')
    fun verify(bytes:ByteArray):ByteArray{
        require(bytes.size==size && MessageDigest.getInstance("SHA-256").digest(bytes).hex()==digest){"Invalid Orbit download"}
        val h=requireNotNull(parseHeader(bytes))
        require(h.kind==0 && h.name==id && h.version==v){"Wrong package"}
        return bytes
    }
    suspend fun fetch(c:Context):ByteArray=withContext(Dispatchers.IO){
        val url=AppUpdate.assets[asset]
        val fromDisk=runCatching{c.assets.open(asset).use{it.readBytes()}}.getOrNull()
        if(fromDisk!=null && fromDisk.size==size) return@withContext verify(fromDisk)
        verify(download(url?:RAW+asset,size+1))
    }
}

internal fun catalog(text:String):List<OrbitItem>{
    require(text.length in 100..24000)
    val data=text.trimEnd().substringBeforeLast('\n')
    val sig=Base64.getDecoder().decode(text.trimEnd().substringAfterLast('\n'))
    val key=KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(OrbitFeed.KEY)))
    require(Signature.getInstance("SHA256withRSA").run{initVerify(key);update(data.toByteArray());verify(sig)}){"Untrusted Orbit catalog"}
    require(data.startsWith("OrbitApps1\n"))
    return data.lines().drop(1).map{
        val f=it.split(' ')
        require(f.size==5 && f[2].matches(Regex("""Orbit-[A-Za-z0-9]+-[0-9]+\.wp2app""")) && f[3].toInt() in 64..1048576)
        OrbitItem(f[0],f[1].toLong(),f[2],f[3].toInt(),f[4])
    }
}

@Composable
fun OrbitSettings(){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var enabled by remember {mutableStateOf(prefs(c).getBoolean("enabled",true) && c.getSystemService(NotificationManager::class.java).areNotificationsEnabled())}
    fun set(on:Boolean){enabled=on;prefs(c).edit().putBoolean("enabled",on).apply();ReleaseJob.schedule(c)}
    val ask=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){set(it)}
    Text("Orbit Studio "+BuildConfig.VERSION_NAME,fontWeight=androidx.compose.ui.text.font.FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
    Text("Installed build "+BuildConfig.VERSION_CODE,color=muted)
    AppUpdate.progress?.let { LinearProgressIndicator(progress={it},modifier=Modifier.fillMaxWidth()) }
    Text(AppUpdate.error?:AppUpdate.status,style=MaterialTheme.typography.bodySmall)
    Row(verticalAlignment=Alignment.CenterVertically){
        Text("Update notifications",Modifier.weight(1f))
        Switch(enabled,{on->if(on && android.os.Build.VERSION.SDK_INT>=33)ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else set(on)})
    }
    Row {
        TextButton({scope.launch{AppUpdate.check()}},enabled=!AppUpdate.checking){
            Text(if(AppUpdate.checking)"Checking…" else "Check for updates")
        }
        AppUpdate.available?.let {
            TextButton({scope.launch{AppUpdate.install(c)}},enabled=AppUpdate.progress==null){Text("Update")}
        }
    }
}

@Composable
fun OrbitWatchUpdates(model:AppModel){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var entries by remember{mutableStateOf(emptyList<OrbitItem>())}
    var message by remember{mutableStateOf("Checking GitHub…")}
    var expanded by remember{mutableStateOf(true)}
    var serial by remember{mutableIntStateOf(0)}
    val loader=model.loader
    LaunchedEffect(serial){
        val name="Orbit-apps.txt"
        val base=withContext(Dispatchers.IO){catalog(c.assets.open(name).bufferedReader().use{it.readText()})}
        entries=base.filterNot{it.id in setOf("orbit-health","orbit-home")}
        message="Checking GitHub…"
        if(serial>0 || AppUpdate.assets.isEmpty())AppUpdate.check()
        try{
            val fromRelease=AppUpdate.assets[name]
            val raw=catalog(http("GET",RAW+name))
            val release=if(fromRelease==null)emptyList() else catalog(http("GET",fromRelease))
            entries=(base+raw+release).filterNot{it.id in setOf("orbit-health","orbit-home")}.groupBy{it.id}.values.map{group->group.maxBy{it.v}}
            message=if(fromRelease==null)"Verified GitHub catalog" else "Verified releases and catalog"
        }catch(e:CancellationException){throw e}
        catch(_:Exception){message="Showing the verified packages included in Studio"}
    }
    val pending=entries.count{row->loader?.apps?.values?.any{it.name==row.id && it.version<row.v}==true}
    Section("Orbit apps",message){
        Row(verticalAlignment=Alignment.CenterVertically){
            TextButton({expanded=!expanded},Modifier.weight(1f)){Text(if(expanded)"Hide apps" else "Show apps (${entries.size})"+if(pending>0)" · $pending updates" else "")}
            TextButton({serial++}){Text("Refresh")}
        }
        if(expanded)entries.filterNot{it.id in setOf("orbit-home","orbit-health")}.forEach { item ->
            val old=loader?.apps?.values?.firstOrNull{it.name==item.id}
            val busy=model.isChecking||model.installing||AppUpdates.progress.isNotEmpty()||AppUpdates.queued.isNotEmpty()
            val action=withBluetooth {scope.launch{AppUpdates.orbit(c,model,item)}}
            HorizontalDivider()
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(item.title)
                    Text(if(old==null)"v${item.v}" else "Installed v${old.version} · Latest v${item.v}",style=MaterialTheme.typography.bodySmall)
                }
                val current=old!=null && old.version>=item.v
                TextButton(action,enabled=!current && !busy && loader?.figos!=true){
                    Text(when{item.id in AppUpdates.progress->"Sending…";current->"Current";loader==null->"Connect";old==null->"Install";else->"Update"})
                }
            }
        }
    }
}
