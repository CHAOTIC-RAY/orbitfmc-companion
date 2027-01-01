"""Release a completed, signed, integrated Orbit Studio build. No signing key is uploaded."""
import argparse, hashlib, json, os, re, shutil, subprocess, tempfile, zipfile
from pathlib import Path
from publish import PAT, CERT, REPO, ROOT, code, gh, run, require
MANIFEST = Path('orbit/studio/release.json')
ALIAS = 'Orbit-Studio.apk'
PART = 6 * 1024 * 1024

def digest(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f,'sha256').hexdigest()

def verify(apk):
    match = PAT.fullmatch(apk.name)
    require(match and 0 < apk.stat().st_size <= 400000000, 'Invalid Studio filename or size')
    report = run('apksigner','verify','--print-certs',apk)
    require(re.findall(r'certificate SHA-256 digest: ([a-f0-9]+)',report)==[CERT], 'Unexpected signing identity')
    expected = f"name='mv.chaoticray.orbit.studio' versionCode='{code(apk)}' versionName='{match[1]}'"
    require(expected in run('aapt','dump','badging',apk),'Wrong package or version')
    catalog = ROOT/'Orbit-apps.txt'
    rows = catalog.read_text().splitlines()
    require(rows[0]=='OrbitApps1' and len(rows)>2,'Missing catalogue')
    files = [apk,catalog]
    with zipfile.ZipFile(apk) as z:
        require(z.testzip() is None,'Broken APK')
        for name in ['orbit-wp2.bin','wp2-restore.bin']:
            require(z.getinfo('assets/'+name).file_size>0,'Missing firmware or recovery image')
        require(z.read('assets/'+catalog.name)==catalog.read_bytes(),'Mismatched watch catalogue')
        for row in rows[1:-1]:
            name,v,asset,size,sha=row.split()
            require(re.fullmatch(r'Orbit-[A-Za-z0-9]+-[0-9]+\.wp2app',asset),'Unsafe watch asset name')
            p=ROOT/asset
            b=p.read_bytes()
            require(b[:4]==b'WP2A' and b[8:32].rstrip(b'\0').decode()==name and int.from_bytes(b[32:36],'little')==int(v),'Watch app identity mismatch')
            require(len(b)==int(size) and digest(p)==sha and z.read('assets/'+asset)==b,'Watch app differs from signed APK')
            files.append(p)
    require(set(files[2:])==set(ROOT.glob('*.wp2app')),'Unlisted app')
    return files

def stage(apk):
    verify(apk)
    parts=[]
    with apk.open('rb') as f:
        while data:=f.read(PART):
            sha=hashlib.sha1(b'blob '+str(len(data)).encode()+b'\0'+data).hexdigest()
            got=subprocess.check_output(['gh','api',f'repos/{REPO}/git/blobs','--input','-','--jq','.sha'],input=json.dumps({'encoding':'base64','content':__import__('base64').b64encode(data).decode()}).encode()).decode().strip()
            require(sha==got,'Incorrect part uploaded')
            parts.append(sha)
    MANIFEST.write_text(json.dumps(dict(file=apk.name,size=apk.stat().st_size,sha256=digest(apk),parts=parts),indent=2)+'\n')

def restoreDelta(base,target,m):
    """Copy unchanged ZIP payloads verbatim, including alignment and signing data in the literal spans."""
    import struct
    require(0<m['size']<=400000000 and 0<len(m['parts'])<=65,'Invalid size')
    require(digest(base)==m['baseSha'],'Incorrect base APK')
    patch=bytearray()
    for sha in m['parts']:
        require(re.fullmatch('[0-9a-f]{40}',sha),'Invalid part ID')
        chunk=subprocess.check_output(['gh','api','-H','Accept: application/vnd.github.raw+json',f'repos/{REPO}/git/blobs/{sha}'])
        require(len(chunk)<=PART and hashlib.sha1(b'blob '+str(len(chunk)).encode()+bytes(1)+chunk).hexdigest()==sha,'Wrong part')
        patch.extend(chunk)
    old=base.read_bytes()
    i=0
    with target.open('wb') as f:
        while i<len(patch):
            n,j,count=struct.unpack_from('<III',patch,i)
            i+=12
            require(i+n<=len(patch) and j+count<=len(old) and f.tell()+n+count<=m['size'],'Invalid span')
            f.write(patch[i:i+n])
            f.write(old[j:j+count])
            i+=n
    require(target.stat().st_size==m['size'] and digest(target)==m['sha256'],'APK verification failed')
    return target

def restore(d,m):
    if 'base' in m:
        src=PAT.fullmatch(m['base'])
        require(src and PAT.fullmatch(m['file']),'Invalid base')
        gh('release','download',f'studio-{src[1]}-{src[2]}','-p',m['base'],'-D',str(d))
        return restoreDelta(d/m['base'],d/m['file'],m)
    require(PAT.fullmatch(m['file']) and 0<m['size']<=400000000 and len(m['parts'])==(m['size']+PART-1)//PART,'Invalid manifest')
    apk=d/m['file']
    with apk.open('wb') as out:
        for sha in m['parts']:
            require(re.fullmatch('[0-9a-f]{40}',sha),'Invalid part ID')
            data=subprocess.check_output(['gh','api','-H','Accept: application/vnd.github.raw+json',f'repos/{REPO}/git/blobs/{sha}'])
            require(len(data)<=PART and hashlib.sha1(b'blob '+str(len(data)).encode()+b'\0'+data).hexdigest()==sha,'Incorrect part downloaded')
            out.write(data)
    require(apk.stat().st_size==m['size'] and digest(apk)==m['sha256'],'APK digest mismatch')
    return apk

def publish(d,apk=None):
    m=json.loads(MANIFEST.read_text()) if apk is None else dict(file=apk.name,sha256=digest(apk))
    match=PAT.fullmatch(m['file'])
    require(match,'Bad version')
    tag='studio-'+match[1]+'-'+match[2]
    releases=json.loads(gh('release','list','--limit','100','--json','tagName,isDraft,isPrerelease'))
    for r in releases:
        t=r['tagName']
        if r['isDraft'] or r['isPrerelease']:continue
        if t==tag:
            gh('release','download',tag,'-p',m['file'],'-D',str(d))
            require(digest(d/m['file'])==m['sha256'],'Build number already used')
            print('Already released',tag)
            return
        if re.fullmatch(r'studio-\d+\.\d+\.\d+-\d+',t):
            require(int(t.split('-')[-1])<int(match[2]),'Refusing to roll back the latest build')
    apk=apk or restore(d,m)
    files=verify(apk)
    if 'arm' in m:
        arm=d/(apk.stem+'-arm64.apk')
        require(arm.name==m['arm']['file'],'Unexpected ARM filename')
        restoreDelta(apk,arm,m['arm'])
        check=d/'arm'
        check.mkdir()
        shutil.copyfile(arm,check/apk.name)
        verify(check/apk.name)
        require("native-code: 'arm64-v8a'" in run('aapt','dump','badging',arm),'Unexpected ABI')
        files.append(arm)
    alias=d/ALIAS
    shutil.copyfile(apk,alias)
    files.append(alias)
    sums=d/'SHA256SUMS'
    sums.write_text(''.join(digest(p)+'  '+p.name+'\n' for p in files))
    sha=os.environ.get('GITHUB_SHA') or run('git','rev-parse','HEAD')
    if not any(r['tagName']==tag and r['isDraft'] for r in releases):
        gh('release','create',tag,'--draft','--target',sha,'--title','Orbit Studio '+match[1]+' and watch apps','--notes','Install one APK over your current app. For ARM64 phones prefer the arm64 APK when available. Orbit-Studio.apk is the universal build. Update watch apps in Studio. Firmware installation is separate.')
    gh('release','upload',tag,*files,sums,'--clobber')
    remote={i['name']:i for i in json.loads(gh('release','view',tag,'--json','assets'))['assets']}
    for p in files+[sums]:
        asset=remote[p.name]
        require(asset['size']==p.stat().st_size and (not asset.get('digest') or asset['digest']=='sha256:'+digest(p)),'Upload verification failed')
    print(gh('release','edit',tag,'--draft=false','--latest'))
    print(f'https://github.com/{REPO}/releases/latest/download/{ALIAS}')

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('mode',choices=['verify','stage','publish'])
    parser.add_argument('apk',type=Path,nargs='?')
    args=parser.parse_args()
    if args.mode=='publish':
        with tempfile.TemporaryDirectory() as d:publish(Path(d),args.apk)
    elif args.mode=='stage':stage(args.apk)
    else:print([p.name for p in verify(args.apk)])
