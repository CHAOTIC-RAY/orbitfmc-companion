package tools.fmc.companion
import tools.fmc.companion.wire.Card as WatchCard
import tools.fmc.companion.wire.CardList
import tools.fmc.companion.wire.CardFormat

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

/** Stock and Orbit 05 share the exact resource partitions and GPS trailer.
 * Use only the APK's bundled assets. Never splice in a downloaded update. */
internal object StockRestore {
    fun checkPages(list:CardList){
        val f=CardFormat.PRO2
        require(list.cards.none { card -> when(card){
            is WatchCard.View -> card.view-f.pageView in 0 until 24
            is WatchCard.Widgets -> card.widgets.any{it.id==f.appWidget}
            is WatchCard.Mapped -> true
        } }){"Remove Orbit and FMC app pages and tiles in Widgets, save to the watch, then retry."}
    }
    const val SHA="30903fc8ce6db4f8860bb554366635db3d2bcbb2d43827b3b50fbbac22b59353"
    fun target(state:LoaderState?):String {
        require(state!=null && !state.figos && state.stub.model==MODEL_WP2 &&
            state.stub.version==54L && !state.watchId.isNullOrBlank()){"Check the Watch Pro 2 and stub 54 first."}
        return requireNotNull(state.watchId)
    }
    fun read(c:android.content.Context)=c.assets.open("wp2-restore.bin").use { prefix ->
        c.assets.open("orbit-wp2.bin").use { source -> assemble(prefix,source) }
    }
    fun assemble(prefix:InputStream,source:InputStream):ByteArray {
        val stock=ByteArray(56_903_752)
        val offset=1_320_448
        DataInputStream(prefix).readFully(stock,0,offset)
        require(prefix.read()==-1)
        val body=DataInputStream(source)
        body.readFully(stock,offset,1_614_336)
        body.readFully(stock,offset,stock.size-offset)
        require(body.read()==-1)
        require(MessageDigest.getInstance("SHA-256").digest(stock).hex()==SHA){"Stock image verification failed"}
        require(inspectOtaImage(stock).board==OTA_BOARD)
        return stock
    }
}
