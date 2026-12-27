const { chromium } = require('@playwright/test');
const fs = require('fs');
(async()=>{
  const b=await chromium.launch({args:['--no-sandbox']});
  const p=await b.newPage({viewport:{width:900,height:980},deviceScaleFactor:2});
  await p.goto('file:///D:/clon-avatan/docs/mockups/retouch-options.html');
  await p.evaluate(()=>{
    const css=document.createElement('style');
    css.textContent=`
    .qhead{display:flex;align-items:center;gap:8px;margin-bottom:8px;height:44px;flex:0 0 auto}
    .qjump{display:flex;align-items:center;gap:7px;height:42px;padding:0 9px 0 7px;border-radius:14px;background:#1D2C56;border:1px solid rgba(107,130,255,.65);box-shadow:0 8px 18px -12px rgba(80,110,255,.8);cursor:pointer}
    .qjump .qji{width:28px;height:28px;border-radius:9px;background:#2F49F5;display:flex;align-items:center;justify-content:center;color:#fff}.qjump .qji .ico{width:17px;height:17px}
    .qjt{display:flex;flex-direction:column;line-height:1}.qjt small{font-size:7px;letter-spacing:.65px;font-weight:800;color:#9FB0FF}.qjt b{font-size:12px;color:#fff;font-weight:800;margin-top:3px}
    .chevdown{width:0;height:0;border-left:4px solid transparent;border-right:4px solid transparent;border-top:5px solid #9FB0FF;margin-left:2px}
    .scrollhint{margin-left:auto;display:flex;align-items:center;gap:6px;color:#A6B3AB;text-align:right;line-height:11px;font-size:8.6px}
    .scrollhint b{color:#F7E77A;font-weight:700}.swipeico{width:27px;height:27px;border-radius:50%;background:#26322C;display:flex;align-items:center;justify-content:center;color:#F7E77A;font-size:15px;font-weight:800;flex:0 0 auto}
    .scrollfab{position:absolute;right:7px;top:37px;z-index:4;width:32px;height:32px;border-radius:50%;background:#2F49F5;color:#fff;display:flex;align-items:center;justify-content:center;font-size:17px;font-weight:800;box-shadow:0 0 0 5px rgba(47,73,245,.22),0 6px 12px rgba(0,0,0,.4)}
    .qmenu{position:absolute;z-index:9;left:14px;right:14px;top:68px;background:#1B2722;border:1px solid rgba(107,130,255,.5);border-radius:20px;padding:12px;box-shadow:0 20px 44px rgba(0,0,0,.62)}
    .qmtop{display:flex;align-items:center;justify-content:space-between;margin-bottom:9px}.qmtop b{font-size:12.5px;color:#F3F4EE}.qmtop span{font-size:8.5px;color:#8B9BFF;font-weight:700}
    .qgrid{display:grid;grid-template-columns:1fr 1fr;gap:6px}
    .qitem{display:flex;align-items:center;gap:7px;min-height:38px;border-radius:12px;background:#0E1512;border:1px solid rgba(243,244,238,.10);padding:0 8px;font-size:11px;font-weight:600;color:#D8E0DA}
    .qitem .qi{width:23px;height:23px;border-radius:8px;background:rgba(243,244,238,.07);display:flex;align-items:center;justify-content:center;font-size:9px;font-weight:800;color:#8B9BFF}
    .qitem .cnt{margin-left:auto;font-size:8.5px;color:#6F8199;font-weight:700}
    .qitem.on{background:#1D2C56;border-color:#5B72FF;color:#fff}.qitem.on .qi{background:#2F49F5;color:#fff}.qitem.on .cnt{color:#C5D0FF}
    .qnote{font-size:8.5px;color:#7D8D85;line-height:12px;margin-top:9px;text-align:center}`;
    document.head.appendChild(css);
    const o=document.querySelector('#opt5');
    o.querySelector('.cap span').textContent='Витрина + подсказка + быстрый переход';
    const sheet=o.querySelector('.sheet'); const handle=sheet.querySelector('.handle');
    const iconHtml=o.querySelector('.ctrl .cicon').innerHTML;
    const head=document.createElement('div'); head.className='qjump'; head.setAttribute('id','qjump');
    head.innerHTML=`<span class="qji">${iconHtml}</span><span class="qjt"><small>БЫСТРЫЙ ПЕРЕХОД</small><b>Кожа</b></span><span class="chevdown"></span>`;
    const hint=document.createElement('div'); hint.className='scrollhint'; hint.innerHTML='<span class="swipeico">↔</span><span>Листайте в сторону<br><b>ещё 20 инструментов →</b></span>';
    const wrap=document.createElement('div'); wrap.className='qhead'; wrap.appendChild(head); wrap.appendChild(hint); handle.insertAdjacentElement('afterend',wrap);
    const rail=o.querySelector('.rail'); const fab=document.createElement('div'); fab.className='scrollfab'; fab.textContent='→'; rail.appendChild(fab);
    const clone=o.cloneNode(true); clone.id='opt5b'; clone.querySelector('.cap b').textContent='Вариант 5 · состояние 2'; clone.querySelector('.cap span').textContent='Быстрый переход открыт';
    const menu=document.createElement('div'); menu.className='qmenu';
    const cats=[['Кожа','К',7,1],['Форма','Ф',5,0],['Взгляд','В',3,0],['Губы','Г',2,0],['Макияж','М',4,0],['Волосы','В',1,0],['Пластика','П',1,0],['Автопортрет','А',1,0]];
    const cats2=[['Кожа','К',7,1],['Форма','Ф',5,0],['Взгляд','В',3,0],['Губы','Г',2,0],['Макияж','М',4,0],['Волосы','В',1,0],['Пластика','П',1,0]];
    menu.innerHTML='<div class="qmtop"><b>Куда перейти?</b><span>7 категорий</span></div><div class="qgrid">'+cats2.map(([n,i,c,on])=>`<div class="qitem ${on?'on':''}"><span class="qi">${i}</span>${n}<span class="cnt">${c}</span></div>`).join('')+'</div><div class="qnote">Выберите категорию — лента сама переедет к её инструментам</div>';
    clone.querySelector('.qhead').insertAdjacentElement('afterend',menu);
    const ov=document.querySelector('.overview'); ov.innerHTML=''; ov.appendChild(o); ov.appendChild(clone);
  });
  await p.waitForTimeout(500);
  await p.addStyleTag({content:'.overview{background:#0b100e;padding:22px}'});
  await p.locator('#opt5').screenshot({path:'docs/mockups/retouch-option-5-final.png'});
  await p.locator('#opt5b').screenshot({path:'docs/mockups/retouch-option-5-jump.png'});
  await p.locator('.overview').screenshot({path:'docs/mockups/retouch-option-5-final-overview.png'});
  fs.writeFileSync('docs/mockups/retouch-option-5-final.html', await p.content());
  await b.close(); console.log('rendered final option 5');
})();
