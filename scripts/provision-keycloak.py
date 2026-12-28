"""Prepare local test identities without committing or printing passwords/tokens."""
from pathlib import Path
import json,secrets,time,urllib.request,urllib.parse,urllib.error
ROOT=Path(__file__).resolve().parents[1]
env=dict(line.split('=',1) for line in (ROOT/'.env').read_text().splitlines() if '=' in line and not line.startswith('#'))
if not env.get('STUDENT_CLIENT_SECRET'):
    env['STUDENT_CLIENT_SECRET']=secrets.token_hex(24)
    with (ROOT/'.env').open('a') as output:output.write('STUDENT_CLIENT_SECRET='+env['STUDENT_CLIENT_SECRET']+'\n')
base='http://127.0.0.1:8088';realm='meteosentinel'
def request(path,method='GET',data=None,token=None,form=False):
    body=None if data is None else (urllib.parse.urlencode(data).encode() if form else json.dumps(data).encode())
    req=urllib.request.Request(base+path,data=body,method=method,headers={'Content-Type':'application/x-www-form-urlencoded' if form else 'application/json',**({'Authorization':'Bearer '+token} if token else {})})
    try:
        with urllib.request.urlopen(req,timeout=15) as response:
            content=response.read();return json.loads(content) if content else None
    except urllib.error.HTTPError as error:
        if error.code==409:return None
        raise
deadline=time.monotonic()+360
while True:
    try:
        admin=request('/realms/master/protocol/openid-connect/token','POST',{'grant_type':'password','client_id':'admin-cli','username':'admin','password':env['KEYCLOAK_ADMIN_PASSWORD']},form=True)['access_token'];break
    except Exception:
        if time.monotonic()>deadline:raise
        time.sleep(3)
prefix='/admin/realms/'+realm
request(prefix,'PUT',{'registrationAllowed':True,'registrationEmailAsUsername':False,'loginWithEmailAllowed':True,'duplicateEmailsAllowed':False,'internationalizationEnabled':True,'supportedLocales':['fr','en'],'defaultLocale':'fr'},admin)
default_role=request(prefix+'/roles/default-roles-'+realm,token=admin)
student_role=request(prefix+'/roles/student',token=admin)
request(prefix+'/roles-by-id/'+default_role['id']+'/composites','POST',[student_role],admin)
for desired in json.loads((ROOT/'Backend/keycloak/realm.json').read_text())['clients']:
    existing=request(prefix+'/clients?clientId='+desired['clientId'],token=admin)[0]
    payload={**desired,'id':existing['id']}
    if 'secret' in payload:payload['secret']=env['METEO_CLIENT_SECRET']
    request(prefix+'/clients/'+existing['id'],'PUT',payload,admin)
def grant(user_id,role):
    definition=request(prefix+'/roles/'+role,token=admin)
    request(prefix+'/users/'+user_id+'/role-mappings/realm','POST',[definition],admin)
client=request(prefix+'/clients?clientId=meteosentinel-cli',token=admin)[0]
service=request(prefix+'/clients/'+client['id']+'/service-account-user',token=admin)
grant(service['id'],'admin')
student_client={'clientId':'meteosentinel-student-cli','protocol':'openid-connect','publicClient':False,
    'secret':env['STUDENT_CLIENT_SECRET'],'fullScopeAllowed':True,'serviceAccountsEnabled':True,'standardFlowEnabled':False,'directAccessGrantsEnabled':False,
    'defaultClientScopes':['roles','profile','email'],'optionalClientScopes':['activity.write'],
    'protocolMappers':next(c for c in json.loads((ROOT/'Backend/keycloak/realm.json').read_text())['clients'] if c['clientId']=='meteosentinel-cli')['protocolMappers']}
request(prefix+'/clients','POST',student_client,admin)
student_definition=request(prefix+'/clients?clientId=meteosentinel-student-cli',token=admin)[0]
request(prefix+'/clients/'+student_definition['id'],'PUT',{**student_client,'id':student_definition['id']},admin)
student_account=request(prefix+'/clients/'+student_definition['id']+'/service-account-user',token=admin)
grant(student_account['id'],'student')
private=ROOT/'.run/demo-accounts.json';private.parent.mkdir(exist_ok=True)
accounts=json.loads(private.read_text()) if private.exists() else {role:{'username':'meteo-'+role,'password':secrets.token_urlsafe(18)} for role in ['admin','student']}
for role,account in accounts.items():
    request(prefix+'/users','POST',{'username':account['username'],'enabled':True,'email':account['username']+'@example.test','emailVerified':True,'firstName':'Meteo','lastName':role.title(),'credentials':[{'type':'password','value':account['password'],'temporary':False}]},admin)
    user=request(prefix+'/users?username='+urllib.parse.quote(account['username'])+'&exact=true',token=admin)[0]
    grant(user['id'],role)
private.write_text(json.dumps(accounts,indent=2),encoding='utf-8')
print('Keycloak test accounts prepared. Credentials are in '+str(private))
