const fs=require('fs'),path=require('path'),crypto=require('crypto');
const{chromium}=require('../.tools/browser/node_modules/playwright-core');
const root=path.resolve(__dirname,'..'),out=path.join(root,'Documentation/Evidence/Tunisia-Frontend');fs.mkdirSync(out,{recursive:true});
const regions=JSON.parse(fs.readFileSync(path.join(root,'Frontend/src/data/governorates.json')));
const accounts=JSON.parse(fs.readFileSync(path.join(root,'.run/demo-accounts.json')));
const temporary={username:'region-review-'+Date.now(),password:crypto.randomBytes(20).toString('base64url')+'A2!'};
fs.writeFileSync(path.join(root,'.run/registration-test-account.json'),JSON.stringify(temporary));
const checks=[],pageErrors=[];let browser,context,page,accessToken,createdActivityId;
const pass=(name,evidence)=>{checks.push({name,passed:true,...(evidence?{evidence}:{})});console.log('PASS '+name);};
const pause=ms=>new Promise(resolve=>setTimeout(resolve,ms));
async function nav(name){await page.locator('nav').getByRole('button',{name,exact:true}).click();await page.waitForTimeout(120);}
async function signIn(role){await page.getByRole('button',{name:'Se connecter',exact:true}).first().click();await page.locator('#username').fill(accounts[role].username);await page.locator('#password').fill(accounts[role].password);await page.locator('#kc-login').click();await page.locator('aside').waitFor({timeout:60000});}
async function call(url,method='GET',body){const r=await page.request.fetch('http://localhost:8180'+url,{method,headers:{Authorization:'Bearer '+accessToken},...(body?{data:body}:{})});const text=await r.text();let value=null;try{value=text?JSON.parse(text):null;}catch{value=text;}return {status:r.status(),body:value};}
async function saveForm(method,urlPattern){const response=page.waitForResponse(r=>r.request().method()===method&&urlPattern.test(new URL(r.url()).pathname),{timeout:60000});await page.getByRole('button',{name:'Enregistrer',exact:true}).click();const r=await response;if(!r.ok())throw Error('Form save failed HTTP '+r.status()+' '+new URL(r.url()).pathname);const body=await r.json();await page.getByRole('status').filter({hasText:'Enregistré'}).waitFor({timeout:60000});return body;}
async function deleteRow(row){const response=page.waitForResponse(r=>r.request().method()==='DELETE',{timeout:40000});page.once('dialog',d=>d.accept());await row.getByRole('button',{name:'Supprimer',exact:true}).click();const r=await response;if(r.status()!==204)throw Error('Delete returned '+r.status());await row.waitFor({state:'detached'});}
async function browserChecks(){
 let serviceReady=false;for(let attempt=0;attempt<90;attempt++){try{const r=await fetch('http://127.0.0.1:8180/actuator/health',{signal:AbortSignal.timeout(2000)});if(r.ok&&(await r.json()).status==='UP'){serviceReady=true;break;}}catch{}await pause(1000);}if(!serviceReady)throw Error('Gateway did not become ready');
 browser=await chromium.launch({headless:process.env.HEADLESS!=='false',executablePath:'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'});
 context=await browser.newContext({viewport:{width:1500,height:1050}});page=await context.newPage();
 page.on('pageerror',e=>pageErrors.push(e.message));
 page.on('response',async r=>{if(r.url().endsWith('/protocol/openid-connect/token')&&r.ok()){try{const data=await r.json();if(data.access_token)accessToken=data.access_token;}catch{}}});
 await page.goto('http://localhost:8180/',{waitUntil:'domcontentloaded'});
 await page.waitForFunction(()=>Array.from(document.querySelectorAll('button')).some(b=>b.textContent==='Créer un compte'&&!b.disabled),null,{timeout:60000});
 if(await page.locator('aside').count())throw Error('Sidebar visible before login');
 if(await page.getByLabel('Gouvernorat',{exact:true}).count())throw Error('Governorate selector visible before login');
 pass('Public page hides sidebar and governorate selector; signup and login available');
 await page.waitForFunction(()=>document.querySelector('.weather-metrics article strong')?.textContent!=='—');
 await page.screenshot({path:path.join(out,'public-desktop.png'),fullPage:true});
 await page.setViewportSize({width:390,height:844});
 if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('Public mobile page overflows horizontally');
 await page.screenshot({path:path.join(out,'public-mobile.png'),fullPage:true});await page.setViewportSize({width:1500,height:1050});pass('Desktop and mobile public layouts render without horizontal overflow');
 await page.getByRole('button',{name:'Créer un compte',exact:true}).click();await page.locator('#username').waitFor();
 await page.screenshot({path:path.join(out,'registration-form.png'),fullPage:true});
 await page.locator('#username').fill(temporary.username);await page.locator('#email').fill(temporary.username+'@example.test');
 if(await page.locator('#firstName').count())await page.locator('#firstName').fill('Test');if(await page.locator('#lastName').count())await page.locator('#lastName').fill('Region');
 await page.locator('#password').fill(temporary.password);await page.locator('#password-confirm').fill(temporary.password);
 await page.locator('input[type=submit],button[type=submit]').first().click();await page.locator('aside').waitFor({timeout:60000});
 for(let i=0;i<30&&!accessToken;i++)await pause(200);
 if(!accessToken)throw Error('No access token received after PKCE registration');
 const claims=JSON.parse(Buffer.from(accessToken.split('.')[1],'base64url').toString());
 if(!claims.sub)throw Error('Registered user access token has no subject');
 if(!claims.realm_access?.roles?.includes('student')||claims.realm_access.roles.includes('admin'))throw Error('New account must have student role and no admin role');
 if(await page.getByLabel('Gouvernorat',{exact:true}).locator('option').count()!==24)throw Error('Authenticated selector must contain 24 governorates');
 pass('Real Keycloak registration completes, grants student without admin, and shows the 24-governorate selector');
 const coverage=[];
 for(const region of regions){await page.getByLabel('Gouvernorat',{exact:true}).selectOption(region.code);await page.waitForFunction(name=>document.querySelector('.regional-weather h2')?.textContent.startsWith(name)&&document.querySelector('.weather-metrics article strong')?.textContent!=='—'&&document.querySelectorAll('.forecast-strip article').length>0,region.name,{timeout:40000});const values=await page.locator('.weather-metrics article strong').allTextContents();if(values.some(v=>v==='—'))throw Error('Missing regional data');coverage.push({governorate:region.code,metrics:values});}
 pass('All 24 authenticated governorate selections show provider data',coverage);
 await page.getByLabel('Gouvernorat',{exact:true}).selectOption('TATAOUINE');await nav('Météo');
 if(!await page.getByRole('button',{name:'Ajouter une observation',exact:true}).isDisabled())throw Error('Student can write Weather in UI');
 const denied=await call('/api/weather/TATAOUINE/history','POST',{});if(denied.status!==403)throw Error('Student backend write not denied');pass('Student Weather controls are read-only and backend rejects writes with 403');
 await nav('Mon profil');await page.getByRole('button',{name:'Créer mes préférences',exact:true}).click();
 await page.getByLabel('Gouvernorat favori',{exact:true}).waitFor();if(await page.getByLabel('Gouvernorat favori',{exact:true}).locator('option').count()!==24)throw Error('Profile governorate dropdown incomplete');
 await page.getByLabel('Gouvernorat favori',{exact:true}).selectOption('TATAOUINE');await saveForm('POST',/\/api\/users\/me$/);
 await page.locator('tbody').getByRole('button',{name:'Modifier',exact:true}).click();await page.getByLabel('Langue',{exact:true}).selectOption('en');await saveForm('PUT',/\/api\/users\/me$/);
 if((await call('/api/users/me')).body.locale!=='en')throw Error('Profile update did not persist');pass('Registered user creates and updates own MariaDB profile using readable forms');

 await nav('Activités');await page.getByRole('button',{name:'Ajouter une activité',exact:true}).click();
 const activityName='Sortie de vérification '+Date.now();await page.getByLabel('Nom de l’activité',{exact:true}).fill(activityName);await page.getByLabel('Description',{exact:true}).fill('Une promenade calme au parc pour profiter du plein air.');
 await page.getByLabel('Température minimale (°C)',{exact:true}).fill('-10');await page.getByLabel('Température maximale (°C)',{exact:true}).fill('45');await page.getByLabel('Vent maximal (km/h)',{exact:true}).fill('100');await page.getByLabel('Pluie maximale (mm)',{exact:true}).fill('20');
 const created=await saveForm('POST',/\/api\/activities$/);createdActivityId=created.id;
 if(created.embeddingStatus!=='INDEXED')throw Error('New activity was not embedded');
 const row=page.locator('tbody tr').filter({hasText:activityName});await row.waitFor();await row.getByRole('button',{name:'Modifier',exact:true}).click();await page.getByLabel('Durée (minutes)',{exact:true}).fill('60');await saveForm('PUT',/\/api\/activities\//);
 await row.getByRole('button',{name:'Partager l’activité',exact:true}).click();await page.getByRole('status').filter({hasText:'Publication acceptée'}).waitFor();
 pass('Student creates, updates, embeds and publishes an Activity');
 await page.getByLabel('Gouvernorat',{exact:true}).selectOption('TUNIS');await nav('Trouver une activité');await page.getByLabel('Votre envie',{exact:true}).fill('promenade calme au parc');await page.getByRole('button',{name:'Rechercher',exact:true}).click();
 const recommendation=page.locator('.recommendations article.panel').filter({hasText:activityName});await recommendation.waitFor({timeout:60000});await recommendation.getByText('Critères respectés',{exact:true}).first().waitFor();
 await page.screenshot({path:path.join(out,'recommendations-real-data.png'),fullPage:true});
 await recommendation.getByRole('button',{name:'Voir l’évaluation issue des mises à jour',exact:true}).click();await page.getByText(/À partir des événements reçus/).waitFor({timeout:60000});pass('Semantic recommendations and RabbitMQ-derived assessment use the real Tunis weather and air data');

 await nav('Appels entre services');await page.getByLabel('Information à consulter',{exact:true}).waitFor();const choices=await page.getByLabel('Information à consulter',{exact:true}).locator('option').evaluateAll(xs=>xs.map(x=>({id:x.value,label:x.textContent})));
 if(choices.length!==9)throw Error('Expected nine synchronous methods, found '+choices.length);
 for(const choice of choices){await page.getByLabel('Information à consulter',{exact:true}).selectOption(choice.id);if(await page.getByLabel('Activité',{exact:true}).count())await page.getByLabel('Activité',{exact:true}).selectOption(createdActivityId);
  const expectedUrl=new URL((await page.locator('.technical code').textContent()).replace(/^GET /,''),'http://localhost:8180');const request=page.waitForResponse(r=>r.request().method()==='GET'&&new URL(r.url()).pathname===expectedUrl.pathname&&new URL(r.url()).search===expectedUrl.search,{timeout:60000});await page.locator('.panel').getByRole('button').filter({hasText:/Consulter|Vérifier/}).first().click();const response=await request;
  if(response.status()!==200)throw Error('Synchronous method failed: '+choice.id+' HTTP '+response.status());await page.getByLabel('Réponse du service',{exact:true}).waitFor();pass('Browser synchronous call '+choice.label);
 }
 await page.screenshot({path:path.join(out,'synchronous-service-calls.png'),fullPage:true});
 await nav('Mises à jour reçues');
 for(const destination of ['weather','forecast','air-quality','user','activity','datahub']){await page.locator('main select').last().selectOption(destination);await page.getByRole('button',{name:'Lire les événements reçus',exact:true}).click();await page.locator('.event-list').waitFor({timeout:60000});if(!await page.locator('.event-list article').count())throw Error('No persistent received events for '+destination);pass('Browser received-events view '+destination);}
 await page.screenshot({path:path.join(out,'received-events.png'),fullPage:true});
 await nav('Activités');await deleteRow(page.locator('tbody tr').filter({hasText:activityName}));if((await call('/api/activities/'+createdActivityId)).status!==404)throw Error('Activity deletion not persisted');createdActivityId=null;pass('Activity deletion is persisted and returns 404');
 await nav('Mon profil');await deleteRow(page.locator('tbody tr'));if((await call('/api/users/me')).status!==404)throw Error('Profile deletion not persisted');pass('Own profile deletion is persisted and returns 404');
 await page.getByRole('button',{name:'Déconnexion',exact:true}).click();await page.getByRole('button',{name:'Créer un compte',exact:true}).waitFor();if(await page.locator('aside').count())throw Error('Sidebar remains after logout');pass('Logout returns to the public page without a sidebar');

 await signIn('admin');pass('Existing administrator login works');await page.getByLabel('Gouvernorat',{exact:true}).selectOption('ARIANA');
 for(const spec of [
  {tab:'Météo',create:'Ajouter une observation',path:/\/api\/weather\/ARIANA\/history$/,field:'Température (°C)',value:'21',edit:'22'},
  {tab:'Qualité de l’air',create:'Ajouter un relevé',path:/\/api\/air-quality\/ARIANA\/history$/,field:'Particules PM2.5 (µg/m³)',value:'5',edit:'6'},
  {tab:'Prévisions',create:'Ajouter une prévision',path:/\/api\/forecasts\/ARIANA\/runs$/,field:null},
  {tab:'Qualité des données',create:'Ajouter un contrôle',path:/\/api\/datahub\/quality$/,field:'Code du contrôle',value:'UI_VERIFICATION_'+Date.now(),edit:'UI_VERIFICATION_UPDATED_'+Date.now()}
 ]){
  await nav(spec.tab);await page.getByRole('button',{name:spec.create,exact:true}).click();
  if(await page.getByLabel('Source des données',{exact:true}).count())await page.getByLabel('Source des données',{exact:true}).fill('UI_VERIFICATION_NOT_PROVIDER');
  if(spec.field)await page.getByLabel(spec.field,{exact:true}).fill(spec.value);
  const saved=await saveForm('POST',spec.path);const target=page.locator('tbody tr').filter({has:page.locator('small[title="'+saved.id+'"]')});await target.waitFor();
  await target.getByRole('button',{name:'Modifier',exact:true}).click();if(spec.field)await page.getByLabel(spec.field,{exact:true}).fill(spec.edit);else await page.getByRole('button',{name:'+ Ajouter un créneau',exact:true}).click();await saveForm('PUT',new RegExp(spec.path.source.replace(/\$$/,'')+'/'));
  await deleteRow(target);pass('Admin frontend create/read/update/delete '+spec.tab);
 }
 await nav('Vue d’ensemble');await page.getByLabel('Gouvernorat',{exact:true}).selectOption('TUNIS');await page.waitForFunction(()=>document.querySelector('.weather-metrics article strong')?.textContent!=='—');await page.screenshot({path:path.join(out,'authenticated-home.png'),fullPage:true});
 if(pageErrors.length)throw Error('Browser JavaScript errors: '+pageErrors.join('; '));
 pass('No uncaught browser JavaScript errors');
}
(async()=>{const report={passed:false,checks};try{await browserChecks();report.passed=true;}catch(error){report.failure=error.message.replaceAll(temporary.password,'[redacted]').replaceAll(accessToken||'__no_token__','[redacted]');await page?.screenshot({path:path.join(out,'failure.png'),fullPage:true}).catch(()=>{});console.error(report.failure);process.exitCode=1;}finally{await browser?.close();report.fixtureActivityId=createdActivityId||null;report.registrationTestUsername=temporary.username;fs.writeFileSync(path.join(out,'browser-verification.json'),JSON.stringify(report,null,2));}})();
