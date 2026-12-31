package tools.fmc.companion

import android.content.Context
import java.io.*
import java.net.URL
import java.security.*
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.net.ssl.HttpsURLConnection

data class OrbitBuild(val number:Int,val size:Int,val sha:String) {
    val title get()="Orbit "+number.toString().padStart(2,'0')
}
data class OrbitSelection(val build:OrbitBuild,val source:String)

internal object OrbitFeed {
    internal const val KEY="MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEArbnCKXTPjlEFC18VhzYPXGncqc+tOTzeT86D9EFgw8ILLurhbrPPN1/IsestshV7ZTHE2zK6simyNoG1cYPONdGaYcZwt1c2xxzto0gyA5xA7jV0Tpdkju/4P54hj80L0qCJbUfOa9sqqyKmbMyduyDdOMx62GZij0NkD1l+jxt1DOPjKykos0LThB+p4t6LW2kzGosdFFBaJQeHAdzN/jb/NBgpLwuCbAFOcQzyUeuzJoGFOR+FJD89hcsDcadt7sckX/nP+SCyH/mWI1dDDGwn23gorkMYNJcWIDlsuk7QK0lMx1G5kETxatmf4+X+9J3OgsIgMbqdXfxrynMUGGj/Xlky6tmEe0unRVmDbgZoflqU8tbl9HC7Wy1gF++PvaeLae1D1+N7o5cKqj3jDEMBr6GxIJougSRgXLxadjkTBO0Zi9/q84nXPAFZCaAvAfpTnQLc3irLD9q5XxZcawAledWRtUcS2O2ZjMFmgkD5zQCYMbFKbo+QknsK8haVAgMBAAE="
    private const val REPO="CHAOTIC-RAY/orbitfmc-companion"
    val included=OrbitBuild(5,OrbitImage.SIZE,OrbitImage.SHA)

    fun verify(text:String):OrbitBuild {
        val parts=text.trimEnd().split('\n')
        require(parts.size==2 && text.length<=2048){"Unexpected update response"}
        val key=KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(KEY)))
        val verifier=Signature.getInstance("SHA256withRSA")
        verifier.initVerify(key)
        verifier.update(parts[0].toByteArray())
        require(verifier.verify(Base64.getDecoder().decode(parts[1]))){"Orbit signature failed"}
        val f=parts[0].split(' ')
        require(f.size==6 && f.take(3)==listOf("WP2","1.0.0.73","54")){"Incompatible firmware"}
        val b=OrbitBuild(f[3].toInt(),f[4].toInt(),f[5])
        require(b.number>=included.number && b.size in 55000000..62000000 && b.sha.matches(Regex("[0-9a-f]{64}")))
        require(b.number!=included.number || b==included)
        return b
    }

    private fun <T> get(url:String,block:(InputStream)->T):T {
        val c=URL(url).openConnection() as HttpsURLConnection
        c.useCaches=false
        c.connectTimeout=8000
        c.readTimeout=25000
        c.setRequestProperty("Accept-Encoding","identity")
        try {
            if(c.responseCode!=200)throw IOException("GitHub returned ${c.responseCode}")
            return c.inputStream.use(block)
        } finally { c.disconnect() }
    }

    private fun local(ctx:Context,b:OrbitBuild)=File(ctx.filesDir,"orbit-${b.sha}.bin")
    fun read(ctx:Context,b:OrbitBuild):ByteArray {
        val file=if(b==included)ctx.assets.open("orbit-wp2.bin") else local(ctx,b).inputStream()
        return file.use{OrbitImage.checked(it,b)}
    }

    fun latest(ctx:Context):OrbitSelection {
        val prefs=ctx.getSharedPreferences("orbit-updates",Context.MODE_PRIVATE)
        val old=prefs.getString("verified",null)?.let(::verify)?:included
        val text=try {
            get("https://raw.githubusercontent.com/$REPO/main/orbit/wp2.txt"){stream ->
                val bytes=ByteArrayOutputStream()
                while(true){
                    val n=stream.read()
                    if(n<0)break
                    require(bytes.size()<2048){"Update record too large"}
                    bytes.write(n)
                }
                bytes.toString("UTF-8")
            }
        }catch(e:IOException){
            read(ctx,old)
            return OrbitSelection(old,"Offline copy. Could not check for newer releases.")
        }
        val b=verify(text)
        require(b.number>old.number || b==old){"Outdated release record. Retry later."}
        if(b!=included && !local(ctx,b).isFile){
            val temp=File.createTempFile("orbit-",".part",ctx.filesDir)
            try{
                get("https://github.com/$REPO/releases/download/orbit-${b.number}/Orbit-${b.number}-Watch-Pro-2.bin"){
                    temp.writeBytes(OrbitImage.checked(it,b))
                }
                check(temp.renameTo(local(ctx,b))){"Unable to store update"}
            }finally{temp.delete()}
        }
        read(ctx,b)
        check(prefs.edit().putString("verified",text).commit())
        if(old!=included && old!=b)local(ctx,old).delete()
        return OrbitSelection(b,"Latest signed release checked on GitHub.")
    }
}
