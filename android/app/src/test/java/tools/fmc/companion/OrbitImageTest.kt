package tools.fmc.companion

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.Assume.assumeTrue
import tools.fmc.companion.wire.LoaderState
import tools.fmc.companion.wire.Stub

class OrbitImageTest {
    @Test fun requiresCheckedWatchPro2WithStub54() {
        val ok = LoaderState(Stub(54, 4), null, emptyMap(), watchId = "test")
        assertEquals("test", OrbitImage.target(ok))
        for (s in listOf(null, ok.copy(watchId = null), ok.copy(figos = true),
                ok.copy(stub = Stub(54, 4, 2)), ok.copy(stub = Stub(53, 4)), ok.copy(stub = Stub(55, 4)))) {
            assertFailsWith<IllegalArgumentException> { OrbitImage.target(s) }
        }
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
