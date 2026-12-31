package tools.fmc.companion
import java.io.File
import kotlin.test.*
class ReleaseTest {
    @Test fun packagedApps(){
        val d=File("../../orbit/apps")
        val s=d.resolve("Orbit-apps.txt").readText()
        val items=catalog(s)
        assertEquals(7,items.map{it.id}.toSet().size)
        assertFails{catalog(s.replace("orbit-player","rogue"))}
        items.forEach{
            val b=it.verify(d.resolve(it.asset).readBytes())
            b[99]=b[99].inc()
            assertFails{it.verify(b)}
        }
    }
    @Test fun selectUpgrade(){
        val urls=listOf(GIT+"a/Orbit-Studio-0.6.0-5.apk",GIT+"b/Orbit-Studio-0.7.0-6.apk","https://example.org/Orbit-Studio-0.8.0-7.apk")
        assertEquals(6,AppUpdate.newest(urls,4)?.code)
        assertNull(AppUpdate.newest(urls,6))
    }
}
