package tools.fmc.companion

import java.io.File
import tools.fmc.companion.wire.PackageHeader
import kotlin.test.assertFails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.Assume.assumeTrue
import tools.fmc.companion.wire.LoaderState
import tools.fmc.companion.wire.Stub

class OrbitImageTest {
    @Test fun requiresCheckedWatchPro2WithStub54() {
        val ok = LoaderState(Stub(54, 4), PackageHeader(1,"loader",3), emptyMap(), watchId = "test")
        assertEquals("test", OrbitImage.target(ok))
        for (s in listOf(null, ok.copy(loader=null), ok.copy(apps=(0 until ok.slots).associateWith{PackageHeader(0,"other$it",1)}), ok.copy(watchId = null), ok.copy(figos = true),
                ok.copy(stub = Stub(54, 4, 2)), ok.copy(stub = Stub(53, 4)), ok.copy(stub = Stub(55, 4)))) {
            assertFailsWith<IllegalArgumentException> { OrbitImage.target(s) }
        }
    }

    @Test fun authenticatedRelease() {
        val text=File("../../orbit/wp2.txt").readText()
        val b=OrbitFeed.verify(text)
        require(b.number>=OrbitFeed.included.number)
        assertFails {OrbitFeed.verify(text.replace("WP2","WP3"))}
        assertFails {OrbitFeed.verify(text.replace(b.sha,"0".repeat(64)))}
        assertFails {OrbitFeed.verify(text.take(80))}
    }

    @Test fun truncatedInputIsRefused() {
        assertFailsWith<IllegalArgumentException> { OrbitImage.read(byteArrayOf(1,2,3).inputStream()) }
    }

    @Test fun verifyRealImageAndRefuseModifiedCopies() {
        val path = System.getenv("ORBIT_TEST_IMAGE")
        assumeTrue("Provide ORBIT_TEST_IMAGE to exercise the full image", !path.isNullOrBlank())
        val file = File(requireNotNull(path))
        assertEquals(OrbitImage.SIZE, file.inputStream().use(OrbitImage::read).size)
        val bad = file.readBytes()
        bad[4096] = (bad[4096].toInt() xor 1).toByte()
        assertFailsWith<IllegalArgumentException> { OrbitImage.read(bad.inputStream()) }
        val extra = java.io.SequenceInputStream(file.inputStream(), byteArrayOf(0).inputStream())
        assertFailsWith<IllegalArgumentException> { extra.use(OrbitImage::read) }
    }
}
