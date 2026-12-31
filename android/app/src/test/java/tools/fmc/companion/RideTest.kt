package tools.fmc.companion

import tools.fmc.companion.wire.*
import kotlin.test.*

class RideTest {
    @Test fun driveOnly(){
        assertTrue(rideSource("com.chaoslab.vela","navigation","vela_nav_drive",true))
        assertTrue(rideSource("com.arunk140.vela",null,"vela_nav_turns",true))
        assertTrue(rideSource(MAPS,"navigation",null,true))
        assertFalse(rideSource(MAPS,"msg",null,true))
        assertFalse(rideSource(MAPS,"navigation",null,false))
        assertFalse(rideSource("other","navigation","vela_nav_drive",true))
    }
    @Test fun directions(){
        assertEquals(RideCue("Turn right onto Majeedhee Magu",6,220),rideCue("In 220 m · Turn right onto Majeedhee Magu",""))
        assertEquals(RideCue("Turn left",3,1200),rideCue("1,2 km • Turn left",""))
        assertEquals(RideCue("Keep left",8,805,true),rideCue("In 0.5 mi · Keep left",""))
        assertEquals(0,rideCue("Continue onto Left Street","")!!.turn)
        assertEquals(65535,rideCue("Searching for GPS","")!!.meters)
        assertEquals(3,rideCue("200 m","Turn left")!!.turn)
        assertNull(rideCue("",""))
    }
    @Test fun wire(){
        val (t,s)=RideCue("Turn right",6,220).frames(255,false)
        assertEquals("n1T",String(t,0,3))
        assertEquals(255,t.u8(3))
        assertEquals(28,s.size)
        assertEquals(0,s.u8(3))
        assertEquals(193,s.u8(4))
        assertEquals(6,s.u8(5))
        assertEquals(220,s.le16(6))
        assertEquals(1,RideCue("Test",0).frames(1,true)[1].u8(15))
        val text=RideCue("މ".repeat(80),0).frames(1,false)[0]
        assertTrue(text.size<=104)
        assertFalse(String(text).contains('�'))
    }
}

private class RideWatch:Link {
    private val secret="00112233445566778899aabbccddeeff"
    private val key=channelKey(secret)!!
    private lateinit var reply:(String,ByteArray)->Unit
    var running=255
    var wakes=0
    val packets=mutableListOf<ByteArray>()
    val header=java.io.File("../../orbit/apps/Orbit-VelaNav-6.wp2app").readBytes().copyOf(64)
    suspend fun session()=KSession.open(this,secret).first
    override fun onNotify(handler:(String,ByteArray)->Unit){reply=handler}
    override suspend fun write(uuid:String,data:ByteArray){
        val f=FrameParser().feed(data).single()
        val body=requireNotNull(open(key,f.body))
        val answer=when(f.c2){
            Cmd.PING->if(body.contentEquals("VELA/START/1".toByteArray())){
                assertEquals(255,running)
                wakes++;running=7;bytes(0)
            }else bytes(0,running,if(running==255)0 else 1)
            Cmd.INFO->bytes(0)+header
            Cmd.MSG->{assertEquals(7,body.u8(0));packets.add(body.copyOfRange(1,body.size));bytes(0)}
            else->error("unexpected watch command")
        }
        reply(Uuid.CMD_NOTIFY,frame(f.c2 or 0xA000,answer,key))
    }
}
class RideStreamTest {
    private class Done:java.util.concurrent.CancellationException()
    private fun runWatch(w:RideWatch,source:(Int)->RideDrive?) {
        var step=0
        assertFailsWith<Done>{
            kotlinx.coroutines.runBlocking {
                Ride.stream(w.session(),{step*1000L},{if(++step>12)throw Done()}){source(step)}
            }
        }
    }
    private val drive=RideDrive("maps",RideCue("Turn right",6,220))
    @Test fun autoMusicOpensOnceThenCloses(){
        val w=RideWatch()
        runWatch(w){if(it<=4)RideDrive("now-playing",RideCue("Now playing",0),music=true)else null}
        assertEquals(1,w.wakes)
        assertContentEquals("M8Y".toByteArray(),w.packets.first())
        assertContentEquals("n1X".toByteArray(),w.packets.last())
    }
    @Test fun incomingCallOnlySendsAnonymousAlert(){
        val w=RideWatch()
        val nonce=ByteArray(8){it.toByte()}
        runWatch(w){if(it<=4)RideDrive("ring",RideCue("Incoming call",0),ring=nonce)else null}
        assertEquals(1,w.wakes)
        assertContentEquals(byteArrayOf(67,56)+nonce,w.packets.first())
        assertContentEquals("n1X".toByteArray(),w.packets.last())
    }
    @Test fun opensOnceSendsTurnsAndExits(){
        val w=RideWatch()
        runWatch(w){if(it<=6)drive else null}
        assertEquals(1,w.wakes)
        assertEquals(listOf("n1T","n1S","n1T","n1S","n1T","n1S","n1X"),w.packets.map{String(it,0,3)})
        assertEquals(220,w.packets[1].le16(6))
    }
    @Test fun respectsDismissal(){
        val w=RideWatch()
        runWatch(w){if(it==4)w.running=255;drive}
        assertEquals(1,w.wakes)
        assertEquals(2,w.packets.size)
    }
    @Test fun leavesOtherAppsAlone(){
        val w=RideWatch()
        w.running=4;w.header[8]=65
        runWatch(w){drive}
        assertEquals(0,w.wakes)
        assertTrue(w.packets.isEmpty())
    }
}

class LiveLyricsTest {
    private val track=SongInfo("A & B","Demo","Mix",220)
    @Test fun encodesMetadata(){
        assertEquals("https://lrclib.net/api/get?track_name=A+%26+B&artist_name=Demo&album_name=Mix&duration=220",track.lookup())
    }
    @Test fun acceptsMatchingTimedTextOnly(){
        val fixture="""{"trackName":"A & B","artistName":"Demo","duration":220,"syncedLyrics":"[00:01.00]Test"}"""
        assertEquals("[00:01.00]Test",track.lyrics(fixture))
        assertEquals("",track.copy(seconds=199).lyrics(fixture))
        assertEquals("",track.copy(artist="Other").lyrics(fixture))
        assertEquals("",track.lyrics(fixture.replace("syncedLyrics","plainLyrics")))
    }
}
