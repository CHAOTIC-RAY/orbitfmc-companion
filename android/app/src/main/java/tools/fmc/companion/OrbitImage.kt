package tools.fmc.companion

import java.io.*
import java.security.MessageDigest
import tools.fmc.companion.wire.LoaderState
import tools.fmc.companion.wire.MODEL_WP2
import tools.fmc.companion.wire.OTA_BOARD
import tools.fmc.companion.wire.hex
import tools.fmc.companion.wire.inspectOtaImage

/** Only the exact QEMU-tested Orbit 05 file can enter this path. */
internal object OrbitImage {
    const val SIZE = 57_197_640
    const val SHA = "b0fa8746a477e1a4304d44d5ec890ab9c7d2e31309fa54c6d97e099d8abfffd5"
    const val LINE = "custom:Orbit"
    const val STUB = 54L

    fun target(state: LoaderState?): String {
        require(state != null && state.stub.model == MODEL_WP2 && state.stub.version == STUB &&
            !state.figos && !state.watchId.isNullOrBlank()) {
            "Read your Watch Pro 2 first. This build requires FMC stub 54."
        }
        require(state.loader!=null){"Install the FMC App Loader before updating Orbit."}
        val missing=setOf("orbit-home","orbit-player")-state.apps.values.map{it.name}.toSet()
        require(state.slots-state.apps.size>=missing.size){"Free enough app slots for Orbit Home and Music."}
        return requireNotNull(state.watchId)
    }

    fun read(input:InputStream)=checked(input,OrbitFeed.included)
    fun checked(input:InputStream,build:OrbitBuild):ByteArray {
        val bytes=ByteArray(build.size)
        DataInputStream(input).apply {
            try {readFully(bytes)}catch(e:EOFException){throw IllegalArgumentException("Incomplete Orbit download",e)}
            require(read()==-1){"Unexpected firmware length"}
        }
        require(MessageDigest.getInstance("SHA-256").digest(bytes).hex()==build.sha){"Orbit checksum failed"}
        require(inspectOtaImage(bytes).board==OTA_BOARD){"Wrong board"}
        return bytes
    }
}
