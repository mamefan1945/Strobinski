const test=require('node:test');
const assert=require('node:assert/strict');
global.window=global;
require('../tunings.js');
function memoryStorage(){const data=new Map();return {getItem:k=>data.has(k)?data.get(k):null,setItem:(k,v)=>data.set(k,String(v))};}
test('custom tunings validate note names and support one to twelve strings',()=>{
 const valid=window.StrobinskiTunings.validNotes;
 assert.deepEqual(valid('E2, A2 D3 G3 B3 E4'),['E2','A2','D3','G3','B3','E4']);
 assert.deepEqual(valid('C♯3 F♭3'),['C#3','Fb3']);
 assert.equal(valid(''),null);assert.equal(valid('H2'),null);assert.equal(valid('C10'),null);assert.equal(valid('C-2'),null);assert.equal(valid('E2 '.repeat(13)),null);
});
test('custom tunings are saved per instrument, editable, and deletable',()=>{
 const store=window.StrobinskiTunings.createStore(memoryStorage());
 const first=store.save('guitar',{name:'Open C',strings:'C2 G2 C3 G3 C4 E4'});
 assert.equal(first.custom,true);assert.equal(store.list('guitar').length,1);assert.equal(store.list('violin').length,0);
 const edited=store.save('guitar',{id:first.id,name:'Open C revised',strings:'C2 G2 C3 G3 C4 E4 G4'});
 assert.equal(edited.id,first.id);assert.equal(edited.strings.length,7);assert.equal(store.list('guitar')[0].name,'Open C revised');
 store.remove('guitar',first.id);assert.equal(store.list('guitar').length,0);
});
test('custom tuning names and note lists reject invalid data',()=>{
 const store=window.StrobinskiTunings.createStore(memoryStorage());
 assert.throws(()=>store.save('guitar',{name:'',strings:'E2 A2'}),/name/);
 assert.throws(()=>store.save('guitar',{name:'Bad',strings:'E2 H2'}),/notes/);
});
