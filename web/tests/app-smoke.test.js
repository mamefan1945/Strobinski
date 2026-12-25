const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const path=require('node:path');

function makeElement(id,ctx){
 const el={id,value:'',textContent:'',hidden:false,disabled:false,dataset:{},style:{},options:[],listeners:{},focus(){},showModal(){this.open=true;},close(){this.open=false;},
  classList:{toggle(){}},addEventListener(type,fn){this.listeners[type]=fn;},
  append(option){this.options.push(option);},getContext(){return ctx;},clientWidth:360,clientHeight:360};
 let html='';
 Object.defineProperty(el,'innerHTML',{get(){return html;},set(value){html=value;if(id==='instrument'||id==='preset')this.options=[];}});
 return el;
}
function boot(){
 const noop=()=>{},gradient={addColorStop(){}};
 const ctx=new Proxy({createLinearGradient:()=>gradient,createRadialGradient:()=>gradient},{
  get(target,key){return key in target?target[key]:noop;},
  set(target,key,value){target[key]=value;return true;}
 });
 const elements={};
 const ids=['instrument','preset','preset-label','preset-notes','temperament','a4','a4-value','a4-header','tolerance','tolerance-value','sensitivity','sensitivity-value','density','density-value','damping','damping-value','input-device','input-refresh','settings-panel','settings-toggle','settings-close','settings-tone','tone','tone-panel','tone-close','tone-frequency','tone-frequency-text','tone-frequency-value','tone-note','tone-waveform','tone-harmonics','tone-harmonics-value','tone-volume','tone-volume-value','tone-play','tone-self-test','tone-self-test-result','start','status','freeze','harmonic','instrument-panel','instrument-visual','gauge','history','history-clear','history-readout','harmonic-diagnostics','analysis-latency','harmonic-readout','setting-help-dialog','setting-help-title','setting-help-body','setting-help-close','custom-tuning-actions','custom-tuning-add','custom-tuning-edit','custom-tuning-delete','custom-tuning-dialog','custom-tuning-title','custom-tuning-name','custom-tuning-notes','custom-tuning-error','custom-tuning-save','custom-tuning-close','custom-tuning-cancel','custom-instrument-add','custom-instrument-edit','custom-instrument-delete','custom-instrument-dialog','custom-instrument-title','custom-instrument-name','custom-instrument-kind','custom-instrument-strings','custom-instrument-notes','custom-instrument-fretted','custom-instrument-wind','custom-instrument-hole-count','custom-instrument-patterns','custom-instrument-error','custom-instrument-save','custom-instrument-close','custom-instrument-cancel'];
 const defaults={a4:'440',tolerance:'5',sensitivity:'65',density:'4',damping:'25',temperament:'equal','tone-frequency':'0.5','tone-frequency-text':'440','tone-harmonics':'8','tone-volume':'18'};
 for(const id of ids)elements[id]=makeElement(id,ctx),elements[id].value=defaults[id]||'';
 const document={visibilityState:'visible',getElementById:id=>elements[id]||null,createElement:()=>makeElement('option',ctx),querySelectorAll:()=>[],addEventListener(){}};
 const window={devicePixelRatio:1,addEventListener(){}};
 const storage=new Map(),localStorage={getItem(k){return storage.has(k)?storage.get(k):null;},setItem(k,v){storage.set(k,String(v));}};
 const context={window,document,navigator:{},location:{protocol:'file:'},localStorage,performance:{now:()=>100},requestAnimationFrame:()=>1};
 vm.createContext(context);
 for(const file of ['instruments.js','dsp.js','fingerings.js','tunings.js','custom-instruments.js','app.js'])vm.runInContext(fs.readFileSync(path.join(__dirname,'..',file),'utf8'),context,{filename:file});
 return {window,elements,localStorage};
}
test('web entrypoint loads all tuner dependencies before app startup',()=>{
 const html=fs.readFileSync(path.join(__dirname,'..','index.html'),'utf8');
 const sw=fs.readFileSync(path.join(__dirname,'..','sw.js'),'utf8');
 const required=['instruments.js','dsp.js','fingerings.js','tunings.js','custom-instruments.js'];
 const positions=required.map(file=>html.indexOf('./'+file));
 assert.ok(positions.every(x=>x>=0),'index.html must load every tuner dependency');
 assert.ok(positions.every((x,i)=>i===0||x>positions[i-1]),'dependencies must load in order');
 assert.ok(html.indexOf('./app.js')>positions[positions.length-1],'app.js must load after dependencies');
 for(const file of required)assert.ok(sw.includes('./'+file),'service worker must precache '+file);
});

test('custom instrument editor controls and dialog exist in the shipped page',()=>{
 const html=fs.readFileSync(path.join(__dirname,'..','index.html'),'utf8');
 const required=['custom-instrument-add','custom-instrument-edit','custom-instrument-delete','custom-instrument-dialog','custom-instrument-title','custom-instrument-close','custom-instrument-name','custom-instrument-kind','custom-instrument-strings','custom-instrument-notes','custom-instrument-fretted','custom-instrument-wind','custom-instrument-hole-count','custom-instrument-patterns','custom-instrument-error','custom-instrument-save','custom-instrument-cancel'];
 for(const id of required)assert.match(html,new RegExp('id="'+id+'"'),'missing required browser UI element: '+id);
 assert.match(html,/custom-instrument-add[^>]*>[^<]*CREATE CUSTOM INSTRUMENT/);
});
 
test('browser tuner boots and renders every Android instrument preset',()=>{
 const {window,elements}=boot(),catalog=window.StrobinskiCatalog;
 assert.equal(elements.instrument.options.length,13);
 let rendered=0;
 for(const instrument of catalog.instruments){
  elements.instrument.listeners.change({target:{value:instrument.id}});
  assert.equal(elements.preset.options.length,instrument.presets.length,instrument.id+' preset count');
  for(const preset of instrument.presets){
   elements.preset.listeners.change({target:{value:preset.id}});
   assert.equal(elements.preset.value,preset.id);
   const visual=elements['instrument-visual'].innerHTML;
   if(['guitar','bass_guitar','mandolin','banjo'].includes(instrument.id)){
    assert.match(visual,/<svg /,instrument.id+'/'+preset.id+' fretboard svg');
    assert.match(visual,/<rect x="48" y="5"/,instrument.id+'/'+preset.id+' headstock');
    assert.match(visual,/stroke="#e2c58e" stroke-width="5"/,instrument.id+'/'+preset.id+' nut');
    assert.equal((visual.match(/stroke-width="2"/g)||[]).length>=5,true,instrument.id+'/'+preset.id+' fret wires');
   }
   else assert.match(visual,/<svg /,instrument.id+'/'+preset.id+' visual');
   rendered++;
  }
 }
 assert.equal(rendered,catalog.instruments.reduce((n,x)=>n+x.presets.length,0));
});

test('fretboard model matches Android open-string and fretted-note behavior',()=>{
 const catalog=boot().window.StrobinskiCatalog;
 const guitar=catalog.instrument('guitar').presets[0].strings;
 const open=catalog.fretboardModel(guitar,64,5);
 assert.deepEqual(Array.from(open,x=>x.n),['E4','B3','G3','D3','A2','E2']);
 assert.equal(open.find(x=>x.i===5).open,true);
 assert.equal(open.find(x=>x.i===5).fret,0);
 const fretted=catalog.fretboardModel(guitar,60,null);
 assert.equal(fretted.find(x=>x.n==='E4').fret,null);
 assert.equal(fretted.find(x=>x.n==='B3').fret,1);
 assert.equal(fretted.find(x=>x.n==='G3').fret,5);
 assert.equal(fretted.find(x=>x.n==='E2').fret,null);
 assert.equal(fretted.every(x=>!x.open),true);
});

test('every settings and tone-generator label has a help explanation and dialog UI',()=>{
 const html=fs.readFileSync(path.join(__dirname,'..','index.html'),'utf8');
 const app=fs.readFileSync(path.join(__dirname,'..','app.js'),'utf8');
 const {window}=boot();
 const helpMarkup=html.slice(html.indexOf('<section class="settings-panel"'),html.indexOf('<dialog id="custom-tuning-dialog"'));
 const keys=Array.from(helpMarkup.matchAll(/<label[^>]*for="([^"]+)"/g),m=>m[1]);
 const help=window.StrobinskiSettingHelp;
 assert.ok(help);
 for(const key of keys)assert.ok(help[key], 'missing setting help: '+key);
 assert.match(html,/<dialog id="setting-help-dialog"/);
 assert.match(app,/info\.addEventListener\('click'/);
 assert.match(app,/helpDialog\.showModal\(\)/);
 assert.match(app,/setting-help-close/);
});

test('custom tunings can be created, selected, edited, and deleted without losing the fretboard',()=>{
 const {window,elements,localStorage}=boot();
 elements.instrument.listeners.change({target:{value:'guitar'}});
 elements['custom-tuning-add'].listeners.click();
 assert.equal(elements['custom-tuning-dialog'].open,true);
 elements['custom-tuning-name'].value='Open C';
 elements['custom-tuning-notes'].value='C2 G2 C3 G3 C4 E4';
 elements['custom-tuning-save'].listeners.click();
 assert.equal(elements['custom-tuning-dialog'].open,false);
 assert.equal(elements.preset.value.startsWith('custom-'),true);
 assert.equal(elements.preset.options.some(x=>x.value===elements.preset.value),true);
 assert.match(elements['instrument-visual'].innerHTML,/NECK \/ FIRST FIVE FRETS/);
 assert.match(elements['instrument-visual'].innerHTML,/C2/);
 assert.equal(elements['custom-tuning-edit'].hidden,false);
 elements['custom-tuning-edit'].listeners.click();
 assert.equal(elements['custom-tuning-name'].value,'Open C');
 elements['custom-tuning-name'].value='Open C 7';
 elements['custom-tuning-notes'].value='C2 G2 C3 G3 C4 E4 G4';
 elements['custom-tuning-save'].listeners.click();
 assert.match(elements['preset-notes'].textContent,/G4/);
 assert.ok(localStorage.getItem('strobinski_custom_tunings'));
 elements['custom-tuning-delete'].listeners.click();
 assert.equal(elements['custom-tuning-edit'].hidden,true);
 assert.equal(elements.preset.value,'standard');
});

test('Turkish Oud pegbox is rotated -90 degrees while course labels remain horizontal',()=>{
 const {elements}=boot();
 elements.instrument.listeners.change({target:{value:'turkish_oud'}});
 const visual=elements['instrument-visual'].innerHTML;
 assert.match(visual,/<g class="oud-pegbox" transform="rotate\(-90 250 55\)">/);
 assert.match(visual,/<\/g><text x="250" y="126"/);
 assert.match(visual,/OUD · 11-PEG LAYOUT/);
});

test('custom Turkish Oud tuning keeps six courses aligned with the peg visual',()=>{
 const {elements}=boot();
 elements.instrument.listeners.change({target:{value:'turkish_oud'}});
 elements['custom-tuning-add'].listeners.click();
 elements['custom-tuning-name'].value='My Oud';
 elements['custom-tuning-notes'].value='C2 G2 C3 G3 C4';
 elements['custom-tuning-save'].listeners.click();
 assert.match(elements['custom-tuning-error'].textContent,/six courses/);
 assert.equal(elements['custom-tuning-dialog'].open,true);
 elements['custom-tuning-notes'].value='C2 G2 C3 G3 C4 D4';
 elements['custom-tuning-save'].listeners.click();
 assert.equal(elements['custom-tuning-dialog'].open,false);
 assert.match(elements['preset-notes'].textContent,/D4/);
 assert.match(elements['instrument-visual'].innerHTML,/OUD · 11-PEG LAYOUT/);
});

test('custom instrument editor creates, edits, and deletes a 1–8 string fretboard',()=>{
 const {window,elements}=boot();
 elements['custom-instrument-add'].listeners.click();
 elements['custom-instrument-name'].value='Eight string guitar';
 elements['custom-instrument-kind'].value='strings';
 elements['custom-instrument-kind'].listeners.change();
 elements['custom-instrument-notes'].value='F#1 B1 E2 A2 D3 G3 B3 E4';
 elements['custom-instrument-fretted'].checked=true;
 elements['custom-instrument-save'].listeners.click();
 assert.equal(elements['custom-instrument-dialog'].open,false);
 assert.equal(elements.instrument.value.startsWith('custom-instrument-'),true);
 let visual=elements['instrument-visual'].innerHTML;
 assert.match(visual,/EIGHT STRING GUITAR · NECK/);
 assert.equal((visual.match(/stroke-linecap="round"/g)||[]).length,8);
 elements['custom-instrument-edit'].listeners.click();
 elements['custom-instrument-name'].value='One string instrument';
 elements['custom-instrument-notes'].value='A3';
 elements['custom-instrument-save'].listeners.click();
 visual=elements['instrument-visual'].innerHTML;
 assert.match(visual,/ONE STRING INSTRUMENT · NECK/);
 assert.equal((visual.match(/stroke-linecap="round"/g)||[]).length,1);
 elements['custom-instrument-delete'].listeners.click();
 assert.equal(elements['custom-instrument-edit'].hidden,true);
});
test('custom wind instrument displays its defined hole count and stores fingering patterns',()=>{
 const {window,elements,localStorage}=boot();
 elements['custom-instrument-add'].listeners.click();
 elements['custom-instrument-name'].value='Ten-hole flute';
 elements['custom-instrument-kind'].value='wind';
 elements['custom-instrument-kind'].listeners.change();
 elements['custom-instrument-hole-count'].value='10';
 elements['custom-instrument-patterns'].value='C4: CCCCCCOOHH\nD4: CCCCCOOHHH';
 elements['custom-instrument-save'].listeners.click();
 assert.equal(elements['custom-instrument-error'].textContent,'');
 const visual=elements['instrument-visual'].innerHTML;
 assert.match(visual,/TEN-HOLE FLUTE · 10 HOLES/);
 assert.equal((visual.match(/<circle /g)||[]).length,10);
 const records=JSON.parse(localStorage.getItem('strobinski_custom_instruments'));
 assert.deepEqual(records[0].patterns.map(x=>x.note),['C4','D4']);
 assert.equal(records[0].patterns[0].holes,'CCCCCCOOHH');
});

test('web app has a complete installable PWA manifest and install prompt',()=>{
 const root=path.join(__dirname,'..');
 const html=fs.readFileSync(path.join(root,'index.html'),'utf8');
 const manifest=JSON.parse(fs.readFileSync(path.join(root,'manifest.webmanifest'),'utf8'));
 const sw=fs.readFileSync(path.join(root,'sw.js'),'utf8');
 const app=fs.readFileSync(path.join(root,'app.js'),'utf8');
 assert.equal(manifest.name,'Strobinski — Precision Strobe Tuner');
 assert.equal(manifest.short_name,'Strobinski');
 assert.equal(manifest.start_url,'./');
 assert.equal(manifest.scope,'./');
 assert.equal(manifest.display,'standalone');
 assert.ok(manifest.icons.some(x=>x.sizes==='108x108'&&x.purpose==='any'&&x.type==='image/png'));
 assert.ok(manifest.icons.some(x=>x.sizes==='108x108'&&x.purpose==='any'&&x.type==='image/png'));
 assert.ok(manifest.icons.some(x=>x.sizes==='512x512'&&x.purpose==='maskable'&&x.type==='image/png'));
 assert.ok(fs.existsSync(path.join(root,'icon.png')));
 assert.match(html,/<link rel="manifest" href="\.\/manifest\.webmanifest">/);
 assert.match(html,/id="install-app"[^>]*hidden/);
 assert.match(sw,/strobinski-v21/);
 assert.match(sw,/\.\/manifest\.webmanifest/);
 assert.match(sw,/\.\/icon\.png/);
 assert.match(app,/beforeinstallprompt/);
 assert.match(app,/appinstalled/);
});


test('history, harmonic diagnostics, and full piano range are wired',()=>{const html=fs.readFileSync(path.join(__dirname,'..','index.html'),'utf8'),app=fs.readFileSync(path.join(__dirname,'..','app.js'),'utf8');for(const id of ['history-clear','history-readout','harmonic-diagnostics','harmonic-readout','analysis-latency'])assert.match(html,new RegExp('id="'+id+'"'));assert.match(app,/PIANO · 88-KEY RANGE/);assert.match(app,/whiteMidi/);assert.match(app,/12000/);assert.match(app,/relativeDb/);});
