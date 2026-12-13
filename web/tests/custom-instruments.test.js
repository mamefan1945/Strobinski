const test=require('node:test');
const assert=require('node:assert/strict');
global.window=global;
require('../custom-instruments.js');
function memoryStorage(){const data=new Map();return {getItem:k=>data.has(k)?data.get(k):null,setItem:(k,v)=>data.set(k,String(v))};}
test('custom string instruments support 1 through 12 strings, including 7 and 8',()=>{
 const validate=window.StrobinskiCustomInstruments.validate;
 for(const count of [1,2,3,7,8,12]){
  const notes=['C','C#','D','D#','E','F','F#','G','G#','A','A#','B'];const strings=Array.from({length:count},(_,i)=>notes[i]+'2').join(' ');
  const result=validate({name:count+' string',kind:'strings',strings,fretted:true});
  assert.equal(result.strings.length,count);assert.equal(result.fretted,true);
 }
 assert.throws(()=>validate({name:'Too many',kind:'strings',strings:Array(13).fill('C3').join(' ')}),/1–12/);
});
test('custom wind instruments support variable hole counts and O C H fingering states',()=>{
 const validate=window.StrobinskiCustomInstruments.validate;
 const result=validate({name:'Ten hole flute',kind:'wind',holeCount:10,patterns:'C4: CCCCCCOOHH\nD4: CCCCCOOHHH'});
 assert.equal(result.holeCount,10);assert.deepEqual(result.patterns.map(x=>x.holes),['CCCCCCOOHH','CCCCCOOHHH']);
 const zero=validate({name:'No-hole wind',kind:'wind',holeCount:0,patterns:'A4:'});
 assert.equal(zero.holeCount,0);assert.equal(zero.patterns[0].holes,'');
});
test('wind fingering validation rejects wrong hole counts, duplicate notes, and invalid states',()=>{
 const validate=window.StrobinskiCustomInstruments.validate;
 assert.throws(()=>validate({name:'Bad',kind:'wind',holeCount:6,patterns:'C4: CCCCC'}),/exactly 6/);
 assert.throws(()=>validate({name:'Bad',kind:'wind',holeCount:6,patterns:'C4: CCCCCO\nC4: CCCCOO'}),/only one/);
 assert.throws(()=>validate({name:'Bad',kind:'wind',holeCount:6,patterns:'C4: CCCCXZ'}),/Use one fingering/);
});
test('custom instrument profiles persist, update, and delete',()=>{
 const store=window.StrobinskiCustomInstruments.createStore(memoryStorage());
 const created=store.save({name:'8-string guitar',kind:'strings',strings:'F#1 B1 E2 A2 D3 G3 B3 E4',fretted:true});
 assert.equal(created.customInstrument,true);assert.equal(created.presets[0].strings.length,8);
 const edited=store.save({id:created.id,name:'7-string guitar',kind:'strings',strings:'B1 E2 A2 D3 G3 B3 E4',fretted:true});
 assert.equal(edited.id,created.id);assert.equal(edited.presets[0].strings.length,7);
 assert.equal(store.list().length,1);store.remove(created.id);assert.equal(store.list().length,0);
});
