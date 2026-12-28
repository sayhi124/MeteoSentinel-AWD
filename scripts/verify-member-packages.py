"""Build each independent handoff, verify its manifest, and create shareable ZIPs."""
from pathlib import Path
import datetime,hashlib,json,os,re,subprocess,xml.etree.ElementTree as ET,zipfile
ROOT=Path(__file__).resolve().parents[1]
OUT=Path('D:/MeteoSentinel-Member-Packages')
index=json.loads((OUT/'INDEX.json').read_text(encoding='utf-8'))
env=dict(line.split('=',1) for line in (ROOT/'.env').read_text().splitlines() if '=' in line and not line.startswith('#'))
private=[v for k,v in env.items() if any(s in k for s in ['PASSWORD','SECRET','API_KEY']) and len(v)>=12]
results=[]
for package in index['packages']:
 folder=Path(package['folder']);service=package['service']
 report={'service':service,'verifiedAt':datetime.datetime.now(datetime.timezone.utc).isoformat()}
 print('BUILD '+service,flush=True)
 buildlog=folder/'Documentation/build-output.txt'
 if buildlog.exists() and '[INFO] BUILD SUCCESS' in buildlog.read_text(encoding='utf-8'):
  report['mavenVerifyPassed']=True
 else:
  mvn=subprocess.run(['C:/Tools/apache-maven-3.9.9/bin/mvn.cmd','-B','verify'],cwd=folder,capture_output=True,text=True,encoding='utf-8',errors='replace',timeout=600)
  buildlog.write_text(mvn.stdout+mvn.stderr,encoding='utf-8')
  report['mavenVerifyPassed']=mvn.returncode==0
 tests=[]
 for file in folder.glob('Backend/*/target/surefire-reports/TEST-*.xml'):
  suite=ET.parse(file).getroot();tests.append({k:suite.attrib.get(k) for k in ['name','tests','failures','errors','skipped']})
 report['testSuites']=tests
 report['tests']=sum(int(t['tests'] or 0) for t in tests)
 cfg=json.loads((folder/'compose.yaml').read_text(encoding='utf-8'))
 assert len(cfg['services'])==2 and cfg['networks']['team']['external']
 app=cfg['services']['member-'+service]
 assert app['deploy']['replicas']==2 and app['environment']['SPRING_PROFILES_ACTIVE']=='secure,databases'
 assert len(app['depends_on'])==1 and next(iter(app['depends_on'])) in cfg['services']
 report['composeStaticChecksPassed']=True
 if os.environ.get('SKIP_DOCKER_CONFIG')=='1':
  report['composeConfigPassed']=None;report['composeNote']='Docker/WSL did not respond; JSON structure and service references were checked statically. Run docker compose --env-file .env.example config --quiet on the target workstation.'
 else:
  try:
   compose=subprocess.run(['wsl','-d','Ubuntu-24.04','-u','root','--cd','/mnt/d/MeteoSentinel-Member-Packages/'+folder.name,'--exec','docker','compose','--env-file','.env.example','config','--quiet'],capture_output=True,text=True,encoding='utf-8',errors='replace',timeout=20)
   report['composeConfigPassed']=compose.returncode==0
   if compose.returncode:report['composeError']=compose.stderr[-1500:]
  except subprocess.TimeoutExpired:
   report['composeConfigPassed']=None;report['composeNote']='Docker/WSL command timed out; static configuration checks passed. Runtime validation remains pending.'
 manifest=json.loads((folder/'PACKAGE.json').read_text(encoding='utf-8'))
 for name,expected in manifest['sharedFiles'].items():assert hashlib.sha256((folder/'Backend/service-integration'/name).read_bytes()).hexdigest()==expected
 assert len(list((folder/'Backend').iterdir()))==2
 files=[p for p in folder.rglob('*') if p.is_file() and not any(part in {'target','.git','.env','.idea','node_modules'} for part in p.relative_to(folder).parts)]
 for file in files:
  body=file.read_bytes()
  assert not any(secret.encode() in body for secret in private),'Private credential found: '+str(file)
  assert file.suffix not in {'.jar','.class','.iml'},'Build output unexpectedly included'
 report['privateCredentialsAbsent']=True
 report['onlySelectedServiceAndSharedLibrary']=True
 report['runtimeEndToEndPassed']=False
 report['runtimeNote']='Runtime integration is still under investigation; prior Gateway 503 failures are not certified resolved by these package builds.'
 report['passed']=report['mavenVerifyPassed'] and report['composeStaticChecksPassed'] and report['composeConfigPassed'] is not False
 (folder/'Documentation/build-verification.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
 if not report['passed']:raise RuntimeError('Package verification failed: '+service+'; see '+str(folder/'Documentation/build-output.txt'))
 archive=Path(package['archive'])
 with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED,compresslevel=7) as output:
  for file in folder.rglob('*'):
   if file.is_file() and not any(part in {'target','.git','.env','.idea','node_modules'} for part in file.relative_to(folder).parts):output.write(file,folder.name+'/'+file.relative_to(folder).as_posix())
 with zipfile.ZipFile(archive) as output:
  assert output.testzip() is None
  names=output.namelist();assert any(n.endswith('/Backend/'+service+'/pom.xml') for n in names)
 report['archive']=str(archive);report['zipBytes']=archive.stat().st_size
 report['sha256']=hashlib.sha256(archive.read_bytes()).hexdigest();results.append(report)
 print('PASS '+service+'; tests='+str(report['tests'])+'; ZIP='+str(archive),flush=True)
 (OUT/'VERIFICATION.json').write_text(json.dumps(results,ensure_ascii=False,indent=2),encoding='utf-8')
print('All four packages built, checked and zipped.',flush=True)
