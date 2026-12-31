package tools.fmc.companion

import android.content.*
import android.graphics.Bitmap
import android.media.*
import android.media.session.*
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*

private fun track(m:MediaMetadata?)=m?.description?.let{"${it.title}\n${it.subtitle}"}.orEmpty()
private fun Context.musicPrefs()=getSharedPreferences("music-options",0)
internal fun timedLines(s:String):List<Pair<Long,String>> {
    val time=Regex("""\[(\d{1,3}):([0-5]\d)(?:[.:](\d{1,3}))?]""")
    return s.lineSequence().flatMap{line->
        val body=line.substringAfterLast(']').trim()
        time.findAll(line).map {
            val (_,mm,ss,ms)=it.groupValues
            mm.toLong()*60000+ss.toLong()*1000+ms.padEnd(3,'0').toLong() to body
        }
    }.sortedBy{it.first}.toList()
}
internal class Music8(scope:CoroutineScope) {
    private val liveText=LiveLyrics(scope)
    private var last=""
    private var image:Bitmap?=null
    private var cover=byteArrayOf()
    private var id=0
    private var source=""
    private var lines=listOf<Pair<Long,String>>()
    fun reply(c:Context,q:ByteArray):ByteArray? {
        if(q.size!=4)return null
        val cmd=q[2].toInt() and 255
        val arg=q[3].toInt() and 255
        if(cmd==8){
            val start=arg*120
            if(start>=cover.size)return null
            return byteArrayOf(77,56,8,id.toByte(),arg.toByte())+cover.copyOfRange(start,minOf(start+120,cover.size))
        }
        val s=orbitSession(c)
        val am=c.getSystemService(AudioManager::class.java)
        val max=am.getStreamMaxVolume(3).coerceAtLeast(1)
        val state=s?.playbackState
        val playing=state?.state==PlaybackState.STATE_PLAYING
        when(cmd){
            1->if(playing)s?.transportControls?.pause() else s?.transportControls?.play()
            2->s?.transportControls?.skipToPrevious()
            3->s?.transportControls?.skipToNext()
            4->if(arg<=100)am.setStreamVolume(3,(max*arg+50)/100,0)
        }
        val m=s?.metadata
        val key=track(m)
        val art=m?.description?.iconBitmap
        if(last!=key || image!==art && (image==null || art==null || image?.sameAs(art)==false)){
            last=key;image=art
            cover=byteArrayOf()
            if(art!=null)runCatching {
                val scaled=Bitmap.createScaledBitmap(art,32,32,true)
                val bitmap=if(scaled.config==Bitmap.Config.HARDWARE)scaled.copy(Bitmap.Config.ARGB_8888,false) else scaled
                val data=ByteArray(2048)
                repeat(1024){i->
                    val v=bitmap.getPixel(i%32,i/32)
                    val rgb=((v ushr 9) and 0x7800) or ((v ushr 6) and 0x3e0) or ((v ushr 4) and 15)
                    data[2*i]=rgb.toByte();data[2*i+1]=(rgb ushr 8).toByte()
                }
                cover=data;id=id%255+1
            }
        }
        val prefs=c.musicPrefs()
        val local=if(key.isNotBlank() && key==prefs.getString("song",null))prefs.getString("lrc","").orEmpty() else ""
        val titleText=m?.getString(MediaMetadata.METADATA_KEY_TITLE)?:m?.description?.title?.toString().orEmpty()
        val artistText=m?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:m?.description?.subtitle?.toString().orEmpty()
        val album=m?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val length=(m?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0)/1000
        val lookup=if(local.isBlank() && prefs.getBoolean("lyrics",false) && titleText.isNotBlank() && artistText.isNotBlank())
            SongInfo(titleText,artistText,album,length) else null
        val online=liveText.read(lookup,SystemClock.elapsedRealtime())
        val raw=local.ifBlank{online}
        if(raw!=source){source=raw;lines=timedLines(raw)}
        val pos=state?.let{it.position+if(playing && it.lastPositionUpdateTime>0)((SystemClock.elapsedRealtime()-it.lastPositionUpdateTime)*it.playbackSpeed).toLong() else 0L}?:0L
        fun txt(v:CharSequence?,n:Int)=v?.toString().orEmpty().map{if(it in ' '..'~')it else ' '}.joinToString("").take(n).toByteArray()
        val title=txt(m?.description?.title?:if(s==null)"Open Spotify" else "Now playing",34)
        val artist=txt(m?.description?.subtitle,28)
        val line=txt(lines.lastOrNull{it.first<=pos}?.second,54)
        return byteArrayOf(77,56,0,if(playing)1 else 0,(am.getStreamVolume(3)*100/max).toByte(),
            if(prefs.getBoolean("back",false))1 else 0,if(cover.isEmpty())0 else id.toByte(),title.size.toByte(),artist.size.toByte())+title+artist+line
    }
}
@Composable internal fun MusicOptions(c:Context,s:MediaController?,tick:Long,model:AppModel){
    val p=c.musicPrefs()
    var back by remember{mutableStateOf(p.getBoolean("back",false))}
    val am=c.getSystemService(AudioManager::class.java)
    val max=am.getStreamMaxVolume(3).coerceAtLeast(1)
    var drag by remember{mutableStateOf<Float?>(null)}
    val volume=remember(tick){am.getStreamVolume(3).toFloat()}
    Slider(drag?:volume,{drag=it;runCatching{am.setStreamVolume(3,it.toInt(),0)}},valueRange=0f..max.toFloat(),onValueChangeFinished={drag=null})
    Row(verticalAlignment=Alignment.CenterVertically){
        Text("Double press to exit Music",Modifier.weight(1f))
        Switch(back,{back=it;p.edit().putBoolean("back",it).apply()})
    }
    var lyrics by remember{mutableStateOf(p.getBoolean("lyrics",false))}
    val id=model.loader?.watchId
    var auto by remember{mutableStateOf(p.getString("auto",null))}
    val ready=id!=null && model.loader?.apps?.values?.any{it.name=="vela-nav" && it.version>=5}==true
    Row(verticalAlignment=Alignment.CenterVertically){
        Text("Live lyrics",Modifier.weight(1f))
        Switch(lyrics,{lyrics=it;p.edit().putBoolean("lyrics",it).apply()})
    }
    Text("Look up timed lines on LRCLIB using title, artist, album and duration. No Spotify login or lyric files needed.",color=muted)
    Row(verticalAlignment=Alignment.CenterVertically){
        Text("Open Now Playing",Modifier.weight(1f))
        Switch(auto!=null && (auto==id || id==null),{auto=if(it)id else null;p.edit().putString("auto",auto).apply()},enabled=ready||auto!=null)
    }
    Text("From the clock on Orbit 05 with Vela Nav 5 installed. Check watch after updating.",color=muted)
    var key by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf("")}
    var note by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->
        if(u!=null)scope.launch{
            note=withContext(Dispatchers.IO){runCatching{
                val buf=CharArray(65537)
                val text=requireNotNull(c.contentResolver.openInputStream(u)).bufferedReader().use{r->
                    var n=0
                    while(n<buf.size){val k=r.read(buf,n,buf.size-n);if(k<=0)break;n+=k}
                    require(n<buf.size);String(buf,0,n)
                }
                require(key.isNotBlank() && timedLines(text).isNotEmpty())
                p.edit().putString("song",key).putString("lrc",text).apply()
                "Synced to "+key.substringBefore('\n')
            }.getOrDefault("Choose timed LRC text under 64K characters")}
        }
    }
    TextButton({key=track(s?.metadata);pick.launch(arrayOf("*/*"))},enabled=s?.metadata!=null){Text("Import timed lyrics for this track")}
    if(note.isNotEmpty())Text(note)
}
