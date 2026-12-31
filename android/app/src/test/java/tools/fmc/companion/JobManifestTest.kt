package tools.fmc.companion

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertTrue

class JobManifestTest {
    @Test fun persistedNetworkJobHasPermissions() {
        val manifest = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/AndroidManifest.xml"))
        val nodes = manifest.getElementsByTagName("uses-permission")
        val names = (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem("android:name").nodeValue }
        assertTrue("android.permission.ACCESS_NETWORK_STATE" in names)
        assertTrue("android.permission.RECEIVE_BOOT_COMPLETED" in names)
    }
}
