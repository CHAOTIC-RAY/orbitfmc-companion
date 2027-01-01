"""Apply once after merge.py. Refuse a different image or a changed merge layout."""
from pathlib import Path
from hashlib import sha256
import sys

root, image = map(Path, sys.argv[1:])
assets = root / 'studio/src/main/assets'
src = root / 'studio/src/main/java/tools/fmc/companion'
data = image.read_bytes()
digest = sha256(data).hexdigest()
if len(data)!=57210952 or digest!='563db225d3e93d5a71c2cebe7bea45e46ed3b8b27bcd156d071a031886e24544':
    sys.exit('Unverified image')
if sha256((assets/'wp2-restore.bin').read_bytes()+data[1627648:]).hexdigest()!='30903fc8ce6db4f8860bb554366635db3d2bcbb2d43827b3b50fbbac22b59353':
    sys.exit('Restore mismatch')
changes={}
def edit(path,old,new):
    s=changes.get(path,path.read_text())
    if old not in s: sys.exit(f'Unexpected {path}: {old}')
    changes[path]=s.replace(old,new)
for module in ['app','studio']:
    f=root/module/'build.gradle.kts'
    edit(f,'0.10.0','0.10.1')
    if module=='app': edit(f,'?: 13','?: 14')
    else: edit(f,'"VERSION_CODE", "13"','"VERSION_CODE", "14"')
f=src/'OrbitImage.kt'
for old,new in [('57_197_640','57_210_952'),('1_614_336','1_627_648'),('b0fa8746a477e1a4304d44d5ec890ab9c7d2e31309fa54c6d97e099d8abfffd5',digest),('Orbit 05','Orbit 06'),('"orbit-home","orbit-player"','"orbit-player"'),('Orbit Home and Music','Orbit Music')]:
    edit(f,old,new)
f=src/'OrbitFeed.kt'
edit(f,'included=OrbitBuild(5,','included=OrbitBuild(6,')
edit(f,'b.number>=included.number','b.number>=5')
edit(f,'        return b\n','        return if (b.number < included.number) included else b\n')
f=src/'Firmware.kt'
edit(f,'Home and Music install on first boot. Studio checks GitHub for signed updates and includes Orbit 05 for offline use.', 'Orbit 06 includes the Health folder, full-screen app pages and a built-in loader. Music installs on first boot. Use Watch Pro 2 base 1.0.0.73 only.')
edit(f,'Orbit 05 on','Orbit 05 or 06 on')
f=src/'wire/Loader.kt'
edit(f,'val watchId: String? = null) {','val watchId: String? = null,\n                       val orbit6: Boolean = false) {')
edit(f,'    return LoaderState(stub, read(LOADER_SLOT), apps, figos, ownLoader = own)','''    val multi = !figos && stub.model == MODEL_WP2 && stub.version == 54L && try {
        s.call(Cmd.INFO, bytes(STUB_SLOT) + "ORB?".toByteArray(), 4000)
            .contentEquals(bytes(Status.OK.code) + "ORB6".toByteArray())
    } catch (_: WireError.Timeout) {
        false
    }
    return LoaderState(stub, read(LOADER_SLOT), apps, figos, ownLoader = own || multi, orbit6 = multi)''')
f=src/'Widgets.kt'
edit(f,'cards=cards.filterNot { it is Card.View && it.view-format.pageView in 0..23 } + page','if (hasRoom && page !in cards) cards = cards + page')
s=changes[f]
edit(f,s[s.index('    val fullPages='):s.index('    var menu by',s.index('    val fullPages='))],'''    val loader = tiles.loader
    val used = model.cards.filterIsInstance<Card.View>().mapNotNull { tiles.pageSlot(it.view) }
    val fullPages = if (model.device == "watch_pro_2" && loader != null && !loader.figos &&
        loader.stub.version >= 54L && model.hasRoom) {
        loader.apps.filter { (slot, app) ->
            slot in 0..23 && slot !in used && (loader.orbit6 || (used.isEmpty() &&
                ((app.name == "orbit-player" && app.version >= 5L) ||
                 (app.name == "orbit-home" && app.version >= 4L))))
        }.keys
    } else emptySet()
''')
edit(f,'(if(replace)"Replace app page · " else "Full page · ")','"Full page · "')
for path,s in changes.items(): path.write_text(s)
(assets/'orbit-wp2.bin').write_bytes(data)
