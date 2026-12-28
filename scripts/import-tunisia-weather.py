"""Fetch genuine model data for 24 Tunisian capitals and persist via business APIs.

No fabricated fallback. Public raw responses and the resumable write manifest stay
in .run; a compact provenance report is written to Documentation/Data.
"""
from pathlib import Path
import argparse,concurrent.futures,datetime,json,math,time,urllib.error,urllib.parse,urllib.request,uuid
ROOT=Path(__file__).resolve().parents[1]
REGIONS=json.loads((ROOT/'Frontend/src/data/governorates.json').read_text(encoding='utf-8'))
CACHE=ROOT/'.run/open-meteo-tunisia';CACHE.mkdir(parents=True,exist_ok=True)
ENV=dict(line.split('=',1) for line in (ROOT/'.env').read_text().splitlines() if '=' in line and not line.startswith('#')) if (ROOT/'.env').exists() else {}
NOW=lambda:datetime.datetime.now(datetime.timezone.utc)
ISO=lambda seconds:datetime.datetime.fromtimestamp(seconds,datetime.timezone.utc).isoformat().replace('+00:00','Z')
BASE='http://127.0.0.1:8180'
TOKEN=None;EXPIRES=0

def request(method,url,body=None,headers=None,timeout=35):
 req=urllib.request.Request(url,method=method,data=body,headers=headers or {})
 try:response=urllib.request.urlopen(req,timeout=timeout)
 except urllib.error.HTTPError as error:response=error
 with response:
  raw=response.read()
  try:data=json.loads(raw) if raw else None
  except ValueError:data=raw.decode(errors='replace')
  return response.status,data

def external(url):
 for attempt in range(3):
  try:
   code,data=request('GET',url,headers={'Accept':'application/json','User-Agent':'MeteoSentinel-StudentProject/1.0'})
   if code==200:return data
   if code not in (429,500,502,503,504):raise ValueError(f'Provider HTTP {code}: {data}')
  except (TimeoutError,urllib.error.URLError):
   if attempt==2:raise
  time.sleep(2**attempt)
 raise RuntimeError('Provider unavailable; no synthetic replacement was inserted')

def fetch_all():
 output={r['code']:{'region':r} for r in REGIONS};fetched=NOW().isoformat(timespec='milliseconds')
 def batch(kind,regions):
  params={'latitude':','.join(str(r['latitude']) for r in regions),'longitude':','.join(str(r['longitude']) for r in regions),'timezone':'Africa/Tunis','timeformat':'unixtime'}
  if kind=='weather':
   origin='https://api.open-meteo.com/v1/forecast'
   params.update(current='temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m',hourly='apparent_temperature,precipitation,wind_speed_10m',forecast_days=3,wind_speed_unit='kmh')
  else:
   origin='https://air-quality-api.open-meteo.com/v1/air-quality'
   params.update(current='european_aqi,pm2_5,pm10')
  url=origin+'?'+urllib.parse.urlencode(params);response=external(url)
  if not isinstance(response,list):response=[response]
  if len(response)!=len(regions):raise ValueError('Provider returned an unexpected location count')
  return kind,regions,response,url
 tasks=[(kind,REGIONS[start:start+8]) for kind in ['weather','air'] for start in range(0,len(REGIONS),8)]
 with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
  for kind,regions,responses,url in pool.map(lambda args:batch(*args),tasks):
   for region,data in zip(regions,responses):
    output[region['code']][kind]=data;output[region['code']][kind+'Request']=url
    print('FETCH '+kind+' '+region['code'],flush=True)
 dataset={'fetchedAt':fetched,'provider':'Open-Meteo','dataKind':'NUMERICAL_MODEL_OUTPUT','coverage':'One point at each governorate capital; not a regional average','license':'CC BY 4.0','weatherAttribution':'https://open-meteo.com/','airAttribution':'https://atmosphere.copernicus.eu/','locations':list(output.values())}
 (CACHE/'latest.json').write_text(json.dumps(dataset,ensure_ascii=False,indent=2),encoding='utf-8')
 return dataset

def token():
 global TOKEN,EXPIRES
 if TOKEN and time.time()<EXPIRES-30:return TOKEN
 if not ENV.get('METEO_CLIENT_SECRET'):raise RuntimeError('Configure METEO_CLIENT_SECRET in the private .env before database ingestion')
 data=urllib.parse.urlencode({'grant_type':'client_credentials','client_id':'meteosentinel-cli','client_secret':ENV['METEO_CLIENT_SECRET'],'scope':'activity.write'}).encode()
 code,body=request('POST','http://127.0.0.1:8088/realms/meteosentinel/protocol/openid-connect/token',data,{'Content-Type':'application/x-www-form-urlencoded'})
 if code!=200:raise RuntimeError('Could not authenticate the configured ingestion client')
 TOKEN=body['access_token'];EXPIRES=time.time()+body['expires_in'];return TOKEN

def api(method,path,body=None,expected=200):
 headers={'Accept':'application/json','Authorization':'Bearer '+token()}
 if body is not None:headers['Content-Type']='application/json'
 code,result=request(method,BASE+path,None if body is None else json.dumps(body).encode(),headers,timeout=75)
 if code!=expected:raise RuntimeError(f'{method} {path}: HTTP {code}; '+str(result)[:250])
 return result

def number(value,name):
 if isinstance(value,bool) or not isinstance(value,(float,int)) or not math.isfinite(value):raise ValueError('Missing/nonfinite '+name)
 return value

def payloads(location,fetched):
 w=location['weather'];air=location['air'];current=w['current'];aq=air['current']
 if w['current_units']['wind_speed_10m']!='km/h' or w['hourly_units']['wind_speed_10m']!='km/h':raise ValueError('Unexpected wind units')
 if w['current_units']['temperature_2m']!='°C':raise ValueError('Unexpected temperature unit')
 age=(NOW()-datetime.datetime.fromtimestamp(current['time'],datetime.timezone.utc)).total_seconds()
 if not -900<=age<=3*3600:raise ValueError('Provider current weather is stale; fetch a new dataset')
 if not -3600<=(NOW()-datetime.datetime.fromtimestamp(aq['time'],datetime.timezone.utc)).total_seconds()<=3*3600:raise ValueError('Provider air quality is stale')
 weather={'validAt':ISO(current['time']),'source':'Open-Meteo — numerical weather model','temperatureC':number(current['temperature_2m'],'temperature'),'windKmh':number(current['wind_speed_10m'],'wind'),'precipitationMm':number(current['precipitation'],'precipitation'),'humidityPct':number(current['relative_humidity_2m'],'humidity')}
 quality={'validAt':ISO(aq['time']),'source':'Open-Meteo / CAMS — air quality model','europeanAqi':number(aq['european_aqi'],'AQI'),'pm25':number(aq['pm2_5'],'PM2.5'),'pm10':number(aq['pm10'],'PM10')}
 hours=w['hourly'];rows=[]
 cutoff=datetime.datetime.fromisoformat(fetched.replace('Z','+00:00')).timestamp()-300
 for i,timestamp in enumerate(hours['time']):
  if timestamp<cutoff:continue
  rows.append({'validAt':ISO(timestamp),'apparentC':number(hours['apparent_temperature'][i],'apparent temperature'),'rainMm':number(hours['precipitation'][i],'forecast precipitation'),'windKmh':number(hours['wind_speed_10m'][i],'forecast wind')})
 if len(rows)<24:raise ValueError('Less than 24 hours of usable forecasts')
 forecast={'issuedAt':fetched,'source':'Open-Meteo — numerical forecast; version timestamp = retrieval time','hours':rows}
 return weather,quality,forecast

def same_instant(left,right):
 try:
  a=datetime.datetime.fromisoformat(left.replace('Z','+00:00'));b=datetime.datetime.fromisoformat(right.replace('Z','+00:00'))
  # MongoDB BSON dates retain milliseconds; cached Python timestamps may contain microseconds.
  return a.replace(microsecond=a.microsecond//1000*1000)==b.replace(microsecond=b.microsecond//1000*1000)
 except (ValueError,AttributeError):return False

def save_once(path,body):
 # Reconcile by provider and timestamp before POST and after an ambiguous timeout.
 stamp='issuedAt' if 'issuedAt' in body else 'validAt'
 def find():
  return next((row for row in api('GET',path) if row.get('source')==body['source'] and same_instant(row.get(stamp),body[stamp])),None)
 old=find()
 if old:
  changed=any(not same_instant(old.get(key),value) if key.endswith('At') else old.get(key)!=value for key,value in body.items())
  if changed:api('PUT',path+'/'+old['id'],body)
  return old['id']
 try:return api('POST',path,body,201)['id']
 except (RuntimeError,TimeoutError,urllib.error.URLError):
  time.sleep(2);old=find()
  if old:return old['id']
  raise

def ingest(dataset):
 report={'startedAt':NOW().isoformat(),'fetchedAt':dataset['fetchedAt'],'provider':dataset['provider'],'dataKind':dataset['dataKind'],'coverage':dataset['coverage'],'license':dataset['license'],'regions':[],'passed':False}
 destination=ROOT/'Documentation/Data/Tunisia-Import-Report.json';destination.parent.mkdir(parents=True,exist_ok=True)
 def checkpoint():destination.write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
 try:
  for location in dataset['locations']:
   region=location['region'];city=region['code'];weather,quality,forecast=payloads(location,dataset['fetchedAt'])
   wid=save_once(f'/api/weather/{city}/history',weather)
   aid=save_once(f'/api/air-quality/{city}/history',quality)
   fid=save_once(f'/api/forecasts/{city}/runs',forecast)
   reports=api('GET','/api/datahub/quality?city='+city)
   check=next((r for r in reports if r.get('checkCode')=='OPEN_METEO_SOURCE_COMPLETE'),None)
   body={'city':city,'checkCode':'OPEN_METEO_SOURCE_COMPLETE','result':'PASS'}
   if check:api('PUT','/api/datahub/quality/'+check['id'],body)
   else:check=api('POST','/api/datahub/quality',body,201)
   # Read back all three domain records, not just the successful POST statuses.
   stored=api('GET',f'/api/weather/{city}/history/{wid}')
   assert stored['source'].startswith('Open-Meteo') and stored['temperatureC']==weather['temperatureC']
   assert api('GET',f'/api/air-quality/{city}/history/{aid}')['europeanAqi']==quality['europeanAqi']
   run=api('GET',f'/api/forecasts/{city}/runs/{fid}')
   assert run['source']==forecast['source'] and len(run['hours'])==len(forecast['hours'])
   report['regions'].append({'code':city,'name':region['name'],'capital':region['capital'],'latitude':region['latitude'],'longitude':region['longitude'],'weatherId':wid,'airQualityId':aid,'forecastId':fid,'forecastHours':len(run['hours']),'qualityReportId':check['id'],'weatherValidAt':weather['validAt'],'airValidAt':quality['validAt'],'readBackPassed':True})
   checkpoint();print('SAVED '+city+' weather + air quality + '+str(len(run['hours']))+' forecast hours + quality report',flush=True)
  report['passed']=len(report['regions'])==24
 finally:
  report['finishedAt']=NOW().isoformat();checkpoint()
 return report

if __name__=='__main__':
 parser=argparse.ArgumentParser();parser.add_argument('--fetch-only',action='store_true');parser.add_argument('--use-cache',action='store_true');args=parser.parse_args()
 data=json.loads((CACHE/'latest.json').read_text(encoding='utf-8')) if args.use_cache else fetch_all()
 # Validate all 24 locations before performing the first database write.
 assert len(data['locations'])==24 and len({r['region']['code'] for r in data['locations']})==24
 for location in data['locations']:payloads(location,data['fetchedAt'])
 print('VALIDATED 24 real provider locations',flush=True)
 if not args.fetch_only:
  result=ingest(data)
  if not result['passed']:raise SystemExit(1)
  print('IMPORT COMPLETE: all 24 governorates persisted and read back.',flush=True)
