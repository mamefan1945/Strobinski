const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const path=require('node:path');

function makeElement(id,ctx){
 const el={id,value:'',textContent:'',hidden:false,disabled:false,dataset:{},style:{},options:[],listeners:{},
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
 const ids=['instrument','preset','preset-label','preset-notes','temperament','a4','a4-value','a4-header','tolerance','tolerance-value','sensitivity','sensitivity-value','density','density-value','damping','damping-value','input-device','input-refresh','settings-panel','settings-toggle','settings-close','settings-tone','tone','tone-panel','tone-close','tone-frequency','tone-frequency-text','tone-frequency-value','tone-note','tone-waveform','tone-harmonics','tone-harmonics-value','tone-volume','tone-volume-value','tone-play','tone-self-test','tone-self-test-result','start','status','freeze','harmonic','instrument-panel','instrument-visual','gauge','history','setting-help-dialog','setting-help-title','setting-help-body','setting-help-close'];
 const defaults={a4:'440',tolerance:'5',sensitivity:'65',density:'4',damping:'25',temperament:'equal','tone-frequency':'0.5','tone-frequency-text':'440','tone-harmonics':'8','tone-volume':'18'};
 for(const id of ids)elements[id]=makeElement(id,ctx),elements[id].value=defaults[id]||'';
 const document={visibilityState:'visible',getElementById:id=>elements[id]||null,createElement:()=>makeElement('option',ctx),querySelectorAll:()=>[],addEventListener(){}};
 const window={devicePixelRatio:1,addEventListener(){}};
 const localStorage={getItem(){return null;},setItem(){}};
 const context={window,document,navigator:{},location:{protocol:'file:'},localStorage,performance:{now:()=>100},requestAnimationFrame:()=>1};
 vm.createContext(context);
 for(const file of ['instruments.js','dsp.js','fingerings.js','app.js'])vm.runInContext(fs.readFileSync(path.join(__dirname,'..',file),'utf8'),context,{filename:file});
 return {window,elements};
}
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
 const keys=Array.from(html.matchAll(/<label[^>]*for="([^"]+)"/g),m=>m[1]);
 const help=window.StrobinskiSettingHelp;
 assert.ok(help);
 for(const key of keys)assert.ok(help[key], 'missing setting help: '+key);
 assert.match(html,/<dialog id="setting-help-dialog"/);
 assert.match(app,/info\.addEventListener\('click'/);
 assert.match(app,/helpDialog\.showModal\(\)/);
 assert.match(app,/setting-help-close/);
});
