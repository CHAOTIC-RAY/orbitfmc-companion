package tools.fmc.companion

import kotlinx.coroutines.runBlocking
import kotlin.test.*
import tools.fmc.companion.wire.*

class DirectPairTest {
    @Test fun explicitCallActionsOnly(){
        assertEquals(1,callAction("ANSWER"))
        assertEquals(2,callAction("Reject"))
        assertEquals(0,callAction("End call"))
        assertEquals(0,callAction("Answer with message"))
        val nonce=ByteArray(8){it.toByte()}
        assertTrue(validTap(byteArrayOf(67,56,1)+nonce,nonce))
        assertFalse(validTap(byteArrayOf(67,56,2)+nonce,ByteArray(8)))
        assertFalse(validTap(byteArrayOf(67,56,0)+nonce,nonce))
        assertFalse(validTap(nonce,nonce))
    }
    @Test fun callsMatchOnlyTheirWatch(){
        val w="CMF Watch Pro 2-F636"
        assertTrue(callMatch(w,w,true))
        assertTrue(callMatch(w,"$w Calls",true))
        assertFalse(callMatch(w,w,false))
        assertFalse(callMatch(w,"CMF Watch Pro 2-0000",true))
        assertFalse(callMatch(w,"Earbuds",true))
    }
    @Test fun onlyPro2Le(){
        assertTrue(compatible("CMF Watch Pro 2-F636",false))
        assertTrue(compatible("CMF Watch Pro 2",false))
        assertFalse(compatible("CMF Watch Pro 2-F636",true))
        assertFalse(compatible("CMF Watch Pro 20",false))
        assertFalse(compatible("CMF Watch 3 Pro",false))
        assertFalse(compatible(null,false))
    }
    @Test fun selectedDeviceOrFailClosed(){
        val address="00:11:22:33:44:55"
        assertEquals(address,targetAddress(address,true))
        assertNull(targetAddress(address,false))
        assertFailsWith<IllegalArgumentException>{targetAddress(null,true)}
        assertFailsWith<IllegalArgumentException>{targetAddress("bad address",true)}
    }
    @Test fun pairThenReconnectWithoutRebinding()=runBlocking{
        val w=StockWatch()
        val saved=StockSession(w).pair(w.secret)
        val before=w.binds
        repeat(2){
            val s=StockSession(w)
            s.authenticate(saved)
            assertEquals(w.dials,s.readDials().entries)
        }
        assertEquals(before,w.binds)
        assertTrue(w.uploads.isEmpty())
    }
}
