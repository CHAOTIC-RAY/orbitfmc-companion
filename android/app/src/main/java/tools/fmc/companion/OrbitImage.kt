package tools.fmc.companion

import java.io.InputStream
import java.security.MessageDigest
import tools.fmc.companion.wire.LoaderState
import tools.fmc.companion.wire.MODEL_WP2
import tools.fmc.companion.wire.OTA_BOARD
import tools.fmc.companion.wire.hex
import tools.fmc.companion.wire.inspectOtaImage

/** Only the exact QEMU-tested Orbit 03 file can enter this path. */
internal object OrbitImage {
    const val SIZE = 57_153_096
    const val SHA = "9b3964adb7b2b3ba7248d79b257a33c328196490429ff911dadfeaa6818633af"
    const val LINE = "custom:Orbit"
    const val STUB = 54L

    fun target(state: LoaderState?): String {
        require(state != null && state.stub.model == MODEL_WP2 && state.stub.version == STUB &&
            !state.figos && !state.watchId.isNullOrBlank()) {
            "Read your Watch Pro 2 first. This build requires FMC stub 54."
        }
        return requireNotNull(state.watchId)
    }

    fun read(input: InputStream): ByteArray {
        val bytes = ByteArray(SIZE)
        var offset = 0
        while (offset < SIZE) {
            val n = input.read(bytes, offset, SIZE - offset)
            require(n > 0) { "Incomplete file. Select the original Orbit 03 .bin." }
            offset += n
        }
        require(input.read() == -1) { "File too large for Orbit 03." }
        require(MessageDigest.getInstance("SHA-256").digest(bytes).hex() == SHA) {
            "File mismatch. Select the verified Orbit-03-Watch-Pro-2.bin."
        }
        require(inspectOtaImage(bytes).board == OTA_BOARD) { "Wrong board." }
        return bytes
    }
}
