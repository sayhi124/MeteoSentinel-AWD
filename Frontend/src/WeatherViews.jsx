import React from 'react';
export const date=value=>value?new Date(value).toLocaleString('fr-FR',{dateStyle:'short',timeStyle:'short',timeZone:'Africa/Tunis'}):'Non disponible';
export const labels={WALK:'Marche',RUN:'Course à pied',CYCLE:'Vélo',OTHER:'Autre activité'};
export function SourceCredit(){return <p className="source-credit">Données de modèles : <a href="https://open-meteo.com/" target="_blank" rel="noreferrer">Open-Meteo</a> · Air : <a href="https://atmosphere.copernicus.eu/" target="_blank" rel="noreferrer">CAMS</a> · Localités : <a href="https://www.geonames.org/" target="_blank" rel="noreferrer">GeoNames</a> · <a href="https://creativecommons.org/licenses/by/4.0/" target="_blank" rel="noreferrer">CC BY 4.0</a>. La localisation correspond au chef-lieu, pas à une moyenne du gouvernorat.</p>;}
export function EmptyState({title,children,action,label,icon='↗'}){return <div className="empty-state"><span aria-hidden="true">{icon}</span><h2>{title}</h2><p>{children}</p>{action&&<button className="primary" onClick={action}>{label}</button>}</div>;}
export function WeatherOverview({region,data,busy,onRefresh}){
 const w=data.weather,a=data.air,f=data.forecast;
 const stale=w?.validAt&&Date.now()-new Date(w.validAt)>2*3600000;
 const hours=(f?.hours||[]).filter(h=>new Date(h.validAt)>Date.now()-300000).slice(0,8);
 const number=(v,unit)=>v==null?'—':`${Number(v).toLocaleString('fr-FR',{maximumFractionDigits:1})}${unit}`;
 return <section className="panel regional-weather" aria-label="Météo du gouvernorat"><div className="heading"><div><p className="eyebrow">VOTRE GOUVERNORAT</p><h2>{region.name} <span className="location-detail">· {region.capital}</span></h2><p className="subtle">Estimations météo et qualité de l’air · heures locales tunisiennes</p></div><button disabled={busy} onClick={onRefresh}>{busy?'Chargement…':'Actualiser les données affichées'}</button></div>
 {data.error&&<p role="alert" className="notice error">{data.error}</p>}
 <div className={'weather-metrics '+(busy?'loading-metrics':'')} aria-busy={busy}><article><span className="metric-icon">☀</span><p>Température</p><strong>{number(w?.temperatureC,' °C')}</strong><small>{w?date(w.validAt):busy?'Chargement…':'Aucune observation enregistrée'}</small></article><article><span className="metric-icon">↝</span><p>Vent</p><strong>{number(w?.windKmh,' km/h')}</strong><small>À proximité du chef-lieu</small></article><article><span className="metric-icon">◌</span><p>Précipitations</p><strong>{number(w?.precipitationMm,' mm')}</strong><small>Valeur courante du fournisseur</small></article><article><span className="metric-icon">❋</span><p>Qualité de l’air</p><strong>{number(a?.europeanAqi,' AQI')}</strong><small>{a?date(a.validAt):busy?'Chargement…':'Aucune donnée enregistrée'}</small></article></div>
 {stale&&<p className="notice">La météo enregistrée date de plus de deux heures. Une nouvelle collecte est nécessaire ; « Actualiser » relit les données déjà enregistrées.</p>}
 {hours.length>0&&<><div className="forecast-heading"><h3>Les prochaines heures</h3><span>Ressenti · vent · pluie</span></div><div className="forecast-strip">{hours.map(h=><article key={h.validAt}><small>{new Date(h.validAt).toLocaleString('fr-FR',{weekday:'short',hour:'2-digit',minute:'2-digit',timeZone:'Africa/Tunis'})}</small><strong>{number(h.apparentC,'°')}</strong><span>{number(h.windKmh,' km/h')}</span><span>{number(h.rainMm,' mm')}</span></article>)}</div></>}
 {!busy&&!w&&!a&&!hours.length&&!data.error&&<p className="notice">Aucune collecte enregistrée pour ce gouvernorat pour le moment.</p>}
 {(w||f)&&<p className="subtle">Source enregistrée : {(w?.source||f?.source)?.startsWith('Open-Meteo')?'Open-Meteo · modèle météorologique':w?.source||f?.source}. {f&&`Version des prévisions reçue le ${date(f.issuedAt)}.`}</p>}
 <SourceCredit/></section>;
}
const reasonTranslations={
 'Current air quality is missing or stale':'La qualité de l’air est absente ou trop ancienne.',
 'Current air quality exceeds the selected threshold':'L’indice de qualité de l’air dépasse votre seuil.',
 'Insufficient forecast duration':'La prévision ne couvre pas toute la durée de l’activité.',
 'Forecast has gaps':'Il manque des heures dans la prévision.',
 'Temperature, rain or forecast wind is missing':'La température, la pluie ou le vent prévu est manquant.',
 'Apparent temperature outside activity limits':'La température ressentie dépasse les limites de l’activité.',
 'Rain above activity limit':'La pluie prévue dépasse la limite de l’activité.',
 'Wind above activity limit':'Le vent prévu dépasse la limite de l’activité.',
 'Temperature outside activity limits':'La température dépasse les limites de l’activité.'
};
export const explain=text=>reasonTranslations[text]||text;
export function Assessment({value,asynchronous=false}){
 if(!value)return null;
 return <div className="assessment"><div className="heading"><div><h2>{value.activity?.details?.name||value.activityName||'Évaluation de l’activité'}</h2><p className="subtle">{asynchronous?'À partir des événements reçus · seuil AQI 50':'Données consultées au moment de la demande'}{value.computedAt?' · '+date(value.computedAt):''}</p></div>{value.activity&&<span className="badge">{value.activity.details.durationMinutes} min</span>}</div>
 {value.weatherCriteriaMet!==undefined&&<div className={'slot '+(value.weatherCriteriaMet?'compatible':'unsuitable')}><strong>{value.weatherCriteriaMet?'Les critères météo actuels sont respectés':'Les limites météo sont dépassées'}</strong>{(value.reasons||[]).map(r=><p key={r}>{explain(r)}</p>)}<p className="subtle">Cette vérification concerne uniquement la météo actuelle.</p></div>}
 {(value.missingData||[]).map(r=><p className="notice" key={r}>{explain(r)}</p>)}
 {value.slots&&(!value.slots.length?<p className="notice">Aucun créneau futur exploitable. Vérifiez les prévisions enregistrées pour ce gouvernorat.</p>:<div className="slot-list">{value.slots.map(slot=><article className={'slot '+(slot.criteriaMet?'compatible':slot.complete?'unsuitable':'incomplete')} key={slot.startsAt}><div><strong>{date(slot.startsAt)}</strong><small>Fin : {new Date(slot.endsAt).toLocaleTimeString('fr-FR',{hour:'2-digit',minute:'2-digit',timeZone:'Africa/Tunis'})}</small></div><span>{slot.criteriaMet?'Critères respectés':slot.complete?'Limites dépassées':'Données incomplètes'}</span>{slot.reasons?.length>0&&<ul>{slot.reasons.map(r=><li key={r}>{explain(r)}</li>)}</ul>}</article>)}</div>)}
 <p className="subtle">Ces critères ne garantissent pas la sécurité d’une sortie. La qualité de l’air est une estimation courante et ne prédit pas celle du créneau futur.</p><SourceCredit/>
 </div>;
}
export function ResultDetails({value,title='Résultat reçu'}){
 if(!value)return null;
 if(value.slots||value.weatherCriteriaMet!==undefined)return <Assessment value={value} asynchronous={value.mode==='ASYNCHRONOUS_CACHE'}/>;
 const data=value.details||value;
 return <><h3>{title}</h3>{data.name&&<h2>{data.name}</h2>}{data.description&&<p>{data.description}</p>}<dl className="result-fields">{Object.entries(data).filter(([,v])=>typeof v!=='object'&&v!==null).map(([key,v])=><div key={key}><dt>{({cityCode:'Gouvernorat',temperatureC:'Température (°C)',windKmh:'Vent (km/h)',precipitationMm:'Pluie (mm)',source:'Source',validAt:'Valable le',fetchedAt:'Enregistré le',europeanAqi:'AQI européen',pm25:'PM2.5 (µg/m³)',pm10:'PM10 (µg/m³)',favoriteCity:'Gouvernorat favori',locale:'Langue',units:'Unités',issuedAt:'Version reçue le',durationMinutes:'Durée (min)',category:'Type'})[key]||key}</dt><dd>{key.endsWith('At')?date(v):String(v)}</dd></div>)}</dl>{Array.isArray(data.hours)&&<p>{data.hours.length} créneaux horaires reçus.</p>}{Array.isArray(value)&&<p>{value.length} résultat(s) reçu(s).</p>}<details className="technical"><summary>Voir la réponse complète</summary><pre>{JSON.stringify(value,null,2)}</pre></details></>;
}
