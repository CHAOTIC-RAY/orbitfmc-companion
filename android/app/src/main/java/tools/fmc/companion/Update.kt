package tools.fmc.companion

import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File
import java.net.URL
import org.json.JSONArray

internal const val REPO="CHAOTIC-RAY/orbitfmc-companion"
internal const val RAW="https://raw.githubusercontent.com/$REPO/main/orbit/apps/"
internal const val GIT="https://github.com/$REPO/releases/download/"
internal fun prefs(c:Context)=c.getSharedPreferences("orbit-releases",Context.MODE_PRIVATE)

internal object AppUpdate {
    data class Release(val code:Int,val name:String,val apk:String,val patch:StudioPatch?=null)
    var available by mutableStateOf<Release?>(null)
        private set
    var progress by mutableStateOf<Float?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var checking by mutableStateOf(false)
    var status by mutableStateOf("Studio "+BuildConfig.VERSION_NAME)
    var assets by mutableStateOf<Map<String,String>>(emptyMap())
    private val pattern=Regex("""Orbit-Studio-([0-9]+\.[0-9]+\.[0-9]+)-(\d+)\.apk""")
    fun newest(urls:Collection<String>,current:Int):Release?=urls.mapNotNull { u ->
        if(!u.startsWith(GIT))return@mapNotNull null
        val m=pattern.matchEntire(u.substringAfterLast('/'))?:return@mapNotNull null
        val code=m.groupValues[2].toIntOrNull()?:return@mapNotNull null
        if(code<=current)null else Release(code,m.groupValues[1],u)
    }.maxByOrNull{it.code}

    suspend fun check() {
        if(checking)return
        checking=true
        error=null
        try {
            val fallback=try{
                val (code,body)=fetch(UPDATES+"latest.txt",max=512)
                if(code==200) StudioPatch.parse(body.decodeToString()) else null
            }catch(e:CancellationException){throw e}catch(_:Exception){null}
            val list=try{JSONArray(http("GET","https://api.github.com/repos/$REPO/releases?per_page=30"))}
                catch(e:CancellationException){throw e}catch(e:Exception){if(fallback==null)throw e else JSONArray()}
            val found=linkedMapOf<String,String>()
            for(i in 0 until list.length()){
                val r=list.getJSONObject(i)
                if(r.optBoolean("draft")||r.optBoolean("prerelease"))continue
                val a=r.getJSONArray("assets")
                for(j in 0 until a.length()){
                    val url=a.getJSONObject(j).getString("browser_download_url")
                    if(url.startsWith(GIT))found.putIfAbsent(url.substringAfterLast('/'),url)
                }
            }
            assets=found
            available=newest(found.values,BuildConfig.VERSION_CODE)
            if(fallback!=null && fallback.code>(available?.code?:BuildConfig.VERSION_CODE)){
                available=Release(fallback.code,fallback.version,UPDATES+fallback.sha+".gz",fallback)
            }
            status=when {
                available!=null -> "Studio "+available!!.name+" available"
                fallback==null && newest(found.values,0)==null -> "No signed Studio build found on GitHub"
                else -> "Studio "+BuildConfig.VERSION_NAME+" is up to date"
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){status="GitHub check failed";error=e.message}
        finally {checking=false}
    }

    suspend fun install(context:Context) {
        val r=available?:return
        if(progress!=null)return
        error=null
        if(!context.packageManager.canRequestPackageInstalls()){
            error="Allow installs from Orbit Studio, then tap Update again."
            runCatching {context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+context.packageName)))}
            return
        }
        progress=0f
        try{
            val file=withContext(Dispatchers.IO){
                val dir=File(context.cacheDir,"updates").apply{mkdirs()}
                val tmp=File(dir,"Studio.apk")
                if(r.patch!=null){
                    val (code,bytes)=fetch(r.apk,timeoutMs=45000,max=r.patch.length)
                    require(code==200){"Could not download Studio update"}
                    progress=.65f
                    r.patch.rebuild(bytes,tmp){context.assets.open(it)}
                    progress=.95f
                }else{
                val conn=URL(r.apk).openConnection().apply{connectTimeout=12000;readTimeout=45000}
                val length=conn.contentLengthLong
                require(length<=120000000)
                conn.getInputStream().use { input ->
                    tmp.outputStream().use {out->
                        val buf=ByteArray(65536)
                        var count=0
                        while(true){
                            ensureActive()
                            val n=input.read(buf)
                            if(n<0)break
                            count+=n
                            require(count<=120000000)
                            out.write(buf,0,n)
                            if(length>0)progress=count.toFloat()/length
                        }
                        require(length<0||length==count.toLong())
                    }
                }
                }
                val pm=context.packageManager
                val flags=PackageManager.GET_SIGNING_CERTIFICATES
                val info=requireNotNull(pm.getPackageArchiveInfo(tmp.path,flags)){"Invalid APK"}
                val own=pm.getPackageInfo(context.packageName,flags)
                require(info.packageName==context.packageName && info.longVersionCode==r.code.toLong() &&
                    info.longVersionCode>own.longVersionCode && info.versionName==r.name &&
                    requireNotNull(info.signingInfo).apkContentsSigners.toSet()==requireNotNull(own.signingInfo).apkContentsSigners.toSet()){"Studio signature or version mismatch"}
                tmp
            }
            val uri=FileProvider.getUriForFile(context,context.packageName+".updates",file)
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }catch(e:CancellationException){throw e}
        catch(e:Exception){error=e.message?:"Download failed"}
        finally {progress=null}
    }
}

class ReleaseJob:JobService(){
    companion object {
        private const val ID=50831
        fun schedule(c:Context) {
            // A rejected background job must never prevent Application.onCreate.
            try {
                val scheduler=c.getSystemService(JobScheduler::class.java) ?: return
                if(!prefs(c).getBoolean("enabled",true)){
                    scheduler.cancel(ID)
                    return
                }
                if(scheduler.getPendingJob(ID)!=null)return
                val job=JobInfo.Builder(ID,ComponentName(c,ReleaseJob::class.java))
                    .setPersisted(true)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(12*3600000L)
                    .build()
                if(scheduler.schedule(job)!=JobScheduler.RESULT_SUCCESS)
                    android.util.Log.w("OrbitUpdates","Background checks unavailable")
            } catch(e:RuntimeException) {
                android.util.Log.w("OrbitUpdates","Background checks unavailable",e)
            }
        }
    }
    private var job:Job?=null
    override fun onStartJob(params:JobParameters):Boolean{
        job=CoroutineScope(Dispatchers.Main).launch {
            try {
                AppUpdate.check()
                val r=AppUpdate.available
                val p=prefs(this@ReleaseJob)
                if(r!=null && p.getBoolean("enabled",true) && p.getInt("notified",0)<r.code){
                    val nm=getSystemService(NotificationManager::class.java)
                    if(nm.areNotificationsEnabled()){
                        nm.createNotificationChannel(NotificationChannel("studio","Orbit updates",NotificationManager.IMPORTANCE_DEFAULT))
                        val intent=PendingIntent.getActivity(this@ReleaseJob,0,Intent(this@ReleaseJob,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
                        nm.notify(50831,Notification.Builder(this@ReleaseJob,"studio").setSmallIcon(R.drawable.ic_watch)
                            .setContentTitle("Orbit Studio "+r.name+" available").setContentText("Open My Watch → Software Update to install.")
                            .setContentIntent(intent).setAutoCancel(true).build())
                        p.edit().putInt("notified",r.code).apply()
                    }
                }
            }catch(_:SecurityException){}finally{if(isActive)jobFinished(params,false)}
        }
        return true
    }
    override fun onStopJob(params:JobParameters):Boolean{job?.cancel();return true}
}
