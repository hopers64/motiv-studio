const { chromium } = require('@playwright/test');
const fs = require('fs');
(async()=>{
  fs.writeFileSync('docs/mockups/retouch-options.html', fs.readFileSync('docs/mockups/retouch-options.html','utf8').replaceAll('../node_modules/','../../node_modules/'));
  const b=await chromium.launch({args:['--no-sandbox']});
  const p=await b.newPage({viewport:{width:2180,height:980},deviceScaleFactor:2});
  await p.goto('file:///D:/clon-avatan/docs/mockups/retouch-options.html');
  await p.addStyleTag({content:'.overview{background:#0b100e}'});
  await p.waitForTimeout(900);
  for(let i=1;i<=5;i++){ await p.locator('#opt'+i).screenshot({path:`docs/mockups/retouch-option-${i}.png`}); }
  await p.locator('.overview').screenshot({path:'docs/mockups/retouch-options-overview.png'});
  await b.close(); console.log('rendered');
})();
