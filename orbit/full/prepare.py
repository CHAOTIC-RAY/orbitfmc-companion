"""Fetch Vela at a pinned revision and verify its runtime binaries before merging."""
from pathlib import Path
import argparse,hashlib,subprocess,zipfile
from urllib.request import urlopen
import sys
import ast

here=Path(__file__).resolve().parent
root=here.parents[1]
pin=next(ast.literal_eval(x.value) for x in ast.parse((here/'merge.py').read_text()).body if isinstance(x,ast.Assign) and getattr(x.targets[0],'id','')=='pin')
parser=argparse.ArgumentParser()
parser.add_argument('work',type=Path)
parser.add_argument('studio_apk',type=Path,help='Original signed Orbit Studio 0.9.0 APK')
args=parser.parse_args()
work=args.work.resolve()
work.mkdir(parents=True,exist_ok=True)
if hashlib.sha256(args.studio_apk.read_bytes()).hexdigest()!='c4310dce91f2041798441b1d64366f71955434f672dad2e01435d76bc9a07bc9':
    sys.exit('Expected the unmodified Orbit-Studio-0.9.0-12.apk')
with zipfile.ZipFile(args.studio_apk) as apk:
    for name in ['orbit-wp2.bin','wp2-restore.bin']:
        path=root/'android/app/src/main/assets'/name
        path.parent.mkdir(exist_ok=True,parents=True)
        data=apk.read('assets/'+name)
        if path.exists() and path.read_bytes()!=data:
            sys.exit('Refusing to replace a different local firmware image')
        if not path.exists():path.write_bytes(data)
source=work/'vela'
if not source.exists():
    subprocess.run(['git','init',source],check=True)
    subprocess.run(['git','-C',source,'fetch','--depth=1','https://github.com/arunk140/esp32-vela.git',pin],check=True)
    subprocess.run(['git','-C',source,'checkout','--detach',pin],check=True)
for row in (here/'dependencies.sha256').read_text().splitlines():
    sha,name=row.split()
    f=source/name
    if f.exists():
        if hashlib.sha256(f.read_bytes()).hexdigest()!=sha:sys.exit('Wrong runtime version '+name)
        continue
    tag='obf-runtime' if f.suffix=='.jar' else ('tts-runtime' if 'sherpa' in name else 'cronet-runtime')
    for repo in ['arunk140/esp32-vela','PimpinPumpkin/Vela']:
        try:
            with urlopen(f'https://github.com/{repo}/releases/download/{tag}/{f.name}',timeout=100) as req:
                data=req.read(70000000)
        except OSError:continue
        if hashlib.sha256(data).hexdigest()!=sha:continue
        f.parent.mkdir(exist_ok=True,parents=True)
        f.write_bytes(data)
        break
    else:sys.exit('Verified runtime unavailable for '+name)
target=work/'orbitride'
if target.exists():sys.exit('Choose a fresh build folder to prevent mixing revisions')
subprocess.run([sys.executable,here/'merge.py',source,target],check=True)
