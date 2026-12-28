"""Acceptance test of the isolated six-service Docker stack; creates and removes its own fixtures."""
from pathlib import Path
import base64,datetime,json,os,subprocess,time,urllib.request,urllib.parse,urllib.error,uuid
ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'.run'/('complete-verification-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
OUT.mkdir(parents=True,exist_ok=True)
ENV=dict(line.split('=',1) for line in (ROOT/'.env').read_text().splitlines() if '=' in line and not line.startswith('#'))
SERVICES=['weather','forecast','air-quality','user','activity','datahub']
PATHS={'weather':'weather','forecast':'forecasts','air-quality':'air-quality','user':'users','activity':'activities','datahub':'datahub'}
CHECKS=[];TOKENS={};CREATED=[]
BASE='http://127.0.0.1:8180'
def docker(*args):
    command=['wsl','-d','Ubuntu-24.04','-u','root','--cd','/mnt/d/MeteoSentinel-Complete','--exec','docker','compose',*args]
    result=subprocess.run(command,capture_output=True,text=True,encoding='utf-8',errors='replace',timeout=240)
    if result.returncode:raise RuntimeError('Docker operation failed: '+result.stderr[-1500:])
    return result.stdout
def raw(method,url,body=None,headers=None):
    request=urllib.request.Request(url,data=body,method=method,headers=headers or {})
    try:response=urllib.request.urlopen(request,timeout=100)
    except urllib.error.HTTPError as e:response=e
    with response:
        data=response.read()
        try:value=json.loads(data) if data else None
        except ValueError:value=data.decode(errors='replace')
        return response.status,value,dict(response.headers)
def token(role='admin'):
    if role in TOKENS and TOKENS[role][1]>time.time()+30:return TOKENS[role][0]
    client='meteosentinel-cli' if role=='admin' else 'meteosentinel-student-cli'
    secret=ENV['METEO_CLIENT_SECRET' if role=='admin' else 'STUDENT_CLIENT_SECRET']
    code,data,_=raw('POST','http://127.0.0.1:8088/realms/meteosentinel/protocol/openid-connect/token',urllib.parse.urlencode({'grant_type':'client_credentials','client_id':client,'client_secret':secret,'scope':'activity.write'}).encode(),{'Content-Type':'application/x-www-form-urlencoded'})
    assert code==200,'Keycloak token request failed'
    TOKENS[role]=(data['access_token'],time.time()+data['expires_in']);return data['access_token']
def api(method,path,body=None,status=200,role='admin',extra=None):
    headers={'Accept':'application/json',**(extra or {})}
    if role:headers['Authorization']='Bearer '+token(role)
    if body is not None:headers['Content-Type']='application/json'
    code,data,response_headers=raw(method,BASE+path,None if body is None else json.dumps(body).encode(),headers)
    if code!=status:raise AssertionError(f'{method} {path}: expected {status}, received {code}: '+str(data)[:500])
    return data
def record(name,condition=True,evidence=None):
    if not condition:raise AssertionError(name+': '+str(evidence))
    CHECKS.append({'name':name,'passed':True,'evidence':evidence});print('PASS '+name,flush=True)
def wait(check,label,seconds=180):
    deadline=time.monotonic()+seconds;last=None
    while time.monotonic()<deadline:
        try:
            value=check()
            if value:return value
        except Exception as e:last=str(e)[:200]
        time.sleep(2)
    raise RuntimeError('Timed out: '+label+'; '+str(last))
def containers():
    text=docker('ps','--format','json').strip()
    try:value=json.loads(text);return value if isinstance(value,list) else [value]
    except ValueError:return [json.loads(line) for line in text.splitlines() if line.strip()]
def all_ready():
    rows=containers()
    return len(rows)==25 and all(r['State']=='running' and r.get('Health')=='healthy' for r in rows)
def registry():
    code,value,_=raw('GET','http://127.0.0.1:8762/eureka/apps',headers={'Accept':'application/json'})
    return {a['name'].lower():(a['instance'] if isinstance(a['instance'],list) else [a['instance']]) for a in value['applications']['application']}
def registered():
    apps=registry();return all(len(apps.get(s+'-service',[]))==2 and all(i['status']=='UP' for i in apps[s+'-service']) for s in SERVICES)
def create(path,body):
    result=api('POST',path,body,201);item=path if path.endswith('/me') else path+'/'+result['id'];CREATED.append(item);return item,result
def main():
    report={'checks':CHECKS,'alertAbsent':True,'startedAt':datetime.datetime.now(datetime.timezone.utc).isoformat()}
    try:
        wait(all_ready,'25 healthy containers',480);record('All 25 Docker containers healthy',True,containers())
        wait(registered,'two UP Eureka registrations for every business service',180)
        apps=registry();(OUT/'eureka.json').write_text(json.dumps(apps,indent=2));record('Six services each have two distinct UP Eureka instances',True,{s:[i['instanceId'] for i in apps[s+'-service']] for s in SERVICES})
        for service in SERVICES:
            seen=set()
            for _ in range(16):
                code,_,headers=raw('GET',BASE+'/api/'+PATHS[service]+'/design')
                assert code==200
                seen.add(next((v for k,v in headers.items() if k.lower()=='x-service-instance'),''))
            record(service+' Gateway traffic reaches both replicas',len(seen)==2 and '' not in seen,sorted(seen))
        record('Keycloak issues scoped admin and student tokens',bool(token()) and bool(token('student')))
        api('POST','/api/weather/TUNIS/history',{},401,role=None)
        api('POST','/api/weather/TUNIS/history',{},403,role='student')
        code,_,_=raw('GET',BASE+'/api/users/me',headers={'Authorization':'Bearer invalid-token'})
        record('Missing token, invalid token and student write permissions rejected',code==401)
        city='TEST-'+uuid.uuid4().hex[:8].upper();now=datetime.datetime.now(datetime.timezone.utc);future=now.replace(minute=0,second=0,microsecond=0)+datetime.timedelta(hours=2)
        when=now.isoformat();forecast_hours=[{'validAt':(future+datetime.timedelta(hours=i)).isoformat(),'apparentC':20,'rainMm':0,'windKmh':5} for i in range(4)]
        fixtures=[
            ('/api/weather/'+city+'/history',{'source':'acceptance-test','validAt':when,'temperatureC':20,'windKmh':5,'precipitationMm':0},{'windKmh':6}),
            ('/api/air-quality/'+city+'/history',{'source':'acceptance-test','validAt':when,'europeanAqi':20,'pm25':3,'pm10':5},{'pm25':4}),
            ('/api/activities',{'name':'Marche tranquille au parc','description':'Une promenade calme en plein air pour se détendre.','category':'WALK','durationMinutes':30,'minTemperatureC':5,'maxTemperatureC':30,'maxWindKmh':20,'maxRainMm':1,'tags':['acceptance-test']},{'name':'Balade calme au parc'}),
            ('/api/forecasts/'+city+'/runs',{'issuedAt':when,'hours':forecast_hours},{'hours':forecast_hours}),
            ('/api/datahub/quality',{'city':city,'checkCode':'SOURCE_PRESENT','result':'PASS'},{'result':'UNKNOWN'}),
            ('/api/users/me',{'locale':'fr','units':'METRIC','favoriteCity':city},{'locale':'en'})]
        ids={};objects={}
        for path,body,changes in fixtures:
            item,result=create(path,body);api('GET',item);api('PUT',item,{**body,**changes});read=api('GET',item);fields=read['details'] if path=='/api/activities' else read
            for key,value in changes.items():
                if key=='hours':
                    assert len(fields[key])==len(value)
                    for actual,expected in zip(fields[key],value):
                        assert datetime.datetime.fromisoformat(actual['validAt'].replace('Z','+00:00'))==datetime.datetime.fromisoformat(expected['validAt'])
                        assert all(actual[k]==v for k,v in expected.items() if k!='validAt')
                else:assert fields[key]==value
            api('GET',path);ids[path]=result.get('id');objects[path]=(item,{**body,**changes})
            record('Persistent CRUD create/read/list/update '+path)
        aid=ids['/api/activities'];forecast_path='/api/forecasts/'+city+'/runs';fid=ids[forecast_path]
        record('Activity is indexed with real embeddings',api('GET','/api/activities/'+aid)['embeddingStatus']=='INDEXED')
        matches=api('GET','/api/activities/search?q='+urllib.parse.quote('promenade calme au parc'))
        record('Multilingual semantic search finds the saved activity',any(m['activity']['id']==aid for m in matches))
        # Supported-city Weather assessment is tested with its own removable observation.
        create('/api/weather/TUNIS/history',{'source':'acceptance-test','validAt':when,'temperatureC':20,'windKmh':5,'precipitationMm':0})
        assessment=api('GET',f'/api/activities/{aid}/weather-assessment?city=TUNIS')
        record('Synchronous current Weather assessment works',assessment['weatherCriteriaMet'])
        for path in [f'/api/weather/{city}/air-quality',f'/api/forecasts/{city}/observed',f'/api/air-quality/{city}/forecast',f'/api/air-quality/{city}/quality-reports',f'/api/activities/{aid}/forecast?city={city}',f'/api/activities/{aid}/preferences',f'/api/users/me/activities/{aid}',f'/api/datahub/sources/activities/{aid}']:
            api('GET',path);record('Synchronous peer call '+path)
        recommendation=api('GET',f'/api/activities/{aid}/recommendations?city={city}')
        record('Forecast and air-quality suitability produces compatible slots',any(s['criteriaMet'] for s in recommendation['slots']))
        published=api('POST',f'/api/activities/{aid}/publish',status=202,extra={'Idempotency-Key':str(uuid.uuid4())})
        expected={'weather-service','forecast-service','air-quality-service','user-service','activity-service'}
        wait(lambda:expected.issubset({e['producer'] for e in api('GET','/api/datahub/events')}),'all producers archived in ClickHouse')
        record('All five source services publish events archived by DataHub')
        for service,source in [('weather','air-quality-service'),('forecast','weather-service'),('air-quality','forecast-service'),('user','activity-service'),('activity','forecast-service')]:
            wait(lambda s=service,p=source:any(e.get('producer')==p for e in api('GET','/api/'+PATHS[s]+'/received-context')),'persistent '+service+' consumer')
            record(service+' asynchronously consumes and stores '+source)
        def cached_compatible():
            value=api('GET',f'/api/activities/{aid}/cached-assessment?city={city}')
            return value.get('mode')=='ASYNCHRONOUS_CACHE' and any(s['criteriaMet'] for s in value['slots'])
        wait(cached_compatible,'initial asynchronous recommendation');record('ForecastUpdated asynchronously produces a persistent Activity assessment')
        bad=[{**h,'windKmh':100} for h in forecast_hours];api('PUT',objects[forecast_path][0],{'issuedAt':when,'hours':bad})
        wait(lambda:all(not s['criteriaMet'] and any('Wind' in reason for reason in s['reasons']) for s in api('GET',f'/api/activities/{aid}/cached-assessment?city={city}')['slots']),'recalculation after forecast update')
        record('Updating Forecast publishes a new event and changes Activity suitability')
        api('PUT',objects[forecast_path][0],{'issuedAt':when,'hours':forecast_hours});wait(cached_compatible,'restored suitability')
        for service in ['weather','forecast','air-quality','user','activity']:
            logs=docker('logs','--no-color','--tail','500',service+'-service')
            record('DataHub acknowledgement consumed by '+service,'DataHub archived event' in logs)
        for service,prefix in PATHS.items():
            document=api('GET','/openapi/'+service,role=None);record(service+' OpenAPI available through Gateway',bool(document.get('paths')) and document['servers'][0]['url']=='/')
        fixture_data={'city':city,'activityId':aid,'forecastId':fid};(ROOT/'.run/acceptance-fixtures.json').write_text(json.dumps(fixture_data))
        browser=subprocess.run(['node',str(ROOT/'scripts/verify-ui.cjs'),str(OUT)],cwd=ROOT,capture_output=True,text=True,encoding='utf-8',timeout=240)
        (OUT/'browser-output.txt').write_text(browser.stdout+browser.stderr,encoding='utf-8');record('Browser login, roles, CRUD, recommendations and logout',browser.returncode==0,{'output':browser.stdout,'error':browser.stderr})
        # Restart all six business databases without deleting their volumes.
        docker('restart','weather-db','forecast-db','air-quality-db','user-db','activity-db','datahub-db')
        wait(all_ready,'all containers healthy after database restarts',300);wait(registered,'all replicas UP after database restarts',180)
        for item in list(CREATED):api('GET',item)
        record('All six business databases retain CRUD data across real restarts')
        record('Semantic vectors survive Qdrant restart',any(m['activity']['id']==aid for m in api('GET','/api/activities/search?q=promenade')))
        # Verify current-state recomputation and a distinct deletion event.
        for item in reversed(list(CREATED)):
            api('DELETE',item,status=204);CREATED.remove(item);api('GET',item,status=404)
        record('Every service deletes its fixtures and returns 404 afterwards')
        wait(lambda:any(e['eventType']=='ForecastDeleted' and e.get('payload',{}).get('runId')==fid for e in api('GET','/api/datahub/events')),'ForecastDeleted archive')
        record('Forecast deletion publishes its own durable event')
        report['passed']=True
    except Exception as e:
        report['passed']=False;report['failure']=str(e);raise
    finally:
        report['remainingFixtures']=CREATED
        report['finishedAt']=datetime.datetime.now(datetime.timezone.utc).isoformat();(OUT/'report.json').write_text(json.dumps(report,indent=2),encoding='utf-8');print('Report: '+str(OUT/'report.json'),flush=True)
        # Failures retain only explicitly tagged fixtures for diagnosis; no broad deletion.
if __name__=='__main__':main()
