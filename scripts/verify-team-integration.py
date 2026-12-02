"""Live Windows integration test: Eureka, Gateway, Activity/Qdrant, Forecast/MongoDB, DataHub scaffold."""
from pathlib import Path
import datetime,json,os,re,socket,subprocess,time,urllib.request,urllib.error

ROOT=Path(__file__).resolve().parents[1]
RUN=ROOT/'.run'/('team-integration-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
PROCESSES={}
CHECKS=[]
NO_WINDOW=getattr(subprocess,'CREATE_NO_WINDOW',0)
GATEWAY='http://127.0.0.1:8180'

def request(url,method='GET',body=None):
    req=urllib.request.Request(url,data=None if body is None else json.dumps(body).encode(),method=method,headers={'Content-Type':'application/json','Accept':'application/json'})
    try:r=urllib.request.urlopen(req,timeout=75)
    except urllib.error.HTTPError as e:r=e
    with r:
        raw=r.read()
        try:data=json.loads(raw) if raw else None
        except ValueError:data=raw.decode(errors='replace')
        return r.status,data

def wait(check,label,seconds=90):
    deadline=time.monotonic()+seconds
    while time.monotonic()<deadline:
        try:
            if check():return
        except (OSError,KeyError,TypeError):pass
        time.sleep(1)
    raise RuntimeError('Timed out: '+label)

def record(name,condition,evidence=None):
    if not condition:raise AssertionError(name+': '+str(evidence))
    CHECKS.append({'name':name,'passed':True,'evidence':evidence});print('PASS '+name,flush=True)

def start(name,args):
    with (RUN/(name+'.log')).open('ab') as log:
        PROCESSES[name]=subprocess.Popen(args,cwd=RUN,stdout=log,stderr=subprocess.STDOUT,creationflags=NO_WINDOW)

def stop(name):
    p=PROCESSES.pop(name,None)
    if p is not None and p.poll() is None:
        subprocess.run(['taskkill','/PID',str(p.pid),'/T','/F'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,creationflags=NO_WINDOW,check=True);p.wait(timeout=20)

def app(name,module,port,extra=(),wait_ready=True):
    jar=ROOT/'Backend'/module/'target'/(module+'-1.0.0-SNAPSHOT.jar')
    start(name,['java','-Xms32m','-Xmx192m','-XX:ActiveProcessorCount=2','-jar',str(jar),
        '--server.port='+str(port),'--spring.config.import=','--spring.cloud.config.enabled=false',
        '--spring.cloud.config.import-check.enabled=false','--eureka.client.service-url.defaultZone=http://127.0.0.1:8762/eureka/',
        '--eureka.client.registry-fetch-interval-seconds=2','--eureka.client.initial-instance-info-replication-interval-seconds=1',
        '--eureka.client.instance-info-replication-interval-seconds=2','--eureka.instance.lease-renewal-interval-in-seconds=2',
        '--eureka.instance.lease-expiration-duration-in-seconds=6',*extra])
    if wait_ready:wait(lambda:request(f'http://127.0.0.1:{port}/actuator/health')[0]==200,name+' health')

def registry():
    status,data=request('http://127.0.0.1:8762/eureka/apps')
    return {a['name'].lower():a for a in data['applications']['application']} if status==200 else {}

def run():
    for port in (8180,8762,8211,8212,8213,8214,8215,8216,8217,8232,27028,6343,6344):
        with socket.socket() as s:
            if s.connect_ex(('127.0.0.1',port))==0:raise RuntimeError(f'Port {port} occupied; no existing process stopped')
    RUN.mkdir(parents=True)
    report={'checks':CHECKS,'datahubStatus':'remote branch identical to main; scaffold only','startedAt':datetime.datetime.now(datetime.timezone.utc).isoformat()}
    try:
        mongo=ROOT/'.tools/mongodb-runtime/mongod.exe';qdrant=ROOT/'.tools/qdrant-runtime/qdrant.exe'
        if not mongo.exists() or not qdrant.exists():raise RuntimeError('Install official MongoDB and Qdrant runtimes in .tools first; see integration guide')
        (RUN/'mongo').mkdir()
        start('mongo',[str(mongo),'--dbpath',str(RUN/'mongo'),'--bind_ip','127.0.0.1','--port','27028'])
        def mongo_ready():
            with socket.socket() as s:return s.connect_ex(('127.0.0.1',27028))==0
        wait(mongo_ready,'MongoDB')
        (RUN/'qdrant.yaml').write_text('storage:\n  storage_path: ./qdrant-storage\n  snapshots_path: ./snapshots\nservice:\n  host: 127.0.0.1\n  http_port: 6343\n  grpc_port: 6344\ntelemetry_disabled: true\n')
        start('qdrant',[str(qdrant),'--config-path',str(RUN/'qdrant.yaml')]);wait(lambda:request('http://127.0.0.1:6343/readyz')[0]==200,'Qdrant')
        app('eureka','eureka-server',8762,['--spring.profiles.active=discovery-lab'])
        app('activity','activity-service',8216,['--spring.profiles.active=discovery-lab','--activity.qdrant.url=http://127.0.0.1:6343'],wait_ready=False)
        mongo_uri='mongodb://127.0.0.1:27028/team_integration?serverSelectionTimeoutMS=2000'
        app('forecast-a','forecast-service',8212,['--spring.data.mongodb.uri='+mongo_uri],wait_ready=False)
        app('forecast-b','forecast-service',8232,['--spring.data.mongodb.uri='+mongo_uri],wait_ready=False)
        app('datahub','datahub-service',8217,['--spring.profiles.active=integration'],wait_ready=False)
        for name,port in [('weather',8211),('alert',8213),('air-quality',8214),('user',8215)]:
            app(name,name+'-service',port,['--spring.profiles.active=local,integration'],wait_ready=False)
        for port in (8211,8212,8213,8214,8215,8216,8217,8232):
            wait(lambda p=port:request(f'http://127.0.0.1:{p}/actuator/health')[0]==200,'service on '+str(port))
        app('gateway','api-gateway',8180,['--spring.profiles.active=integration','--spring.cloud.loadbalancer.cache.enabled=false'])
        wait(lambda:set(['activity-service','forecast-service','datahub-service','api-gateway']).issubset(registry()),'all Eureka registrations')
        instances=registry()['forecast-service']['instance'];instances=instances if isinstance(instances,list) else [instances]
        record('Shared Eureka contains all services and two Forecast instances',len(instances)==2,{'applications':list(registry()),'forecastInstances':len(instances)})
        wait(lambda:request(GATEWAY+'/api/datahub/design')[0]==200,'Gateway discovery cache')
        record('DataHub scaffold reachable through Gateway',request(GATEWAY+'/api/datahub/design')[1]['service']=='datahub-service')
        record('DataHub unfinished endpoint returns honest 501',request(GATEWAY+'/api/datahub')[0]==501)
        activity={'name':'Team cycling','description':'Integration test','category':'CYCLE','durationMinutes':30,'minTemperatureC':5,'maxTemperatureC':30,'maxWindKmh':20,'maxRainMm':1,'tags':['test']}
        status,a=request(GATEWAY+'/api/activities','POST',activity);record('Activity CREATE through Gateway/Eureka/Qdrant',status==201,{'status':status})
        aid=a['id'];record('Activity READ through Gateway',request(GATEWAY+'/api/activities/'+aid)[1]['details']['name']=='Team cycling')
        changed={**activity,'name':'Team cycling updated'};record('Activity UPDATE through Gateway',request(GATEWAY+'/api/activities/'+aid,'PUT',changed)[0]==200)
        record('Activity LIST through Gateway',any(x['id']==aid for x in request(GATEWAY+'/api/activities')[1]['items']))
        forecast={'issuedAt':'2026-12-02T12:00:00Z','hours':[{'validAt':'2026-12-02T13:00:00Z','rainMm':0.0,'apparentC':20.0}]}
        status,f=request(GATEWAY+'/api/forecasts/TUNIS/runs','POST',forecast);record('Forecast CREATE through Gateway/Eureka/MongoDB',status==201,{'status':status})
        fid=f['id'];base=GATEWAY+'/api/forecasts/TUNIS/runs/'+fid
        record('Forecast READ through Gateway',request(base)[1]['id']==fid)
        record('Forecast current and history through Gateway',request(GATEWAY+'/api/forecasts/TUNIS')[1]['id']==fid and len(request(GATEWAY+'/api/forecasts/TUNIS/runs')[1])==1)
        forecast['hours'][0]['apparentC']=22.0
        record('Forecast UPDATE persisted in MongoDB',request(base,'PUT',forecast)[1]['hours'][0]['apparentC']==22.0)
        for service,path in [('activity','/api/activities'),('forecast','/api/forecasts/{city}'),('weather','/api/weather/design'),('alert','/api/alerts/design'),('air-quality','/api/air-quality/design'),('user','/api/users/design'),('datahub','/api/datahub/design')]:
            status,doc=request(GATEWAY+'/openapi/'+service)
            record(service+' OpenAPI available through shared Gateway',status==200 and path in doc.get('paths',{}))
            record(service+' Swagger Try-it-out stays on Gateway origin',all(s.get('url')=='/' for s in doc.get('servers',[])) and bool(doc.get('servers')))
        status,cfg=request(GATEWAY+'/v3/api-docs/swagger-config')
        record('Unified Swagger lists all seven services',status==200 and len(cfg.get('urls',[]))==7)
        record('Swagger UI served by shared Gateway',request(GATEWAY+'/swagger-ui/index.html')[0]==200)
        for _ in range(8):request(GATEWAY+'/api/forecasts/TUNIS')
        wait(lambda:'Load balancing forecast-service = RoundRobinLoadBalancer' in (RUN/'gateway.log').read_text(errors='replace'),'default strategy startup log')
        log=(RUN/'gateway.log').read_text(errors='replace')
        record('Default strategy logged as RoundRobinLoadBalancer','Load balancing forecast-service = RoundRobinLoadBalancer' in log)
        ports=re.findall(r'url chosen: http://127\.0\.0\.1:(8212|8232)/api/forecasts/TUNIS\s',log)[-8:]
        record('Default Round Robin reaches both registered Forecast instances',len(ports)==8 and set(ports)=={'8212','8232'},{'selectedPorts':ports})
        stop('gateway')
        app('gateway-random','api-gateway',8180,['--spring.profiles.active=integration,random','--spring.cloud.loadbalancer.cache.enabled=false'])
        wait(lambda:request(GATEWAY+'/api/forecasts/TUNIS')[0]==200,'random Gateway routes')
        for _ in range(20):request(GATEWAY+'/api/forecasts/TUNIS')
        wait(lambda:'Load balancing datahub-service = RoundRobinLoadBalancer' in (RUN/'gateway-random.log').read_text(errors='replace'),'random strategy startup log')
        log=(RUN/'gateway-random.log').read_text(errors='replace')
        record('Random enabled only for Forecast; other services RoundRobin',all(x in log for x in ['forecast-service = RandomLoadBalancer','activity-service = RoundRobinLoadBalancer','datahub-service = RoundRobinLoadBalancer']))
        record('Random Gateway reached both actual Forecast instances',all(re.search(r'LoadBalancerClientFilter url chosen:.*:'+str(port)+r'/',log) for port in (8212,8232)))
        stop('activity');app('activity','activity-service',8216,['--spring.profiles.active=discovery-lab','--activity.qdrant.url=http://127.0.0.1:6343'])
        wait(lambda:request(GATEWAY+'/api/activities/'+aid)[0]==200,'Activity re-registration reaches Gateway after restart')
        record('Activity update survives process restart',request(GATEWAY+'/api/activities/'+aid)[1]['details']['name']==changed['name'])
        stop('forecast-a');app('forecast-a','forecast-service',8212,['--spring.data.mongodb.uri='+mongo_uri])
        record('Forecast update survives process restart',request('http://127.0.0.1:8212/api/forecasts/TUNIS/runs/'+fid)[1]['hours'][0]['apparentC']==22.0)
        record('Activity DELETE through Gateway',request(GATEWAY+'/api/activities/'+aid,'DELETE')[0]==204)
        record('Forecast DELETE through Gateway',request(base,'DELETE')[0]==204)
        record('Deleted Forecast returns 404',request(base)[0]==404)
        newman=ROOT/'.tools/postman/node_modules/newman/bin/newman.js'
        completed=subprocess.run(['node',str(newman),'run',str(ROOT/'Documentation/Integration/Team-Integration.postman_collection.json'),
            '--reporters','cli,json','--reporter-json-export',str(RUN/'newman-report.json')],cwd=ROOT,capture_output=True,text=True,creationflags=NO_WINDOW)
        (RUN/'newman-output.txt').write_text(completed.stdout+completed.stderr,encoding='utf-8')
        record('Exported Postman collection executed successfully with Newman',completed.returncode==0,{'exitCode':completed.returncode})
        capture=subprocess.run(['node',str(ROOT/'scripts/capture-swagger.cjs'),str(RUN)],cwd=ROOT,capture_output=True,text=True,creationflags=NO_WINDOW)
        record('Unified Swagger portal captured from real browser',capture.returncode==0,{'output':capture.stdout,'error':capture.stderr})
        # The actual downstream JVMs stop; no mock server participates in this test.
        stop('forecast-a');stop('forecast-b')
        fallback=[]
        for _ in range(6):
            code,body=request(GATEWAY+'/api/forecasts/TUNIS');fallback.append({'status':code,'body':body})
        state=request(GATEWAY+'/api/gateway/resilience/forecast')[1]
        record('Forecast outage returns explicit degraded 503',all(x['status']==503 and x['body'].get('degraded') is True for x in fallback),fallback)
        record('Circuit breaker opens and rejects further calls',state.get('state')=='OPEN' and state.get('notPermittedCalls',0)>0,state)
        app('forecast-a','forecast-service',8212,['--spring.data.mongodb.uri='+mongo_uri])
        wait(lambda:request(GATEWAY+'/api/forecasts/TUNIS/runs')[0]==200,'Forecast circuit recovery')
        request(GATEWAY+'/api/forecasts/TUNIS/runs')
        wait(lambda:request(GATEWAY+'/api/gateway/resilience/forecast')[1].get('state')=='CLOSED','circuit CLOSED after successful probes')
        record('Circuit breaker recovers to CLOSED after Forecast restart',True)
        report['passed']=True
    except Exception as e:
        report['passed']=False;report['failure']=str(e);raise
    finally:
        for name in list(reversed(PROCESSES)):stop(name)
        report['finishedAt']=datetime.datetime.now(datetime.timezone.utc).isoformat()
        (RUN/'report.json').write_text(json.dumps(report,indent=2),encoding='utf-8');print('Report: '+str(RUN/'report.json'),flush=True)

if __name__=='__main__':run()
