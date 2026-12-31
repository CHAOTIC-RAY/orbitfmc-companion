package tools.fmc.companion.wire

import kotlin.test.*
import java.io.*
import java.util.zip.*

class OrbitZipTest {
    private fun digits(n:Int):IntArray {
        val mask=listOf(63,6,91,79,102,109,125,7,127,111)[n]
        return IntArray(68*90){ i ->
            val x=i%68
            val y=i/68
            val segment=when {
                x in 13..54 && y in 4..11 -> 1
                x in 13..54 && y in 41..48 -> 64
                x in 13..54 && y in 78..85 -> 8
                x in 7..14 && y in 10..43 -> 32
                x in 7..14 && y in 46..79 -> 16
                x in 53..60 && y in 10..43 -> 2
                x in 53..60 && y in 46..79 -> 4
                else -> 0
            }
            if(mask and segment != 0) -1 else 0
        }
    }
    @Test fun dial() {
        val bg=IntArray(466*466){ if(it%466 in 227..239 && (it/466 in 211..223 || it/466 in 243..255)) -1 else 0x10213c }
        val b=OrbitZip.create("Orbit",188,IntArray(270*270){0x10213c},bg,List(10){digits(it)})
        assertEquals(12,parseBin(b).resources.size)
        assertEquals("Orbit",faceName(b))
        assertContentEquals(b,OrbitZip.unpack(OrbitZip.pack(b).inputStream()))
        System.getenv("ORBIT_DIAL")?.let {File(it).writeBytes(b)}
        b[b.size-40]=b[b.size-40].inc()
        assertFails {OrbitZip.validate(b)}
    }
    @Test fun unsafeArchives() {
        for (names in listOf(listOf("../a.bin"),listOf("a.bin","b.bin"),listOf("empty"),listOf("big.bin"))) {
            val out=ByteArrayOutputStream()
            ZipOutputStream(out).use { z -> for(n in names) {
                z.putNextEntry(ZipEntry(n))
                if(n=="big.bin") z.write(ByteArray(4194305))
                z.closeEntry()
            }}
            assertFails {OrbitZip.unpack(out.toByteArray().inputStream())}
        }
    }
}
