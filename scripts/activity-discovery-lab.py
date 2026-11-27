"""Isolated Chapter 4 lab: Eureka + real Qdrant + two Activity JVMs (Windows)."""
from pathlib import Path
import argparse,datetime,hashlib,json,os,subprocess,time,urllib.request,urllib.error,zipfile

ROOT=Path(__file__).resolve().parents[1]
RUN=ROOT/'.run/activity-discovery-lab'
STATE=RUN/'processes.json'
RUNTIME=ROOT/'.tools/qdrant-runtime'
ARCHIVE='qdrant-x86_64-pc-windows-msvc.zip'
QDRANT_SHA='feaeb25c1d2a17fb787f9053de0fa9732bab74ff7e580135fd49e796a889ab91'
QDRANT_URL='https://github.com/qdrant/qdrant/releases/download/v1.15.5/'+ARCHIVE
NO_WINDOW=getattr(subprocess,'CREATE_NO_WINDOW',0)
REPORT=[]

def read_state():return json.loads(STATE.read_text()) if STATE.exists() else {}
def save_state(s):RUN.mkdir(parents=True,exist_ok=True);STATE.write_text(json.dumps(s,indent=2))
def request(url,method='GET',data=None,headers=None):
    body=None if data is None else json.dumps(data).encode()
    req=urllib.request.Request(url,data=body,method=method,headers={'Accept':'application/json','Content-Type':'application/json',**(headers or {})})
    try:
        with urllib.request.urlopen(req,timeout=8) as r:code=r.status;b=r.read();response_headers=dict(r.headers)
    except urllib.error.HTTPError as e:code=e.code;b=e.read();response_headers=dict(e.headers)
    try:payload=json.loads(b)
    except (ValueError,UnicodeDecodeError):payload=b.decode(errors='replace')
    return code,payload,response_headers
def wait(check,label,seconds=60):
    deadline=time.monotonic()+seconds
    last=None
    while time.monotonic()<deadline:
        try:
            value=check()
            if value:return value
        except Exception as e:last=type(e).__name__
        time.sleep(1)
    raise RuntimeError('Timed out: '+label+'; last error '+str(last))
def record(name,evidence):
    REPORT.append({'check':name,'passed':True,'evidence':evidence});print('PASS '+name,flush=True)
def ensure_free(port):
    import socket
    with socket.socket() as s:
        if s.connect_ex(('127.0.0.1',port))==0:raise RuntimeError(f'Port {port} already occupied; no existing process was stopped')
def setup():
    if os.name!='nt':raise RuntimeError('This setup script targets Windows. See the Docker alternative in the service README.')
    RUNTIME.mkdir(parents=True,exist_ok=True);p=RUNTIME/ARCHIVE
    if not p.exists():urllib.request.urlretrieve(QDRANT_URL,p)
    if hashlib.sha256(p.read_bytes()).hexdigest()!=QDRANT_SHA:raise RuntimeError('Qdrant release checksum mismatch')
    if not (RUNTIME/'qdrant.exe').exists():
        with zipfile.ZipFile(p) as z:
            for member in z.namelist():
                if not (RUNTIME/member).resolve().is_relative_to(RUNTIME.resolve()):raise RuntimeError('Unsafe archive path')
            z.extractall(RUNTIME)
    print('Official Qdrant 1.15.5 ready; SHA-256 verified',flush=True)
def spawn(name,args,identity):
    RUN.mkdir(parents=True,exist_ok=True)
    with (RUN/(name+'.log')).open('ab') as log:
        p=subprocess.Popen(args,cwd=RUN,stdout=log,stderr=subprocess.STDOUT,creationflags=NO_WINDOW)
    state=read_state();state[name]={'pid':p.pid,'identity':identity,'command':args};save_state(state)
    return p.pid
def stop_one(name):
    state=read_state();entry=state.get(name)
    if not entry:return
    pid=entry['pid']
    # Check process identity before stopping a stored PID that might have been reused.
    query=f"Get-CimInstance Win32_Process -Filter 'ProcessId={pid}' | Select-Object -ExpandProperty CommandLine"
    result=subprocess.run(['powershell','-NoProfile','-Command',query],capture_output=True,text=True,creationflags=NO_WINDOW)
    cmd=result.stdout.strip().replace('/','\\')
    if cmd and entry['identity'].replace('/','\\') not in cmd:raise RuntimeError('PID identity mismatch: '+name)
    if cmd:subprocess.run(['taskkill','/PID',str(pid),'/T','/F'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,creationflags=NO_WINDOW,check=True)
    state.pop(name,None);save_state(state)
def qdrant_start():
    ensure_free(6333);ensure_free(6334);setup();RUN.mkdir(parents=True,exist_ok=True)
    config=RUN/'qdrant.yaml'
    config.write_text('storage:\n  storage_path: ./qdrant-storage\n  snapshots_path: ./qdrant-snapshots\nservice:\n  host: 127.0.0.1\n  http_port: 6333\n  grpc_port: 6334\ntelemetry_disabled: true\n',encoding='utf-8')
    spawn('qdrant',[str(RUNTIME/'qdrant.exe'),'--config-path',str(config)],str(config))
    wait(lambda:request('http://127.0.0.1:6333/readyz')[0]==200,'Qdrant readiness',30)
def jar(module):
    p=ROOT/'Backend'/module/'target'/(module+'-1.0.0-SNAPSHOT.jar')
    if not p.exists():raise RuntimeError('Build first: mvn -pl Backend/activity-service,Backend/eureka-server -am verify')
    return str(p)
def instance_start(name,port):
    ensure_free(port)
    args=['java','-Xms32m','-Xmx192m','-XX:ActiveProcessorCount=2','-jar',jar('activity-service'),
          '--spring.profiles.active=discovery-lab','--server.port='+str(port),'--spring.config.import=',
          '--spring.cloud.config.enabled=false','--eureka.client.initial-instance-info-replication-interval-seconds=1',
          '--eureka.client.instance-info-replication-interval-seconds=2','--eureka.instance.lease-renewal-interval-in-seconds=2',
          '--eureka.instance.lease-expiration-duration-in-seconds=6','--eureka.client.registry-fetch-interval-seconds=2',
          '--spring.cloud.loadbalancer.cache.enabled=false','--eureka.instance.instance-id=activity-service:'+str(port),
          '--eureka.instance.metadata-map.lab=activity-discovery','--activity.qdrant.url=http://127.0.0.1:6333',
          # Test harness only: graceful context closure exercises the real Eureka cancellation hook.
          '--management.endpoint.shutdown.access=unrestricted',
          '--management.endpoints.web.exposure.include=health,info,metrics,loggers,shutdown']
    spawn(name,args,'--eureka.instance.instance-id=activity-service:'+str(port))
    wait(lambda:request('http://127.0.0.1:'+str(port)+'/actuator/health')[0]==200,name+' health',70)
def registrations():
    code,data,_=request('http://127.0.0.1:8761/eureka/apps/ACTIVITY-SERVICE')
    if code==404:return {}
    if code!=200:raise RuntimeError('Eureka registry HTTP '+str(code))
    rows=data['application']['instance'];rows=rows if isinstance(rows,list) else [rows]
    return {r['instanceId']:r for r in rows}
def all_status(value):
    r=registrations();return len(r)==2 and all(x['status']==value for x in r.values())
def start():
    if read_state():raise RuntimeError('A lab state exists. Use status or stop before starting a new run.')
    for p in [8761,6333,6334,8216,8218]:ensure_free(p)
    qdrant_start()
    spawn('eureka',['java','-Xms32m','-Xmx192m','-XX:ActiveProcessorCount=2','-jar',jar('eureka-server'),'--spring.profiles.active=discovery-lab'],jar('eureka-server'))
    wait(lambda:request('http://127.0.0.1:8761/actuator/health')[0]==200,'Eureka',50)
    instance_start('activity-a',8216);instance_start('activity-b',8218)
    wait(lambda:all_status('UP'),'two registered UP instances',50)
    print('Dashboard: http://127.0.0.1:8761\nActivity A: http://127.0.0.1:8216/actuator/health\nActivity B: http://127.0.0.1:8218/actuator/health',flush=True)
def verify():
    wait(lambda:all_status('UP'),'two initial UP registrations')
    registry=registrations()
    record('Two unique Activity registrations',{'instances':list(registry),'statuses':[x['status'] for x in registry.values()]})
    for r in registry.values():
        assert r['healthCheckUrl'].endswith('/actuator/health');assert r['statusPageUrl'].endswith('/actuator/info')
    record('Eureka metadata links to health and info',True)
    # Application-list responses are cached by Eureka. The per-instance resource exposes the current lease.
    def renewal(instance_id):return request('http://127.0.0.1:8761/eureka/apps/ACTIVITY-SERVICE/'+instance_id)[1]['instance']['leaseInfo']['lastRenewalTimestamp']
    renewed={k:renewal(k) for k in registry}
    wait(lambda:all(renewal(k)>v for k,v in renewed.items()),'heartbeats observed',15)
    record('Actual heartbeat renewals',True)
    for p in [8216,8218]:
        code,health,_=request(f'http://127.0.0.1:{p}/actuator/health');assert code==200
        assert health['components']['qdrant']['status']=='UP'
        assert request(f'http://127.0.0.1:{p}/actuator/health/readiness')[0]==200
        assert request(f'http://127.0.0.1:{p}/actuator/health/liveness')[0]==200
    record('Real Qdrant health and readiness',{'database':'Qdrant 1.15.5 native process','fixture':False})
    info=request('http://127.0.0.1:8216/actuator/info')[1];assert info['app']['owner']=='Mohamed Aziz Sayhi'
    code,hello,headers=request('http://127.0.0.1:8216/api/activities/hello',headers={'X-Correlation-Id':'chapter4-request'})
    assert code==200 and headers.get('X-Correlation-Id')=='chapter4-request'
    assert request('http://127.0.0.1:8216/actuator/metrics/jvm.memory.used')[0]==200
    assert request('http://127.0.0.1:8216/actuator/metrics/http.server.requests?tag=status:200')[0]==200
    assert request('http://127.0.0.1:8216/actuator/env')[0]==404
    record('Info, JVM/HTTP metrics, correlation and no env exposure',True)
    logger='tn.esprit.meteosentinel.observability.RequestCorrelationFilter';url='http://127.0.0.1:8216/actuator/loggers/'+logger
    original=request(url)[1].get('configuredLevel')
    assert request(url,'POST',{'configuredLevel':'DEBUG'})[0]==204
    assert request(url)[1]['configuredLevel']=='DEBUG'
    assert request(url,'POST',{'configuredLevel':original})[0]==204
    record('Runtime logger change and restoration',True)
    wait(lambda:len(request('http://127.0.0.1:8216/api/activities/discovery/instances')[1])==2,'consumer registry cache sees both')
    ports=set()
    for _ in range(10):
        code,result,_=request('http://127.0.0.1:8216/api/activities/discovery/call');assert code==200;ports.add(result['port'])
    assert ports=={8216,8218},ports
    record('OpenFeign discovery and load balancing by logical name',{'responsePorts':sorted(ports)})
    # The shared real database is deliberately stopped; both dependent replicas must become unhealthy.
    stop_one('qdrant')
    try:
        wait(lambda:request('http://127.0.0.1:8216/actuator/health')[0]==503,'database failure causes health 503',15)
        assert request('http://127.0.0.1:8216/actuator/health/readiness')[0]==503
        assert request('http://127.0.0.1:8216/actuator/health/liveness')[0]==200
        wait(lambda:all_status('DOWN'),'Actuator status propagated to Eureka',40)
        wait(lambda:not request('http://127.0.0.1:8216/api/activities/discovery/instances')[1],'unhealthy instances removed from consumer cache',40)
        assert request('http://127.0.0.1:8216/api/activities/discovery/call')[0]==503
        record('Real database outage: health/readiness DOWN, liveness UP, Eureka DOWN, consumer excludes instances',True)
    finally:qdrant_start()
    wait(lambda:all_status('UP'),'database recovery propagates UP',40)
    record('Database recovery without restarting Activity',True)
    # Graceful application-context closure triggers Eureka DELETE automatically.
    assert request('http://127.0.0.1:8218/actuator/shutdown','POST',{})[0]==200
    wait(lambda:'activity-service:8218' not in registrations(),'graceful cancellation',30)
    state=read_state();state.pop('activity-b',None);save_state(state)
    record('Graceful shutdown cancels the Eureka registration',True)
    wait(lambda:request('http://127.0.0.1:8216/api/activities/discovery/call')[1].get('port')==8216,'remaining healthy instance',35)
    instance_start('activity-b',8218);wait(lambda:all_status('UP'),'second instance restarted',40)
    stop_one('activity-b')
    wait(lambda:'activity-service:8218' not in registrations(),'lease expiry and eviction after process crash',40)
    record('Abrupt crash removed by lease expiry/eviction',{'labLeaseSeconds':6,'labEvictionIntervalMs':1000,'selfPreservation':'disabled only in lab'})
    instance_start('activity-b',8218);wait(lambda:all_status('UP'),'restore two healthy instances',40)
    assert request('http://127.0.0.1:8216/api/activities/recommendations')[0]==501
    record('Business recommendations still honestly return 501',True)
    result={'verifiedAt':datetime.datetime.now(datetime.timezone.utc).isoformat(),'profile':'discovery-lab','realQdrant':True,'checks':REPORT,'finalInstances':list(registrations())}
    (RUN/'verification.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
    print('Verification report: '+str(RUN/'verification.json'),flush=True)
def stop():
    for name in ['activity-a','activity-b','eureka','qdrant']:stop_one(name)
    print('Only tracked lab processes stopped',flush=True)
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('action',choices=['setup','start','verify','stop','status','qdrant-stop','qdrant-start'])
    action=parser.parse_args().action
    {'setup':setup,'start':start,'verify':verify,'stop':stop,'status':lambda:print(json.dumps(registrations(),indent=2)),'qdrant-stop':lambda:stop_one('qdrant'),'qdrant-start':qdrant_start}[action]()
if __name__=='__main__':main()
