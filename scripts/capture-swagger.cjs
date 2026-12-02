// Capture the actual unified portal and verify its service selector.
const path = require('path');
const fs = require('fs');
const {chromium} = require('../.tools/postman/node_modules/playwright-core');
(async () => {
  const output=path.resolve(process.argv[2]);
  const browser=await chromium.launch({headless:true,executablePath:'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'});
  try {
    const page=await browser.newPage({viewport:{width:1600,height:1100}});
    await page.goto('http://127.0.0.1:8180/swagger-ui/index.html',{waitUntil:'networkidle'});
    await page.locator('.opblock').first().waitFor({timeout:30000});
    const options=await page.locator('.topbar select option').allTextContents();
    if(options.length!==7)throw new Error('Expected seven Swagger service choices: '+JSON.stringify(options));
    await page.screenshot({path:path.join(output,'swagger-portal.png'),fullPage:true});
    const list=page.locator('.opblock-get').filter({has:page.locator('.opblock-summary-path[data-path="/api/activities"]')});
    await list.locator('.opblock-summary').click();
    await list.getByRole('button',{name:'Try it out'}).click();
    const executed=page.waitForResponse(response=>response.url().startsWith('http://127.0.0.1:8180/api/activities')&&response.request().method()==='GET');
    await list.getByRole('button',{name:'Execute',exact:true}).click();
    const response=await executed;
    if(response.status()!==200)throw new Error('Swagger Try-it-out failed: '+response.status());
    await page.screenshot({path:path.join(output,'swagger-try-it-out.png'),fullPage:true});
    await page.locator('.topbar select').selectOption({label:'Forecast'});
    await page.waitForFunction(()=>document.querySelector('.info .title')?.textContent.includes('Forecast'));
    await page.screenshot({path:path.join(output,'swagger-forecast.png'),fullPage:true});
    fs.writeFileSync(path.join(output,'swagger-browser-check.json'),JSON.stringify({services:options,url:page.url(),tryItOutUrl:response.url(),tryItOutStatus:response.status(),passed:true},null,2));
    console.log('Seven service options verified and portal screenshot captured');
  } finally {await browser.close();}
})().catch(error=>{console.error(error);process.exit(1);});
