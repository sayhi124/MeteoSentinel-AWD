"""Export four service-only handoffs with reproducible build support and no local secrets."""
from pathlib import Path
import copy,datetime,hashlib,json,re,shutil,zipfile,xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1]
OUT=Path('D:/MeteoSentinel-Member-Packages')
OUT.mkdir(exist_ok=True)
STAMP=datetime.datetime.now(datetime.timezone.utc).isoformat()
SPECS={
 'weather-service':{'file':'Weather-Nour-Maroufi','owner':'Nour Maroufi','db':'PostgreSQL','port':8211,'prefix':'weather','crud':'/api/weather/{city}/history','sync':'GET /api/weather/{city}/air-quality → Air Quality, mesure courante.','producer':'WeatherUpdated : création, modification et suppression ; outbox SQL transactionnelle.','consumer':'AirQualityUpdated : contexte persistant dans context_messages ; EventArchived : accusé DataHub journalisé.'},
 'forecast-service':{'file':'Forecast-Dhia-Borzli','owner':'Dhia Borzli','db':'MongoDB','port':8212,'prefix':'forecast','crud':'/api/forecasts/{city}/runs','sync':'GET /api/forecasts/{city}/observed → Weather, observation courante.','producer':'ForecastUpdated et ForecastDeleted : événements immuables dans le document MongoDB, publication différée et confirmations du broker.','consumer':'WeatherUpdated : collection source_context ; EventArchived : accusé DataHub journalisé.'},
 'air-quality-service':{'file':'AirQuality-Kaouther-Nalouti','owner':'Kaouther Nalouti','db':'MySQL','port':8214,'prefix':'air-quality','crud':'/api/air-quality/{city}/history','sync':'GET /api/air-quality/{city}/forecast → Forecast ; GET /api/air-quality/{city}/quality-reports → DataHub.','producer':'AirQualityUpdated : création, modification et suppression ; outbox SQL transactionnelle.','consumer':'ForecastUpdated / ForecastDeleted : contexte persistant dans context_messages ; EventArchived : accusé DataHub journalisé.'},
 'datahub-service':{'file':'DataHub-Equipe','owner':'Toute l’équipe (responsable individuel non attribué)','db':'ClickHouse','port':8217,'prefix':'datahub','crud':'/api/datahub/quality','sync':'GET /api/datahub/sources/activities/{id} → Activity, fiche du catalogue.','producer':'EventArchived : accusé applicatif après archivage ClickHouse, routé au service d’origine.','consumer':'Événements de Weather, Forecast, Air Quality, User et Activity ; archivage dans domain_events, lecture dédupliquée avec FINAL.'}}
COMPOSE=json.loads((ROOT/'compose.yaml').read_text())
IGNORE=shutil.ignore_patterns('target','.git','.idea','*.iml','*.log','__pycache__','.env','node_modules')
DOCKER='''FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY Backend Backend
ARG MODULE
RUN mvn -B -pl Backend/${MODULE} -am package -DskipTests
RUN cp Backend/${MODULE}/target/${MODULE}-1.0.0-SNAPSHOT.jar /application.jar
FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build --chown=app:app /application.jar app.jar
USER app
ENV JAVA_TOOL_OPTIONS="-Xms32m -Xmx160m -XX:MaxMetaspaceSize=144m -XX:ActiveProcessorCount=2"
ENTRYPOINT ["java","-jar","app.jar"]
'''
APPLY=r'''param([Parameter(Mandatory=$true)][string]$RepositoryPath,[switch]$InstallSharedSupport)
$ErrorActionPreference='Stop'
$package=Split-Path -Parent $PSScriptRoot
$manifest=Get-Content -LiteralPath (Join-Path $package 'PACKAGE.json') -Raw | ConvertFrom-Json
$repo=(Resolve-Path -LiteralPath $RepositoryPath).Path
if(!(Test-Path -LiteralPath (Join-Path $repo '.git'))){throw 'Select the cloned team Git repository.'}
function Copy-SourceTree([string]$Source,[string]$Destination){
 New-Item -ItemType Directory -Path $Destination -Force | Out-Null
 foreach($item in Get-ChildItem -LiteralPath $Source -Force){
  if($item.Name -in @('target','.git','.idea','.run','.env','node_modules') -or $item.Name -like '*.iml' -or $item.Name -like '*.log'){continue}
  if($item.PSIsContainer){Copy-SourceTree $item.FullName (Join-Path $Destination $item.Name)}
  else{Copy-Item -LiteralPath $item.FullName -Destination (Join-Path $Destination $item.Name) -Force}
 }
}
$service=$manifest.service
$parent=Join-Path $repo 'pom.xml'
if(!(Test-Path -LiteralPath $parent)){throw 'Team root pom.xml is missing.'}
[xml]$pom=Get-Content -LiteralPath $parent -Raw
if($pom.project.artifactId -ne 'meteosentinel-validation1'){throw 'Unexpected Maven parent; review the repository first.'}
$ns=New-Object System.Xml.XmlNamespaceManager($pom.NameTable);$ns.AddNamespace('m','http://maven.apache.org/POM/4.0.0')
$hasModule=$null -ne $pom.SelectSingleNode("/m:project/m:modules/m:module[text()='Backend/service-integration']",$ns)
$shared=Join-Path $repo 'Backend/service-integration'
$sharedMatches=$true
foreach($entry in $manifest.sharedFiles.PSObject.Properties){
 $file=Join-Path $shared $entry.Name
 if(!(Test-Path -LiteralPath $file) -or (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLower() -ne $entry.Value){$sharedMatches=$false;break}
}
if((!$sharedMatches -or !$hasModule) -and !$InstallSharedSupport){throw 'The shared integration library differs or is absent. Coordinate its merge once, then rerun with -InstallSharedSupport. This script has not copied any files.'}
$dirty=(& git -C $repo status --porcelain -- "Backend/$service" 'Backend/service-integration' 'pom.xml')
if($LASTEXITCODE -ne 0 -or $dirty){throw 'Commit or stash existing edits to the target service, shared library and pom.xml first.'}
if(!$pom.SelectSingleNode("/m:project/m:modules/m:module[text()='Backend/$service']",$ns)){throw 'Target service is not listed in the team reactor; merge its module entry first.'}
$backup=Join-Path $repo ('.run/member-import-'+$service+'-'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $backup -Force | Out-Null
if(Test-Path -LiteralPath (Join-Path $repo "Backend/$service")){Copy-SourceTree (Join-Path $repo "Backend/$service") (Join-Path $backup $service)}
Copy-Item -LiteralPath $parent -Destination $backup
if($InstallSharedSupport){
 if(Test-Path -LiteralPath $shared){Copy-SourceTree $shared (Join-Path $backup 'service-integration')}
 New-Item -ItemType Directory -Path $shared -Force | Out-Null
 Copy-SourceTree (Join-Path $package 'Backend/service-integration') $shared
 if(!$hasModule){$modules=$pom.SelectSingleNode('/m:project/m:modules',$ns);$node=$pom.CreateElement('module','http://maven.apache.org/POM/4.0.0');$node.InnerText='Backend/service-integration';$null=$modules.PrependChild($node);$pom.Save($parent)}
}
$destination=Join-Path $repo "Backend/$service"
New-Item -ItemType Directory -Path $destination -Force | Out-Null
Copy-SourceTree (Join-Path $package "Backend/$service") $destination
$docs=Join-Path $repo 'Documentation/Member-Packages';New-Item -ItemType Directory -Path $docs -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $package 'README.md') -Destination (Join-Path $docs ($service+'.md')) -Force
Write-Host "Applied $service. Backup: $backup"
Write-Host "Review git diff; build with: mvn -pl Backend/$service -am verify"
Write-Host "Stage only Backend/$service and Documentation/Member-Packages/$service.md. Stage shared files/pom.xml separately only when intentionally installing shared support."
Write-Host 'No commit and no push were performed.'
'''

def digest_files(folder):
 return {p.relative_to(folder).as_posix():hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(folder.rglob('*')) if p.is_file()}

def example(service):
 now=datetime.datetime.now(datetime.timezone.utc)
 if service=='weather-service':return {'validAt':now.isoformat(),'source':'DEMONSTRATION_NOT_LIVE','temperatureC':21,'windKmh':8,'precipitationMm':0,'humidityPct':60}
 if service=='air-quality-service':return {'validAt':now.isoformat(),'source':'DEMONSTRATION_NOT_LIVE','europeanAqi':25,'pm25':6,'pm10':12}
 if service=='forecast-service':return {'issuedAt':now.isoformat(),'hours':[{'validAt':(now.replace(minute=0,second=0,microsecond=0)+datetime.timedelta(hours=i+1)).isoformat(),'apparentC':20+i,'rainMm':0,'windKmh':8} for i in range(4)]}
 return {'city':'TUNIS','checkCode':'DEMONSTRATION_NOT_LIVE','result':'PASS'}

for service,spec in SPECS.items():
 folder=OUT/spec['file']
 if folder.exists():raise SystemExit('Package folder already exists: '+str(folder))
 (folder/'Backend').mkdir(parents=True)
 for module in [service,'service-integration']:shutil.copytree(ROOT/'Backend'/module,folder/'Backend'/module,ignore=IGNORE)
 # This parent is for the extracted package only. The integration helper preserves
 # the team reactor and imports just the selected module and agreed shared support.
 parent=(ROOT/'pom.xml').read_text();parent=re.sub(r'<modules>.*?</modules>',f'<modules><module>Backend/service-integration</module><module>Backend/{service}</module></modules>',parent,flags=re.S)
 (folder/'pom.xml').write_text(parent,encoding='utf-8')
 (folder/'Dockerfile').write_text(DOCKER,encoding='utf-8')
 (folder/'.dockerignore').write_text('.git\n**/target\n.env\n.run\nDocumentation\n',encoding='utf-8')
 (folder/'.gitignore').write_text('**/target/\n.env\n.run/\n.idea/\n*.iml\n*.log\n',encoding='utf-8')
 (folder/'scripts').mkdir()
 (folder/'scripts/apply-to-team.ps1').write_text(APPLY,encoding='utf-8')
 (folder/'scripts/build.ps1').write_text("$ErrorActionPreference='Stop'\nPush-Location (Split-Path -Parent $PSScriptRoot)\ntry { & mvn -B verify; if($LASTEXITCODE -ne 0){throw 'Maven verification failed'} } finally { Pop-Location }\n",encoding='utf-8')
 db=spec['prefix']+'-db';dbkey='member-'+db;appkey='member-'+service
 database=copy.deepcopy(COMPOSE['services'][db]);database['networks']=['team'];database.pop('ports',None)
 app=copy.deepcopy(COMPOSE['services'][service]);app['build']={'context':'.','dockerfile':'Dockerfile','args':{'MODULE':service}}
 app['networks']=['team'];app['depends_on']={dbkey:{'condition':'service_healthy'}}
 app['environment']={k:v.replace('://'+db+':','://'+dbkey+':').replace('@'+db+':','@'+dbkey+':') if isinstance(v,str) else v for k,v in app['environment'].items()}
 app['environment']['SPRING_RABBITMQ_PASSWORD']='${RABBITMQ_PASSWORD:?Set the password of the shared team broker}'
 if service=='datahub-service':
  (folder/'Infrastructure/clickhouse').mkdir(parents=True);shutil.copy2(ROOT/'Infrastructure/clickhouse/memory.xml',folder/'Infrastructure/clickhouse/memory.xml')
 volumes={}
 for mount in database.get('volumes',[]):
  name=mount.split(':')[0]
  if not name.startswith('.'):volumes[name]={}
 compose={'name':'member-'+spec['prefix'],'services':{dbkey:database,appkey:app},'networks':{'team':{'external':True,'name':'${TEAM_NETWORK:-meteosentinel-complete_backend}'}},'volumes':volumes}
 (folder/'compose.yaml').write_text(json.dumps(compose,indent=2),encoding='utf-8')
 variables=sorted(set(re.findall(r'(?<!\$)\$\{([A-Z][A-Z0-9_]*)(?::[^}]*)?\}',json.dumps(compose))))
 (folder/'.env.example').write_text('# Copy to .env. Use local database passwords; use the existing team RabbitMQ password.\n'+'\n'.join(v+'='+('meteosentinel-complete_backend' if v=='TEAM_NETWORK' else 'REPLACE_WITH_TEAM_BROKER_PASSWORD' if v=='RABBITMQ_PASSWORD' else 'REPLACE_WITH_LOCAL_DATABASE_PASSWORD') for v in variables)+'\n',encoding='utf-8')
 (folder/'Documentation').mkdir()
 sample=example(service);(folder/'Documentation/seed-example.json').write_text(json.dumps(sample,ensure_ascii=False,indent=2),encoding='utf-8')
 collection=spec['crud'].replace('{city}','{{city}}')
 items=[]
 for name,method,url,body,expected in [('Créer','POST',collection,sample,201),('Lister','GET',collection,None,200),('Lire','GET',collection+'/{{id}}',None,200),('Modifier','PUT',collection+'/{{id}}',sample,200),('Supprimer','DELETE',collection+'/{{id}}',None,204),('Vérifier absence','GET',collection+'/{{id}}',None,404),('Contrat OpenAPI','GET','/openapi/'+spec['prefix'],None,200)]:
  request={'method':method,'header':[],'url':{'raw':'{{baseUrl}}'+url,'host':['{{baseUrl}}'],'path':url.lstrip('/').split('/')}}
  if body is not None:request['header']=[{'key':'Content-Type','value':'application/json'}];request['body']={'mode':'raw','raw':json.dumps(body,ensure_ascii=False,indent=2),'options':{'raw':{'language':'json'}}}
  tests=[f"pm.test('HTTP {expected}', function() {{ pm.response.to.have.status({expected}); }});"]
  if method=='POST':tests.append("if(pm.response.code===201) pm.collectionVariables.set('id',pm.response.json().id);")
  items.append({'name':name,'request':request,'event':[{'listen':'test','script':{'type':'text/javascript','exec':tests}}]})
 postman={'info':{'name':'MétéoSentinel — '+service,'schema':'https://schema.getpostman.com/json/collection/v2.1.0/collection.json'},'auth':{'type':'bearer','bearer':[{'key':'token','value':'{{token}}','type':'string'}]},'variable':[{'key':'baseUrl','value':'http://localhost:8180'},{'key':'city','value':'TUNIS'},{'key':'token','value':''},{'key':'id','value':''}],'item':items}
 (folder/'Documentation/postman.collection.json').write_text(json.dumps(postman,ensure_ascii=False,indent=2),encoding='utf-8')
 shared=digest_files(folder/'Backend/service-integration')
 manifest={'service':service,'owner':spec['owner'],'database':spec['db'],'packagedAt':STAMP,'teamRepository':'https://github.com/sayhi124/MeteoSentinel-AWD','sharedFiles':shared,'runtimeEndToEndStatus':'Not fully validated; intermittent Gateway 503 on cross-service calls is under investigation in the integration workspace.'}
 (folder/'PACKAGE.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
 readme=f'''# MétéoSentinel — {service}

Responsable : **{spec['owner']}**. Base : **{spec['db']}**. Java 17, Spring Boot 3.5.16, Spring Cloud 2025.0.1. Port interne : {spec['port']}.

## Contenu livré

- `Backend/{service}/` : code et tests de ce service uniquement.
- `Backend/service-integration/` : bibliothèque commune nécessaire pour les événements, les appels REST et les rôles JWT. Ce n’est pas un autre microservice. La même copie est fournie dans les quatre paquets.
- `pom.xml` : parent réduit pour construire ce paquet extrait. **Ne pas remplacer le pom.xml global de l’équipe par ce fichier.**
- `Dockerfile`, `compose.yaml`, `.env.example`, scripts, collection Postman et exemple de données fictives.

## Fonctionnalités et configuration

- CRUD persistant : POST/GET sur `{spec['crud']}`, GET/PUT/DELETE sur cette route suivie de `/{{id}}`.
- Eureka : nom `{service}`, adresse IP découverte, identifiant d’instance unique ; Compose demande deux instances. Ne pas fixer le même instance-id pour deux processus.
- Appel synchrone sortant : {spec['sync']} Le jeton est transmis ; Spring Cloud LoadBalancer utilise Eureka ; Resilience4j entoure les appels.
- Producteur RabbitMQ : {spec['producer']}
- Consommateur RabbitMQ : {spec['consumer']}
- Exchange durable `meteo.events`, confirmations de publication, files durables et quarantaine. La livraison est au moins une fois ; ne pas supposer une livraison exactement une fois.
- Keycloak : profil `secure`, validation JWT/JWKS, issuer, expiration et audience `meteosentinel-api`. Les écritures exigent le rôle `admin`. Le rôle doit être présent dans `realm_access.roles` dans le jeton du realm partagé.
- OpenAPI : `/v3/api-docs` dans le service, `/openapi/{spec['prefix']}` par le Gateway commun. Actuator : `/actuator/health`, `/actuator/info`.
- Base dédiée, initialisation du schéma au démarrage selon le service, volume Docker persistant. Aucun mot de passe réel, token, fichier `.env`, cache IDE ou dossier `target` n’est inclus.

## Construire avant le push

Extraire le ZIP, ouvrir ce dossier dans IntelliJ comme projet Maven, puis exécuter `mvn -B verify` à sa racine (Java 17 et Maven requis). Le Dockerfile reconstruit l’application depuis les sources ; il n’utilise pas de JAR privé préinstallé.

## Intégrer au dépôt de l’équipe

1. Partir d’un clone à jour du dépôt public et conserver ses propres changements dans un commit ou un stash.
2. Exécuter `powershell -File scripts/apply-to-team.ps1 -RepositoryPath D:\\chemin\\MeteoSentinel-AWD` depuis le paquet. Le script copie uniquement ce service, ajoute sa documentation et garde une sauvegarde locale des fichiers remplacés.
3. La bibliothèque commune doit être intégrée une seule fois. Si le script indique qu’elle diffère ou manque, coordonner ce changement ; l’option `-InstallSharedSupport` copie la bibliothèque et ajoute son module Maven sans supprimer les autres modules. Ne pas réimporter quatre versions concurrentes de cette bibliothèque.
4. Dans le dépôt de l’équipe : `mvn -pl Backend/{service} -am verify`, puis `git diff`.
5. Ajouter seulement `Backend/{service}` et `Documentation/Member-Packages/{service}.md`. Pour la première intégration commune seulement, ajouter aussi `Backend/service-integration` et le changement du `pom.xml` global. Faire un commit explicite, puis pousser sur la branche convenue par l’équipe. Ce paquet et le script n’effectuent aucun push.

Le script préserve les autres dossiers métier, le Frontend, Eureka et Gateway. Il n’efface pas les fichiers supplémentaires déjà présents dans le service ; examiner les éventuels fichiers obsolètes dans le diff.

## Lancer la partie personnelle avec l’infrastructure commune

Ce paquet n’est pas la plateforme complète : Eureka, Config Server, RabbitMQ, Keycloak et Gateway doivent déjà tourner sur le réseau Docker de l’équipe. Les autres services appelés doivent être présents pour les appels synchrones. Le réseau par défaut est `meteosentinel-complete_backend` ; adapter `TEAM_NETWORK` si nécessaire.

Copier `.env.example` vers `.env`, choisir les mots de passe de cette base et renseigner le mot de passe du RabbitMQ partagé. Ne pas pousser `.env`. Sur le poste de l’intégrateur, arrêter d’abord les instances `{service}` du Compose global avant de lancer ce remplacement pour éviter quatre instances et le mélange de deux bases. Les données de la base du paquet sont distinctes des données de la plateforme.

Puis : `docker compose up -d --build`, `docker compose ps`. Vérifier dans Eureka deux nouvelles instances UP de `{service}` et appeler l’API via le Gateway. `docker compose down` arrête ce paquet ; ne pas ajouter `-v` pour conserver ses données. Ne pas créer une seconde copie d’Eureka ou Keycloak.

## Données de démonstration et recette

Importer `Documentation/postman.collection.json`, fournir un token admin du realm partagé dans la variable locale `token`, puis exécuter la collection dans l’ordre. Le POST mémorise automatiquement `id` ; la suppression ne vise que cet ID. Les exemples portent la mention démonstration et ne représentent pas la météo réelle. Rafraîchir leurs dates avant un essai de recommandations. Ne pas exporter de token avec la collection.

## État de vérification

Les sources du projet ont été compilées ensemble. Le CRUD create/read/list/update de ce service a réussi sur sa vraie base pendant la recette d’intégration précédente. Une recette complète des appels entre services, des redémarrages et de l’interface reste en cours : des réponses 503 intermittentes du Gateway ont été observées. Les configurations ci-dessus sont présentes ; ce document ne certifie pas que tous les échanges de bout en bout sont validés. Voir `Documentation/build-verification.json` pour le résultat de la vérification indépendante de ce paquet lorsqu’il est disponible.
'''
 (folder/'README.md').write_text(readme,encoding='utf-8')
 print(folder,flush=True)

index={'createdAt':STAMP,'packages':[{'folder':str(OUT/s['file']),'archive':str(OUT/(s['file']+'.zip')),'service':service,'owner':s['owner'],'database':s['db']} for service,s in SPECS.items()]}
(OUT/'INDEX.json').write_text(json.dumps(index,ensure_ascii=False,indent=2),encoding='utf-8')
(OUT/'LISEZ-MOI.txt').write_text('Quatre paquets personnels : Weather (Nour), Forecast (Dhia), Air Quality (Kaouther), DataHub (équipe).\nChaque archive inclut une bibliothèque commune indispensable, pas les autres microservices. Lire README.md avant import/push.\nInfrastructure Eureka / Config Server / RabbitMQ / Keycloak / Gateway partagée obligatoire pour les échanges. Aucun push automatique.\n',encoding='utf-8')
