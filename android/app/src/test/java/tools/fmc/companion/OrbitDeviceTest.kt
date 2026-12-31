package tools.fmc.companion
import org.junit.Assert.*
import org.junit.Test
class OrbitDeviceTest {
    @Test fun snapshot(){
        val bytes="O1H".toByteArray()+byteArrayOf(1,2,3,4,0x2c,1,0,0,-120,19,0,0,-60,45)
        assertEquals(Snapshot(300,5000,196,45),decodeSnapshot(bytes))
        bytes[16]=-1
        assertEquals(-1,decodeSnapshot(bytes)?.battery)
    }
    @Test fun malformed(){
        val bytes="O1H".toByteArray()+ByteArray(14)
        for(i in 0..16)assertNull(decodeSnapshot(bytes.copyOf(i)))
        assertNull(decodeSnapshot(bytes+0))
        bytes[16]=101
        assertNull(decodeSnapshot(bytes))
        bytes[16]=70
        bytes[2]=86
        assertNull(decodeSnapshot(bytes))
    }
    @Test fun spotify(){
        val spotify="com.spotify.music"
        assertTrue(sessionRank(spotify,true)>sessionRank("other",true))
        assertTrue(sessionRank("other",true)>sessionRank(spotify,false))
        assertTrue(sessionRank(spotify,false)>sessionRank("other",false))
    }
}
