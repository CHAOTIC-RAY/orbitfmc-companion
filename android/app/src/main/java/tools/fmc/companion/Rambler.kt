package tools.fmc.companion

import android.content.*
import android.media.MediaPlayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tools.fmc.companion.wire.*

internal class ClipReceiver {
    private var id=-1L
    private var blocks=0
    private var next=0
    private var pcm=ShortArray(0)
    private var complete=false
    fun receive(m:ByteArray,save:(ByteArray)->Unit):ByteArray? {
        if(m.size !in listOf(8,128)||m.u8(0)!=82||m.u8(1)!=50)return null
        val token=m.le32(2)
        val n=m.le16(6)
        if(m.size==8){
            if(n !in 1..2048)return null
            id=token;blocks=n;next=0;pcm=ShortArray(n*234);complete=false
        } else {
            if(token!=id)return null
            if(n==next && next<blocks){
                val decoded=decodeAdpcm(m.copyOfRange(8,128))?:return null
                decoded.copyInto(pcm,next*234)
                next++
                if(next<blocks && next%4!=0)return null
            }
            if(next==blocks&&!complete){
                save(wavPcm16(pcm))
                complete=true;pcm=ShortArray(0)
            }
        }
        return "A2".toByteArray()+m.copyOfRange(2,6)+byteArrayOf(next.toByte(),(next shr 8).toByte())
    }
}
private fun Context.voiceDir()=File(filesDir,"rambler").apply{mkdirs()}
private fun File.transcript()=File(parentFile,"$nameWithoutExtension.txt")
private val speechLock=Mutex()
private val work=CoroutineScope(Dispatchers.IO+SupervisorJob())
private val busy=java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
internal fun saveRecording(c:Context,wav:ByteArray) {
    val dir=c.voiceDir()
    val file=File(dir,"Rambler-"+System.currentTimeMillis()+".wav")
    val tmp=File(dir,"sync.tmp")
    FileOutputStream(tmp).use{it.write(wav);it.fd.sync()}
    check(tmp.renameTo(file))
    recognizeClip(c.applicationContext,file)
}
private fun recognizeClip(c:Context,file:File){
    if(!busy.add(file.path))return
    work.launch {
        try{
            speechLock.withLock{
                val text=withTimeout(90000){DeviceSpeech(c).recognize(file.readBytes())}
                if(file.exists() && text.isNotBlank())file.transcript().writeText(text)
            }
        }catch(e:CancellationException){throw e}
        catch(_:Exception){}finally{busy.remove(file.path)}
    }
}
@Composable internal fun RamblerInbox(){
    val c=LocalContext.current
    val tick=Tick()
    val files=remember(tick){c.voiceDir().listFiles()?.filter{it.extension=="wav"}?.sortedByDescending{it.name}.orEmpty()}
    var player by remember{mutableStateOf<MediaPlayer?>(null)}
    var deleting by remember{mutableStateOf<File?>(null)}
    DisposableEffect(Unit){onDispose{player?.release()}}
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        item{Tile("Rambler","Tap Sync on the watch with the bridge running. Audio stays on this phone. Automatic transcription needs Android 13+ and a downloaded speech language.",Modifier.fillMaxWidth()){
            if(files.isEmpty())Text("No recordings yet",color=muted)
        }}
        items(files,key={it.name}){file->
            val text=remember(tick,file){runCatching{file.transcript().readText()}.getOrDefault("")}
            val running=busy.contains(file.path)
            Tile(DateFormat.getDateTimeInstance(2,3).format(Date(file.lastModified())),text.ifBlank{if(running)"Transcribing…" else "Audio saved · No transcript"},Modifier.fillMaxWidth()){
                Row{
                    TextButton({
                        player?.release()
                        player=runCatching{MediaPlayer().apply{
                            setDataSource(file.path);prepare()
                            setOnCompletionListener{it.release();player=null}
                            start()
                        }}.getOrNull()
                    }){Text("Play")}
                    if(player!=null)TextButton({player?.release();player=null}){Text("Stop")}
                    TextButton({
                        val uri=FileProvider.getUriForFile(c,c.packageName+".updates",file)
                        c.openOrbit(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("audio/wav").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),"Share recording"))
                    }){Text("Share WAV")}
                }
                Row{
                    if(text.isNotBlank()){
                        TextButton({c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Rambler",text))}){Text("Copy")}
                        TextButton({c.openOrbit(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Share text"))}){Text("Share text")}
                    }else TextButton({recognizeClip(c.applicationContext,file)},enabled=!running){Text("Retry transcription")}
                    TextButton({deleting=file},enabled=!running){Text("Delete")}
                }
            }
        }
    }
    deleting?.let{file-> AlertDialog(onDismissRequest={deleting=null},title={Text("Delete recording and transcript?")},
        confirmButton={TextButton({player?.release();player=null;file.delete();file.transcript().delete();deleting=null}){Text("Delete")}},
        dismissButton={TextButton({deleting=null}){Text("Cancel")}})}
}
