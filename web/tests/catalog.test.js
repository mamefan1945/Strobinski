const test=require('node:test');
const assert=require('node:assert/strict');
global.window=global;
require('../instruments.js');
const c=global.StrobinskiCatalog;
test('browser catalog mirrors all 13 Android instruments',()=>{
 assert.equal(c.instruments.length,13);
 for(const id of ['armenian_duduk','bulgarian_kaval','guitar','piano','turkish_ney','turkish_oud','banjo','bass_guitar','cello','flute','mandolin','viola','violin'])assert.ok(c.instrument(id));
});
test('guitar presets and piano 88-key range are complete',()=>{
 assert.equal(c.instrument('guitar').presets.length,7);
 const piano=c.preset(c.instrument('piano'),'full_88');assert.equal(piano.strings.length,88);assert.equal(piano.strings[0],'A0');assert.equal(piano.strings[87],'C8');
});
test('temperament targets keep A4 anchored and expose distinct interval offsets',()=>{
 for(const t of ['equal','just_c','pythagorean_c'])assert.ok(Math.abs(c.targetFrequency(442,69,t)-442)<1e-9);
 assert.notEqual(c.targetFrequency(440,60,'equal'),c.targetFrequency(440,60,'just_c'));
});

test('D-kaval chart has 38 validated register-specific patterns',()=>{
 require('../fingerings.js');
 const entries=global.StrobinskiFingerings.dKaval;
 assert.equal(entries.length,38);
 for(const row of entries){assert.equal(row.holes.length,8);assert.match(row.holes,/^[OHCS]{7}[OHC]$/);}
 assert.equal(global.StrobinskiFingerings.find('A5').length,2);
 assert.equal(global.StrobinskiFingerings.find('F#6').length,2);
});
