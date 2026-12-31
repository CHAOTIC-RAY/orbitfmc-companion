package tools.fmc.companion

import java.net.URLEncoder
import kotlinx.coroutines.*
import org.json.JSONObject

internal data class SongInfo(val title:String,val artist:String,val album:String,val seconds:Long){
    fun lookup():String{
        val tags=linkedMapOf("track_name" to title,"artist_name" to artist)
        if(album.isNotBlank())tags["album_name"]=album
        if(seconds>0)tags["duration"]=seconds.toString()
        return "https://lrclib.net/api/get?"+tags.entries.joinToString("&"){it.key+"="+URLEncoder.encode(it.value,"UTF-8")}
    }
    fun lyrics(body:String):String{
        val item=JSONObject(body)
        if(!item.optString("trackName").equals(title,true) || !item.optString("artistName").equals(artist,true))return ""
        if(seconds>0 && kotlin.math.abs(item.optDouble("duration",0.0)-seconds)>3.0)return ""
        if(item.isNull("syncedLyrics"))return ""
        return item.optString("syncedLyrics").takeIf{it.length<=65536}.orEmpty()
    }
}
internal class LiveLyrics(private val scope:CoroutineScope){
    private var job:Job?=null
    @Volatile private var current:SongInfo?=null
    @Volatile private var raw=""
    private var retry=0L
    @Synchronized fun read(song:SongInfo?,now:Long):String{
        if(current==song && (song==null || now<retry))return raw
        job?.cancel()
        current=song
        raw=""
        if(song==null)return ""
        retry=Long.MAX_VALUE
        job=scope.launch(Dispatchers.IO){
            var later=false
            val text=try{
                val (code,bytes)=fetch(song.lookup(),timeoutMs=5500,max=262144,headers=listOf("User-Agent" to "Orbit Studio/0.8.1 (https://github.com/CHAOTIC-RAY/orbitfmc-companion)"))
                later=code==429 || code>=500
                if(code==200 && bytes.size<=262144)song.lyrics(bytes.decodeToString())else ""
            }catch(e:CancellationException){throw e}
            catch(_:Exception){later=true;""}
            synchronized(this@LiveLyrics){
                if(isActive && current==song){raw=text;if(later)retry=now+60000}
            }
        }
        return ""
    }
}
