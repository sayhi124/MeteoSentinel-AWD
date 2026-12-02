"""Install official local Windows database runtimes for the integration verification."""
from pathlib import Path
import hashlib,json,subprocess,sys,urllib.request,zipfile
ROOT=Path(__file__).resolve().parents[1]
subprocess.run([sys.executable,str(ROOT/'scripts/activity-discovery-lab.py'),'setup'],cwd=ROOT,check=True)
runtime=ROOT/'.tools/mongodb-runtime'
runtime.mkdir(parents=True,exist_ok=True)
if not (runtime/'mongod.exe').exists():
    manifest=json.load(urllib.request.urlopen('https://downloads.mongodb.org/current.json',timeout=30))
    archive=next(d['archive'] for version in manifest['versions'] if version['version'].startswith('8.0.') for d in version['downloads'] if d.get('target')=='windows' and d.get('arch')=='x86_64' and d.get('edition')=='base')
    package=runtime/'mongodb.zip'
    urllib.request.urlretrieve(archive['url'],package)
    if hashlib.sha256(package.read_bytes()).hexdigest()!=archive['sha256']:raise RuntimeError('MongoDB SHA256 mismatch')
    with zipfile.ZipFile(package) as z:
        name=next(n for n in z.namelist() if n.endswith('/bin/mongod.exe'))
        (runtime/'mongod.exe').write_bytes(z.read(name))
    (runtime/'source.json').write_text(json.dumps(archive,indent=2))
subprocess.run(['npm.cmd','install','--prefix',str(ROOT/'.tools/postman'),'newman@6.2.1','playwright-core@1.65.2'],cwd=ROOT,check=True)
print('Local database runtimes, Newman and browser capture tools ready. Nothing was installed as a system service.')
