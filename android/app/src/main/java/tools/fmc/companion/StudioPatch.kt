package tools.fmc.companion

import java.io.*
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

internal const val UPDATES="https://raw.githubusercontent.com/$REPO/main/orbit/studio/"
internal data class StudioPatch(val version:String,val code:Int,val sha:String,val length:Int){
    companion object {
        fun parse(line:String):StudioPatch{
            val m=requireNotNull(Regex("""OrbitUpdate1 ([0-9]+\.[0-9]+\.[0-9]+) ([1-9][0-9]{0,8}) ([a-f0-9]{64}) ([0-9]{1,8})""").matchEntire(line.trim()))
            val (_,version,code,sha,length)=m.groupValues
            return StudioPatch(version,code.toInt(),sha,length.toInt().also{require(it in 1..12000000)})
        }
    }
    // Copy only the two known assets from this installation. The final package still
    // passes the same Android signer, version and package checks as a full release.
    fun rebuild(payload:ByteArray,file:File,asset:(String)->InputStream){
        require(payload.size==length)
        val hash=MessageDigest.getInstance("SHA-256")
        DataInputStream(GZIPInputStream(payload.inputStream())).use{src->
            java.security.DigestOutputStream(file.outputStream().buffered(),hash).use{out->
                val buf=ByteArray(65536)
                fun copy(input:InputStream,n:Int){
                    var left=n
                    while(left>0){
                        val got=input.read(buf,0,minOf(left,buf.size))
                        require(got>0){"Incomplete Studio update"}
                        out.write(buf,0,got);left-=got
                    }
                }
                for(path in listOf("orbit-wp2.bin","wp2-restore.bin",null)){
                    copy(src,src.readInt().also{require(it in 0..16000000)})
                    if(path!=null)asset(path).use{stream->
                        copy(stream,if(path=="orbit-wp2.bin")57197640 else 1320448)
                        require(stream.read()==-1)
                    }
                }
                require(src.read()==-1)
            }
        }
        require(hash.digest().joinToString(""){"%02x".format(it.toInt() and 255)}==sha){"Update does not match installed firmware assets. Download the full APK."}
    }
}
