"""Apply after native-pages.patch in the generated Android project."""
from pathlib import Path
from hashlib import sha256
import sys
root, path = map(Path,sys.argv[1:])
assets=root/'studio/src/main/assets'
src=root/'studio/src/main/java/tools/fmc/companion'
data=path.read_bytes()
digest=sha256(data).hexdigest()
if len(data)!=57210952 or digest!='7d699483d51197ff12c7c9a4a8ed562bef28ea8d0cce49f8172637d00766eaea':
    sys.exit('Orbit 07 image mismatch')
if sha256((assets/'wp2-restore.bin').read_bytes()+data[1627648:]).hexdigest()!='30903fc8ce6db4f8860bb554366635db3d2bcbb2d43827b3b50fbbac22b59353':
    sys.exit('Stock recovery mismatch')
edits={}
def change(p,old,new):
    s=edits.get(p,p.read_text())
    if old not in s: sys.exit(f'Unexpected {p}: {old}')
    edits[p]=s.replace(old,new)
for m in ('app','studio'):
    p=root/m/'build.gradle.kts'
    change(p,'0.10.2','0.10.3')
    if m=='app':change(p,'?: 15','?: 16')
    else:change(p,'"VERSION_CODE", "15"','"VERSION_CODE", "16"')
change(src/'OrbitImage.kt','563db225d3e93d5a71c2cebe7bea45e46ed3b8b27bcd156d071a031886e24544',digest)
change(src/'OrbitImage.kt','Orbit 06','Orbit 07')
change(src/'OrbitFeed.kt','included=OrbitBuild(6,','included=OrbitBuild(7,')
change(src/'Widgets.kt','use Orbit 06 and','use Orbit 06 or 07 and')
p=src/'wire/Loader.kt'
change(p,'val orbit6: Boolean = false)', 'val orbit6: Boolean = false,\n                       val orbit7: Boolean = false)')
change(p,'    return LoaderState(stub, read(LOADER_SLOT), apps, figos, ownLoader = own || multi, orbit6 = multi)','''    val power = multi && try {
        s.call(Cmd.INFO, bytes(STUB_SLOT) + "PWR?".toByteArray(), 4000)
            .contentEquals(bytes(Status.OK.code) + "ORB7".toByteArray())
    } catch (_: WireError.Timeout) {
        false
    }
    return LoaderState(stub, read(LOADER_SLOT), apps, figos, ownLoader = own || multi, orbit6 = multi, orbit7 = power)''')
p=src/'Firmware.kt'
change(p,'Orbit 05 or 06','Orbit 05, 06 or 07')
change(p,'Orbit 06 includes the Health folder, full-screen app pages and a built-in loader. Music installs on first boot.', 'Orbit 07 reduces timer activity for hidden pages and sleeping Orbit Music. Includes Health and full-screen pages.')
change(p,'"Orbit firmware", "Watch Pro 2 · 1.0.0.73"', '"Orbit firmware", if (state?.orbit7 == true) "Orbit 07 · Watch Pro 2" else "Watch Pro 2 · 1.0.0.73"')
for p,s in edits.items():p.write_text(s)
(assets/'orbit-wp2.bin').write_bytes(data)
