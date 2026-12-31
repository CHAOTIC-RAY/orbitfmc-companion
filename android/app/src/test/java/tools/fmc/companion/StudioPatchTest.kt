package tools.fmc.companion

import kotlin.test.*
import java.io.File

class StudioPatchTest {
    @Test fun requiresValidManifest(){
        val line="OrbitUpdate1 0.8.2 11 "+"a".repeat(64)+" 3200000"
        val patch=StudioPatch.parse(line)
        assertEquals(11,patch.code)
        assertFails{StudioPatch.parse(line.replace("3200000","99999999"))}
        assertFails{StudioPatch.parse(line+" extra")}
        assertFails{StudioPatch.parse(line.replace("0.8.2","anything"))}
        assertFails{patch.rebuild(byteArrayOf(),File("unused")){error("Unexpected read")}}
    }
    @Test fun reconstructSignedApk(){
        val dir=File("../../orbit/studio")
        if(!dir.resolve("latest.txt").exists())return
        val patch=StudioPatch.parse(dir.resolve("latest.txt").readText())
        val buf=dir.resolve(patch.sha+".gz").readBytes()
        val temp=File.createTempFile("studio-update",".apk")
        try{
            patch.rebuild(buf,temp){File("src/main/assets",it).inputStream()}
            assertTrue(temp.length()>58000000)
            assertFails{patch.copy(sha="0".repeat(64)).rebuild(buf,temp){File("src/main/assets",it).inputStream()}}
        }finally{temp.delete()}
    }
}
