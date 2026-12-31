"""Generate a small Studio update using the existing firmware assets."""
import gzip,hashlib,struct,zipfile
from pathlib import Path
import publish

def delta(apk):
    data=apk.read_bytes()
    sha=hashlib.sha256(data).hexdigest()
    match=publish.PAT.fullmatch(apk.name)
    chunks=[]
    end=0
    with zipfile.ZipFile(apk) as z:
        for asset in ('orbit-wp2.bin','wp2-restore.bin'):
            f=z.getinfo('assets/'+asset)
            assert f.compress_type==zipfile.ZIP_STORED
            pos=f.header_offset+30+sum(struct.unpack_from('<HH',data,f.header_offset+26))
            assert pos>end and data[pos:pos+f.file_size]==z.read(f)
            chunks.append(data[end:pos])
            end=pos+f.file_size
    chunks.append(data[end:])
    payload=gzip.compress(b''.join(struct.pack('>I',len(c))+c for c in chunks),mtime=0)
    assert len(payload)<=12000000
    out=Path('orbit/studio')
    out.mkdir(exist_ok=True)
    (out/(sha+'.gz')).write_bytes(payload)
    (out/'latest.txt').write_text(f'OrbitUpdate1 {match[1]} {match[2]} {sha} {len(payload)}\n')
    print(sha,len(payload))
if __name__=='__main__':
    apk=publish.apks()[-1]
    publish.verify(apk)
    delta(apk)
