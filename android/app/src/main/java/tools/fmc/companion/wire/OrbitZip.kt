package tools.fmc.companion.wire

import java.io.*
import java.util.zip.*

object OrbitZip {
    private const val LIMIT = 4194304
    fun validate(b: ByteArray): ByteArray {
        require(b.size in 75..LIMIT)
        val end = 39 + b.le16(37)
        require(end <= b.size-36 && b.le32(24)==(b.size-36).toLong() && b.le32(28)==(b.size-36-end).toLong())
        require(b.le32(0)==rawCRC32(b.copyOfRange(4,end)) &&
            b.le32(32)==rawCRC32(b.copyOfRange(end,b.size-36))) { "Face checksum failed" }
        require(checkFace(b)==FaceVerdict.Ok && parseBin(b).screens.any { it.tag==0x21 }) { "Unsupported dial" }
        return b
    }

    fun pack(b: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use {
            it.putNextEntry(ZipEntry("face.wfc"))
            it.write(validate(b))
            it.closeEntry()
        }
    }.toByteArray()

    fun unpack(input: InputStream): ByteArray = read(input).let { require(it.second==null); requireNotNull(it.first) }
    fun read(input:InputStream):Pair<ByteArray?,ByteArray?> {
        var photo:ByteArray?=null
        val names=mutableSetOf<String>()
        var found: ByteArray? = null
        var left = LIMIT
        val buf = ByteArray(8192)
        ZipInputStream(input).use { z ->
            var count=0
            while (true) {
                val e=z.nextEntry ?: break
                require(++count<=32 && !e.name.startsWith("/") && '\\' !in e.name && ".." !in e.name.split('/'))
                require(names.add(e.name))
                val background=e.name=="assets/background_photo.png"
                val isFace=!e.isDirectory && e.name.substringAfterLast('.').lowercase() in setOf("bin","wfc","wfdl")
                require(!isFace || found==null) { "Select a ZIP with just one dial" }
                val out=ByteArrayOutputStream()
                while (true) {
                    val n=z.read(buf)
                    if (n<0) break
                    left-=n
                    require(left>=0) { "ZIP exceeds 4 MiB" }
                    if (isFace || background) out.write(buf,0,n)
                }
                if(background) photo=out.toByteArray()
                if (isFace) found=out.toByteArray()
            }
        }
        val bin=requireNotNull(found){"Missing compiled dial or FMC project"}
        if(bin.size in 17..65536 && String(bin,0,4,Charsets.US_ASCII)=="FMC2")
            return bin.copyOfRange(16,bin.size) to requireNotNull(photo){"FMC project requires a photo background"}
        return validate(bin) to null
    }

    private fun pixels(p:IntArray,w:Int,h:Int,alpha:Boolean=false):FaceResource {
        require(p.size==w*h)
        val raw=ByteArray(p.size * if(alpha) 3 else 2)
        var i=0
        for (v in p) {
            val c=((v ushr 8) and 0xf800) or ((v ushr 5) and 0x7e0) or ((v ushr 3) and 31)
            raw[i++]=c.toByte()
            raw[i++]=(c ushr 8).toByte()
            if(alpha) raw[i++]=(v ushr 24).toByte()
        }
        return FaceResource(if(alpha) 5 else 4,w,h,lz4Compress(raw))
    }

    fun stackedY(top:Int,i:Int)=(top-107).coerceIn(42,120)+154*(i/2)
    val positions=listOf(85,153,245,313)
    fun create(name:String,top:Int,preview:IntArray,bg:IntArray,digits:List<IntArray>,stacked:Boolean=false):ByteArray {
        require(name.matches(Regex("[a-zA-Z0-9 _-]{1,15}")) && name.isNotBlank() && top in 80..296 && digits.size==10)
        val res=mutableListOf(pixels(preview,270,270),pixels(bg,466,466))
        digits.forEach {res.add(if(stacked)pixels(it,150,150,true) else pixels(it,68,90,true))}
        fun group(t:Int,vararg nodes:FaceNode)=FaceNode(t).apply{subs=nodes.toList()}
        val thumb=group(0x28,FaceNode(8).apply{prefix=ByteArray(5);images=listOf(0);refType=1})
        val base=group(0x30,FaceNode(1).apply{
            x=0;y=0;meta=byteArrayOf(-46,1,-46,1).copyOf(14);images=listOf(1);refType=1
        })
        val numbers=listOf(8,9,12,13).mapIndexed { i,code ->
            group(0x60,FaceNode(1).apply{
                x=if(stacked) 81+154*(i%2) else positions[i];y=if(stacked) stackedY(top,i) else top;meta=ByteArray(14).also{it[9]=code.toByte()}
                refType=0x61;images=(2..11).toList()
            },FaceNode(0x40).apply{hex=byteArrayOf(-127)})
        }
        return validate(buildBin(FaceBin(name.toByteArray(),listOf(group(0x21,thumb,base,*numbers.toTypedArray())),res)))
    }
}
