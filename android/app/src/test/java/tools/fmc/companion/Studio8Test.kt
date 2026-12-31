package tools.fmc.companion

import java.io.File
import kotlin.test.*
import tools.fmc.companion.wire.*

class Studio8Test {
    @Test fun quietOverMidnight(){
        assertTrue(withinWindow(1380,1380,420))
        assertTrue(withinWindow(10,1380,420))
        assertFalse(withinWindow(420,1380,420))
        assertFalse(withinWindow(0,100,210))
        assertTrue(withinWindow(170,100,210))
    }
    @Test fun timedText(){
        assertEquals(listOf(1500L to "a",2300L to "b",62010L to "a"),
            timedLines("[00:01.5][01:02.010]a\n[00:02.30]b\n[00:62]invalid"))
    }
    @Test fun transfer(){
        val r=ClipReceiver()
        val files=mutableListOf<ByteArray>()
        fun packet(n:Int,header:Boolean=false,token:Int=9)=r.receive(byteArrayOf(82,50,token.toByte(),0,0,0,n.toByte(),0).copyOf(if(header)8 else 128)){files.add(it)}
        assertNull(packet(1))
        assertEquals(0,packet(5,true)!!.le16(6))
        assertNull(packet(0,token=1))
        for(i in 0..2)assertNull(packet(i))
        assertEquals(3,packet(4)!!.le16(6))
        assertEquals(4,packet(3)!!.le16(6))
        assertTrue(files.isEmpty())
        repeat(2){assertEquals(5,packet(4)!!.le16(6))}
        assertEquals(44+234*2*5,files.single().size)
        assertEquals("RIFF",files.single().decodeToString(0,4))
    }
    @Test fun satin(){
        val f=System.getenv("ORBIT_TEST_FACE")?:return
        val (manifest,photo)=File(f).inputStream().use{OrbitZip.read(it)}
        assertTrue(manifest!!.decodeToString().contains("Flow Satin Metal"))
        assertEquals(131237,photo!!.size)
        val m=org.json.JSONObject(manifest.decodeToString())
        assertEquals("assets/background_photo.png",m.getJSONObject("background").getString("photoAsset"))
        // This project stores JPEG bytes despite its .png asset name. BitmapFactory sniffs the content.
        assertEquals(0xffd8,photo.u8(0)*256+photo.u8(1))
        assertEquals(0xffd9,photo.u8(photo.size-2)*256+photo.u8(photo.size-1))
        val pixels=IntArray(466*466){i->i*79}
        val compiled=OrbitZip.create("Flow Satin",188,IntArray(270*270),pixels,List(10){IntArray(150*150){if(it%150==70)-1 else 0}},true)
        assertContentEquals(compiled,OrbitZip.unpack(OrbitZip.pack(compiled).inputStream()))
        assertFails{ File(f).inputStream().use{OrbitZip.unpack(it)} }
    }
}
