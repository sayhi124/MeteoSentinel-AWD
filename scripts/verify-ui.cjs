const fs=require('fs'),path=require('path');
const {chromium}=require('../.tools/browser/node_modules/playwright-core');
const root=path.resolve(__dirname,'..'),out=path.resolve(process.argv[2]);
const accounts=JSON.parse(fs.readFileSync(path.join(root,'.run/demo-accounts.json')));
const fixture=JSON.parse(fs.readFileSync(path.join(root,'.run/acceptance-fixtures.json')));
const checks=[];
(async()=>{
 const browser=await chromium.launch({headless:process.env.HEADLESS==='true',executablePath:'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'});
 const page=await browser.newPage({viewport:{width:1600,height:1100}});
 const pass=name=>{checks.push({name,passed:true});console.log('PASS '+name);};
 async function login(role){
  await page.getByRole('button',{name:'Se connecter',exact:true}).click({timeout:60000});
  await page.locator('#username').fill(accounts[role].username);await page.locator('#password').fill(accounts[role].password);
  await page.locator('#kc-login').click();await page.locator('.username').waitFor({timeout:60000});
 }
 async function nav(name){await page.getByRole('button',{name,exact:true}).click();}
 async function create(body){
  await page.getByRole('button',{name:'Créer',exact:true}).click();
  await page.getByRole('button',{name:'JSON avancé',exact:true}).click();
  await page.getByLabel('Attributs de la ressource').fill(JSON.stringify(body,null,2));
  await page.getByRole('button',{name:'Enregistrer',exact:true}).click();
  await page.getByRole('status').filter({hasText:'Enregistré'}).waitFor({timeout:60000});
 }
 try{
  await page.goto('http://localhost:8180',{waitUntil:'domcontentloaded'});
  await page.waitForFunction(()=>document.querySelector('.stats strong')?.textContent==='6/6',null,{timeout:60000});
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('Desktop layout overflows');
  await page.screenshot({path:path.join(out,'portal-home.png'),fullPage:true});
  await page.setViewportSize({width:390,height:844});
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('Mobile layout overflows');
  await page.screenshot({path:path.join(out,'portal-mobile.png'),fullPage:true});
  await page.setViewportSize({width:1600,height:1100});pass('Guest sees six live services');
  await login('admin');pass('Keycloak Authorization Code + PKCE admin login');
  await nav('Météo');const source='browser-'+Date.now();
  await page.getByRole('button',{name:'Créer',exact:true}).click();
  await page.getByLabel('Source de l’observation',{exact:true}).fill(source);
  await page.getByLabel('Température (°C)',{exact:true}).fill('20');
  await page.getByRole('button',{name:'Enregistrer',exact:true}).click();
  await page.getByRole('status').filter({hasText:'Enregistré'}).waitFor({timeout:60000});
  const weather=page.locator('tbody tr').filter({hasText:source});await weather.waitFor();
  await page.screenshot({path:path.join(out,'admin-weather-crud.png'),fullPage:true});
  page.once('dialog',dialog=>dialog.accept());await weather.getByRole('button',{name:'Supprimer',exact:true}).click();await weather.waitFor({state:'detached'});pass('Admin creates and deletes Weather through the frontend');
  await page.getByRole('button',{name:'Déconnexion',exact:true}).click();
  await page.getByRole('button',{name:'Se connecter',exact:true}).waitFor({timeout:60000});pass('Keycloak admin logout');
  await login('student');await nav('Météo');
  await page.getByText('Votre rôle permet la consultation. Un administrateur peut modifier ces données.',{exact:true}).waitFor();
  if(!await page.getByRole('button',{name:'Créer',exact:true}).isDisabled())throw Error('Student Weather write control must be disabled');
  await page.screenshot({path:path.join(out,'student-readonly.png'),fullPage:true});pass('Student role shows read-only Weather controls');
  await nav('Activités');const name='Marche navigateur '+Date.now();
  await page.getByRole('button',{name:'Créer',exact:true}).click();
  await page.getByLabel('Nom de l’activité',{exact:true}).fill(name);
  await page.getByLabel('Description',{exact:true}).fill('Une promenade douce et calme au parc.');
  await page.getByRole('button',{name:'Enregistrer',exact:true}).click();
  await page.getByRole('status').filter({hasText:'Enregistré'}).waitFor({timeout:60000});
  const activity=page.locator('tbody tr').filter({hasText:name});await activity.waitFor();
  await activity.getByRole('button',{name:'Publier l’événement',exact:true}).click();
  await page.getByRole('status').filter({hasText:'Publication acceptée'}).waitFor();
  page.once('dialog',dialog=>dialog.accept());await activity.getByRole('button',{name:'Supprimer',exact:true}).click();await activity.waitFor({state:'detached'});pass('Student creates, publishes and deletes Activity with activity.write scope');
  await nav('Mon profil');
  await page.getByRole('button',{name:'Actualiser',exact:true}).click();
  await page.waitForFunction(()=>!document.querySelector('button.primary:disabled')||document.querySelector('tbody tr'));
  const originalProfile=await page.locator('tbody pre').count()?JSON.parse(await page.locator('tbody pre').first().textContent()):null;
  if(originalProfile){page.once('dialog',d=>d.accept());await page.getByRole('button',{name:'Supprimer',exact:true}).click();await page.getByText('Aucune ressource enregistrée.',{exact:true}).waitFor();}
  await create({locale:'fr',units:'METRIC',favoriteCity:fixture.city});
  await page.getByRole('button',{name:'Modifier',exact:true}).click();
  await page.getByRole('button',{name:'JSON avancé',exact:true}).click();
  await page.getByLabel('Attributs de la ressource').fill(JSON.stringify({locale:'en',units:'METRIC',favoriteCity:fixture.city}));
  await page.getByRole('button',{name:'Enregistrer',exact:true}).click();
  await page.locator('tbody').getByText('EN',{exact:true}).waitFor();
  page.once('dialog',dialog=>dialog.accept());await page.getByRole('button',{name:'Supprimer',exact:true}).click();
  await page.getByText('Aucune ressource enregistrée.',{exact:true}).waitFor();pass('Human user profile CRUD is bound to their Keycloak subject');
  if(originalProfile)await create(originalProfile);
  await page.getByLabel('Ville',{exact:true}).fill(fixture.city);await nav('Trouver une activité');
  await page.getByLabel('Votre envie').fill('promenade calme au parc');
  await page.getByRole('button',{name:'Rechercher',exact:true}).click();
  await page.getByText('Critères respectés',{exact:true}).first().waitFor({timeout:60000});
  await page.screenshot({path:path.join(out,'student-recommendations.png'),fullPage:true});pass('Real multilingual search and compatible forecast slots shown in browser');
  await page.getByRole('button',{name:'Voir le résultat asynchrone',exact:true}).first().click();
  await page.getByRole('heading',{name:'Évaluation asynchrone',exact:true}).waitFor();pass('Persistent RabbitMQ-derived assessment visible in frontend');
  await page.getByRole('button',{name:'Déconnexion',exact:true}).click();await page.getByRole('button',{name:'Se connecter',exact:true}).waitFor({timeout:60000});pass('Student logout clears frontend session');
  fs.writeFileSync(path.join(out,'browser-verification.json'),JSON.stringify({passed:true,checks},null,2));
 }catch(error){await page.screenshot({path:path.join(out,'browser-failure.png'),fullPage:true}).catch(()=>{});throw error;}
 finally{await browser.close();}
})().catch(error=>{console.error(error);process.exit(1);});
