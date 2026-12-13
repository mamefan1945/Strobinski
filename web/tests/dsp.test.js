const test=require('node:test');
const assert=require('node:assert/strict');
global.window=global;
require('../dsp.js');
const {YinPitchDetector,PitchStabilizer,HarmonicAnalyzer}=global.StrobinskiDSP;
function sine(hz,rate=12000,n=4096,phase=0){return Float32Array.from({length:n},(_,i)=>.65*Math.sin(2*Math.PI*hz*i/rate+phase));}
test('YIN estimates common musical fundamentals within 0.25%',()=>{
 const d=new YinPitchDetector(12000,25,5000);
 for(const hz of [27.5,55,82.4069,110,220,440,880,1760]){
  const p=d.estimate(sine(hz));assert.ok(p&&p.isUsable, 'no lock at '+hz);
  assert.ok(Math.abs(p.frequencyHz/hz-1)<.0025, hz+'Hz error '+p.frequencyHz);
 }
});
test('YIN rejects silence and respects instrument frequency limits',()=>{
 const d=new YinPitchDetector(12000,100,1000);
 assert.equal(d.estimate(new Float32Array(4096)),null);
 assert.equal(d.estimate(sine(55)),null);
});
test('stabilizer holds brief dropouts and rejects weak octave jumps',()=>{
 const s=new PitchStabilizer(3,150,.9,700),a={frequencyHz:220,confidence:.98,isUsable:true};
 assert.equal(s.update(a,0).frequencyHz,220);
 assert.equal(s.update(null,200).frequencyHz,220);
 assert.equal(s.update({frequencyHz:440,confidence:.7,isUsable:true},250).frequencyHz,220);
});
test('harmonic analyzer independently measures seven partials',()=>{
 const rate=48000,base=110,n=8192,x=Float32Array.from({length:n},(_,i)=>[1,.7,.4,.3,.2,.15,.1].reduce((v,a,k)=>v+a*Math.sin(2*Math.PI*base*(k+1)*i/rate),0));
 const p=new HarmonicAnalyzer(rate,12000).estimate(x,base);
 assert.equal(p.length,7);
 p.forEach((hz,i)=>{assert.ok(hz);assert.ok(Math.abs(hz-base*(i+1))<1.5, 'partial '+(i+1)+'='+hz);});
});

test('strobe density scales all seven Android marker bands',()=>{
 assert.deepEqual(global.StrobinskiDSP.strobeMarkerCounts(2),[128,64,32,16,8,4,2]);
 assert.deepEqual(global.StrobinskiDSP.strobeMarkerCounts(4),[256,128,64,32,16,8,4]);
 assert.deepEqual(global.StrobinskiDSP.strobeMarkerCounts(8),[512,256,128,64,32,16,8]);
});
