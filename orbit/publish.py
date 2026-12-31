"""Publish an Orbit release from the project root. Requires gh and Android build-tools."""
import hashlib, json, os, pathlib, re, shutil, subprocess, sys, zipfile
from pathlib import Path

REPO='CHAOTIC-RAY/orbitfmc-companion'
CERT='a95bcfbf77a3465a11a4800d474404fe5430041cb5b424889f68e3e53440bbe9'
PAT=re.compile(r'Orbit-Studio-(\d+\.\d+\.\d+)-(\d+)\.apk')
DIST=Path('dist')
ROOT=Path('orbit/apps')
def require(ok, why):
    if not ok: raise SystemExit(why)
def run(*args):
    return subprocess.check_output(args,text=True).strip()
def gh(*args):
    return run('gh',*args,'--repo',REPO)
def code(p):
    return int(PAT.fullmatch(p.name)[2])
def apks():
    return sorted((p for p in DIST.glob('*.apk') if PAT.fullmatch(p.name)),key=code)
def firmware(apk):
    sha=re.search(r'const val SHA = "([a-f0-9]{64})"',Path('android/app/src/main/java/tools/fmc/companion/OrbitImage.kt').read_text())[1]
    with zipfile.ZipFile(apk) as z:
        fw=z.read('assets/orbit-wp2.bin')
    require(hashlib.sha256(fw).hexdigest()==sha,'Wrong embedded firmware')
    return fw
def restore_prefix(apk,fw):
    with zipfile.ZipFile(apk) as z:
        prefix=z.read('assets/wp2-restore.bin')
    require(len(prefix)==1320448 and hashlib.sha256(prefix+fw[1614336:]).hexdigest()=='30903fc8ce6db4f8860bb554366635db3d2bcbb2d43827b3b50fbbac22b59353','Invalid stock recovery assets. Seed with Studio 0.7.1 or later.')
    return prefix
def verify(apk):
    require('certificate SHA-256 digest: '+CERT in run('apksigner','verify','--print-certs',apk),'Wrong APK signer')
    version=PAT.fullmatch(apk.name)[1]
    require(f"name='mv.chaoticray.orbit.studio' versionCode='{code(apk)}' versionName='{version}'" in run('aapt','dump','badging',apk),'APK identity mismatch')
    restore_prefix(apk,firmware(apk))
    files=[apk, ROOT/'Orbit-apps.txt']
    rows=files[1].read_text().splitlines()
    require(rows[0]=='OrbitApps1','Invalid watch manifest')
    for row in rows[1:-1]:
        name,v,asset,size,sha=row.split()
        require(re.fullmatch(r'Orbit-[A-Za-z0-9]+-[0-9]+\.wp2app',asset),'Invalid app filename')
        p=ROOT/asset
        b=p.read_bytes()
        require(b[:4]==b'WP2A' and b[8:32].strip(b'\0').decode()==name and int.from_bytes(b[32:36],'little')==int(v),'App header mismatch')
        require(len(b)==int(size) and hashlib.sha256(b).hexdigest()==sha,'App checksum mismatch')
        files.append(p)
    require(set(files[2:])==set(ROOT.glob('*.wp2app')) and len(files)>2,'Unlisted app')
    return files
def main(op):
    DIST.mkdir(exist_ok=True)
    if op=='--prepare':
        releases=json.loads(gh('release','list','--limit','40','--json','tagName,isDraft,isPrerelease'))
        for r in releases:
            if r['isDraft'] or r['isPrerelease']: continue
            tag=r['tagName']
            assets=json.loads(gh('release','view',tag,'--json','assets'))['assets']
            names=[a['name'] for a in assets if PAT.fullmatch(a['name'])]
            if names:
                gh('release','download',tag,'-p',max(names,key=lambda n:code(Path(n))),'-D',str(DIST))
                break
        require(apks(),'Publish the initial signed Studio APK before the first automatic release.')
        assets=Path('android/app/src/main/assets')
        source=apks()[-1]
        fw=firmware(source)
        prefix=restore_prefix(source,fw)
        (assets/'orbit-wp2.bin').write_bytes(fw)
        (assets/'wp2-restore.bin').write_bytes(prefix)
        return
    apk=apks()[-1]
    if op=='--next':
        print(code(apk)+1)
        return
    files=verify(apk)
    sums=DIST/'SHA256SUMS'
    sums.write_text(''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.name+'\n' for p in files))
    if op=='--verify': print(sums.read_text());return
    require(op=='--publish','Use --prepare, --next, --verify or --publish')
    sha=os.environ.get('GITHUB_SHA') or run('git','rev-parse','HEAD')
    tag='studio-'+str(code(apk))+'-'+sha[:10]
    print(gh('release','create',tag,*files,sums,'--target',sha,'--title','Orbit Studio '+PAT.fullmatch(apk.name)[1]+' and watch apps','--notes','Install the APK on Android. The individual .wp2app packages are optional. Firmware installation requires separate confirmation.','--latest'))
if __name__=='__main__':main(sys.argv[1])
