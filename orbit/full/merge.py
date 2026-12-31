"""Build an isolated combined source tree from pinned Vela + this checkout."""
from pathlib import Path
import shutil,subprocess,sys,xml.etree.ElementTree as ET,re,hashlib
here=Path(__file__).resolve().parent
root=here.parents[1]
pin='52fb056a6d373bc62c88383f36a35f07c8013d5d'
src=Path(sys.argv[1]).resolve()
dest=Path(sys.argv[2]).resolve()
assert src!=dest and src not in dest.parents and root not in dest.parents
def git(*args):return subprocess.check_output(['git','-C',src,*args])
assert git('rev-parse','HEAD').decode().strip()==pin
def original(name):
    return git('show',pin+':'+name).decode()
def change(name,*pairs):
    s=original(name)
    for old,new in pairs:
        assert old in s,(name,old)
        s=s.replace(old,new)
    (dest/name).write_text(s)
if not dest.exists():
    dest.mkdir(parents=True)
    ar=subprocess.Popen(['git','-C',src,'archive',pin],stdout=subprocess.PIPE)
    subprocess.run(['tar','-x','-C',dest],stdin=ar.stdout,check=True)
    assert ar.wait()==0
else:
    assert (dest/'settings.gradle.kts').read_text().startswith(original('settings.gradle.kts'))
for row in (here/'dependencies.sha256').read_text().splitlines():
    checksum,name=row.split()
    assert hashlib.sha256((src/name).read_bytes()).hexdigest()==checksum,name
    (dest/name).parent.mkdir(exist_ok=True,parents=True)
    shutil.copy2(src/name,dest/name)
(dest/'settings.gradle.kts').write_text(original('settings.gradle.kts')+'\ninclude(":studio")\n')
module=dest/'studio'
module.mkdir(exist_ok=True)
shutil.copy2(here/'studio.gradle.kts',module/'build.gradle.kts')
m=module/'src/main'
shutil.copytree(root/'android/app/src/main',m,dirs_exist_ok=True,ignore=shutil.ignore_patterns('RideRoute.kt','RouteService.kt','RideScreen.kt','RideMap.kt'))
for path in [root/'ios/App/Widgets',root/'orbit/apps']:
    shutil.copytree(path,m/'assets',dirs_exist_ok=True)
k=m/'java/tools/fmc/companion'
shutil.copy2(here/'StudioRide.kt',k)
def edit(file,old,new):
    s=file.read_text()
    assert old in s,old
    file.write_text(s.replace(old,new))
edit(k/'CompanionApp.kt','appContext = this\n        ReleaseJob.schedule(this)','initializeStudio(this)')
with (k/'CompanionApp.kt').open('a') as f:f.write('\nfun initializeStudio(app:Application){appContext=app;ReleaseJob.schedule(app)}\n')
edit(k/'Ride.kt','RouteSession.drive','StudioRide.drive')
edit(k/'Ride.kt','val music:Boolean=false)','val music:Boolean=false,val nativeFrames:((Int)->List<ByteArray>)?=null)')
edit(k/'Ride.kt','?: route.cue.frames','?: route.nativeFrames?.invoke(seq) ?: route.cue.frames')
edit(k/'RidePanel.kt','Optional notification access also lets Studio mirror Google Maps and Vela directions.','OrbitRide works directly. Notification access is optional for mirroring navigation from other apps.')
android='http://schemas.android.com/apk/res/android'
ET.register_namespace('android',android)
a='{'+android+'}'
tree=ET.parse(m/'AndroidManifest.xml')
app=tree.find('application')
app.attrib.clear()
app.find('activity').set(a+'theme','@style/Theme.Companion')
for el in list(app):
    if el.get(a+'name')=='.RouteService':app.remove(el)
    if el.tag=='provider':el.set(a+'name','.StudioFileProvider')
tree.write(m/'AndroidManifest.xml',encoding='unicode')
# Avoid string-name collisions between the upstream translations and Studio.
for f in (m/'res').glob('values*/strings.xml'):
    edit_text=re.sub(r'(<(?:string|plurals|string-array)\s+name=")([^"]+)',r'\1orbit_ui_\2',f.read_text())
    f.write_text(re.sub(r'@(string|plurals|array)/',r'@\1/orbit_ui_',edit_text))
for f in k.rglob('*.kt'):
    s=f.read_text()
    f.write_text(re.sub(r'(?<!android\.)\bR\.(string|plurals|array)\.',r'R.\1.orbit_ui_',s))
appdir='app/src/main/java/app/vela/'
shutil.copy2(here/'OrbitGuidance.kt',dest/appdir)
change(appdir+'VelaApp.kt',('    @Inject lateinit var diag:', '    @Inject lateinit var orbitNavigation: dagger.Lazy<app.vela.core.nav.NavSession>\n    @Inject lateinit var diag:'),
 ('        super.onCreate()', '        tools.fmc.companion.initializeStudio(this)\n        super.onCreate()'),
 ('        app.vela.device.watch.WatchService.start(this)','        connectOrbit(orbitNavigation.get())'))
change(appdir+'MainActivity.kt',('app.vela.device.watch.WatchService.start(this)','// Studio owns the watch connection.'))
change(appdir+'ui/settings/sections/DeviceSettings.kt',('        WatchTestSection()','        FilledTonalButton(onClick={ context.startActivity(tools.fmc.companion.StudioRide.settings(context)) }) { Text("OrbitRide watch settings") }'))
manifest=original('app/src/main/AndroidManifest.xml')
manifest=manifest.replace('android:allowBackup="true"','android:allowBackup="false"')
manifest=re.sub(r'<service\s+android:name=".device.watch.WatchService"[^>]*?/>','',manifest)
manifest=re.sub(r'<activity-alias\b(?:(?!</activity-alias>).)*?android.intent.category.LAUNCHER.*?</activity-alias>','',manifest,flags=re.S)
assert 'android.intent.category.LAUNCHER' not in manifest and '.device.watch.WatchService' not in manifest
(dest/'app/src/main/AndroidManifest.xml').write_text(manifest)
change('app/src/main/res/values/strings.xml',('>Vela Maps</string>','>Orbit Studio</string>'))
change('app/build.gradle.kts',
 ('implementation(project(":core"))','implementation(project(":core"))\n    implementation(project(":studio"))'),
 ('minSdk = 26','minSdk = 31'),('targetSdk = 35','targetSdk = 36'),
 ('?: "com.arunk140.vela"','?: "mv.chaoticray.orbit.studio"'),('?.toIntOrNull() ?: 1\n','?.toIntOrNull() ?: 13\n'),
 ('?: "0.3.0"','?: "0.10.0"'),('keyPassword = System.getenv("VELA_KEYSTORE_PASSWORD")','keyPassword = System.getenv("ORBIT_KEY_PASSWORD") ?: System.getenv("VELA_KEYSTORE_PASSWORD")'),
 ('    namespace = "app.vela"','    namespace = "app.vela"\n    androidResources { noCompress += "bin" }'))
shutil.copy2(root/'LICENSE',dest/'STUDIO-LICENSE')
print('Full sources assembled',dest)
# Studio's launcher remains unique. Disable the Vela launcher alias switch.
appearance=appdir+'ui/settings/sections/AppearanceSettings.kt'
text=original(appearance)
a0=text.index('        SettingsGroup(title = stringResource(R.string.settings_app_name_title))')
a1=text.index('        Spacer(Modifier.height(24.dp))',a0)
(dest/appearance).write_text(text[:a0]+text[a1:])
edit(dest/appdir/'VelaApp.kt','runCatching { app.vela.ui.AppNameAlias.syncPanel(this@VelaApp) }','Unit // Keep the single Studio launcher.')
for name in ['drawable/ic_launcher_foreground.xml','mipmap-anydpi/ic_launcher.xml']:
    shutil.copy2(m/'res'/name,dest/'app/src/main/res'/name.replace('mipmap-anydpi/', 'mipmap-anydpi-v26/'))
# This task only relocates the prebuilt OsmAnd jar. Use the same JDK as Gradle.
change('osmand-shaded/build.gradle.kts',('JavaLanguageVersion.of(17)','JavaLanguageVersion.of(21)'))
edit(m/'AndroidManifest.xml','@string/watch_apps','@string/orbit_ui_watch_apps')
edit(k/'Ride.kt','OrbitRide 5','OrbitRide 7')
edit(k/'Ride.kt','OrbitRide to v5','OrbitRide to v7')
edit(k/'Ride.kt','if(route.ring!=null || route.music)5L else 4L','if(route.nativeFrames!=null)7L else if(route.ring!=null || route.music)5L else 4L')
edit(k/'RidePanel.kt','it.version>=5','it.version>=7')
edit(k/'Update.kt','120000000','400000000')
# Route projection, road tiles, state encoding and retransmission come from Vela.
# Replace only its transport. Studio sends this batch on its authenticated link.
up=original(appdir+'device/watch/WatchService.kt')
def portion(start,end):
    return up[up.index(start):up.index(end,up.index(start))]
body=portion('    private suspend fun push(', '    /** The `P` flags')
body=body[:body.index('        val places = placesWord()')]+body[body.index('        val route = s.route?.takeIf'):]
body=body.replace('suspend fun push(session: WatchSession)','fun push()').replace('send(session) {','send {')
body=body.replace('val set = withContext(Dispatchers.Default) {','val set = try { withContext(Dispatchers.Default) {').replace('            if (set == null)', '''            } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            if (set == null)''')
body+=portion('    private fun onRoute(', '    private fun publish(').rstrip()
body=body[:body.rfind('    }')+5]
template=(here/'OrbitGuidance.kt').read_text()
template=template.replace('// UPSTREAM_IMPORTS',portion('import android.Manifest','/**')).replace('// UPSTREAM_FIELDS',portion('    private var lastFix:', '    // the Home')).replace('// UPSTREAM_MAP',body)
(dest/appdir/'OrbitGuidance.kt').write_text(template)
edit(dest/appdir/'VelaApp.kt','connectOrbit(orbitNavigation.get())','connectOrbit(orbitNavigation.get(), locationProvider)')
edit(k/'Ride.kt','val nativeFrames:((Int)->List<ByteArray>)?', 'val nativeFrames:(suspend (Int,Boolean)->List<ByteArray>)?')
edit(k/'Ride.kt','nativeFrames?.invoke(seq)','nativeFrames?.invoke(seq,requested || previous==null)')
edit(k/'Ride.kt','previous==route.cue && now-last<2000','previous==route.cue && now-last<(if(route.nativeFrames!=null)950 else 2000)')
edit(k/'Ride.kt','catch(_:Exception){message="Watch link interrupted','catch(_:Exception){requested=true;message="Watch link interrupted')
edit(k/'Ride.kt','var previous:RideCue?=null','var previous:RideCue?=null\n        var mapped=false')
edit(k/'Ride.kt','send(s,old,"n1X".toByteArray())','''{
                            if(mapped) {
                                // OrbitRide 7 exits on n1X in compact mode. Clear geometry first.
                                val idle=ByteArray(28)
                                "n1S".toByteArray().copyInto(idle)
                                idle[3]=seq.toByte()
                                idle[4]=192.toByte()
                                send(s,old,idle)
                                seq=(seq+1) and 255
                            }
                            send(s,old,"n1X".toByteArray())
                        }''')
edit(k/'Ride.kt','previous=route.cue;last=now;requested=false','mapped=route.nativeFrames!=null;previous=route.cue;last=now')
edit(k/'Ride.kt','val packets=if(route.music)','val refresh=requested;requested=false\n                    val packets=if(route.music)')
edit(k/'Ride.kt','invoke(seq,requested || previous==null)','invoke(seq,refresh || previous==null)')
