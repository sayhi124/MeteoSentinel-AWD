"""Create clearly labelled demonstration data, keeping a manifest to avoid duplicates."""
from pathlib import Path
import datetime,json,runpy,subprocess,urllib.parse,uuid
ROOT=Path(__file__).resolve().parents[1]
m=runpy.run_path(str(ROOT/'scripts/verify-complete.py'));api=m['api']
manifest=ROOT/'.run/demo-data.json'
old=json.loads(manifest.read_text()) if manifest.exists() else []
# Only replace records explicitly listed in our own demonstration manifest.
for path in reversed(old):
    try:api('DELETE',path,status=204)
    except AssertionError as error:
        if 'received 404' not in str(error):raise
created=[]
def add(path,body):
    row=api('POST',path,body,status=201);created.append(path+'/'+row['id']);manifest.write_text(json.dumps(created,indent=2));return row
now=datetime.datetime.now(datetime.timezone.utc)
add('/api/weather/TUNIS/history',{'source':'DEMONSTRATION — données fictives','validAt':now.isoformat(),'temperatureC':21,'windKmh':8,'precipitationMm':0,'humidityPct':62})
add('/api/air-quality/TUNIS/history',{'source':'DEMONSTRATION — données fictives','validAt':now.isoformat(),'europeanAqi':25,'pm25':6,'pm10':12})
future=now.replace(minute=0,second=0,microsecond=0)+datetime.timedelta(hours=1)
add('/api/forecasts/TUNIS/runs',{'issuedAt':now.isoformat(),'hours':[{'validAt':(future+datetime.timedelta(hours=i)).isoformat(),'rainMm':0 if i<5 else 2,'apparentC':20+i*.5,'windKmh':8 if i<5 else 28} for i in range(8)]})
add('/api/datahub/quality',{'city':'TUNIS','checkCode':'DEMONSTRATION_NOT_LIVE','result':'PASS'})
for name,description,category,duration,wind,rain in [
 ('Balade au parc','Démonstration : une promenade calme dans un parc, en plein air, pour se détendre.','WALK',45,20,1),
 ('Sortie à vélo','Démonstration : une balade à vélo sur un parcours facile et plat.','CYCLE',90,25,0.5),
 ('Course matinale','Démonstration : un footing léger, avec une température douce et peu de vent.','RUN',30,20,1),
 ('Lecture en terrasse','Démonstration : lire tranquillement à l’extérieur dans une ambiance calme.','OTHER',60,15,0)]:
    row=add('/api/activities',{'name':name,'description':description,'category':category,'durationMinutes':duration,'minTemperatureC':10,'maxTemperatureC':30,'maxWindKmh':wind,'maxRainMm':rain,'tags':['demonstration','tunis']})
    api('POST','/api/activities/'+row['id']+'/publish',status=202)
# Initial preferences for the two local demonstration identities. Never replace
# existing preferences: subsequent changes go through the authenticated API.
code,answer,_=m['raw']('POST','http://127.0.0.1:8088/realms/master/protocol/openid-connect/token',urllib.parse.urlencode({'grant_type':'password','client_id':'admin-cli','username':'admin','password':m['ENV']['KEYCLOAK_ADMIN_PASSWORD']}).encode(),{'Content-Type':'application/x-www-form-urlencoded'})
assert code==200,'Demo identity lookup failed'
for username in ['meteo-admin','meteo-student']:
    code,users,_=m['raw']('GET','http://127.0.0.1:8088/admin/realms/meteosentinel/users?exact=true&username='+username,headers={'Authorization':'Bearer '+answer['access_token']})
    assert code==200 and len(users)==1
    subject=str(uuid.UUID(users[0]['id']))
    sql=f"INSERT IGNORE INTO profiles(subject_id,locale,units,favorite_city) VALUES ('{subject}','fr','METRIC','TUNIS');"
    result=subprocess.run(['wsl','-d','Ubuntu-24.04','-u','root','--cd','/mnt/d/MeteoSentinel-Complete','--exec','docker','compose','exec','-T','user-db','sh','-c','MYSQL_PWD="$MARIADB_PASSWORD" exec mariadb -u appuser user_db'],input=sql,capture_output=True,text=True,timeout=30)
    assert result.returncode==0,'Could not seed demonstration preferences'
print('Demonstration data ready: four activities, weather, air quality, eight forecast hours and one quality report. These are not live observations.')
print('MariaDB contains preferences for both local demonstration accounts; existing preferences were preserved.')
