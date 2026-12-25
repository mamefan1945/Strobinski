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

test('YIN remains stable with DC offset, low amplitude, noise and phase changes',()=>{
 const d=new YinPitchDetector(12000,25,5000);
 for(const hz of [27.5,82.4069,110,440,1760])for(const phase of [0,1.1,2.4]){
  let seed=0x12345678;const random=()=>{seed=(1664525*seed+1013904223)>>>0;return seed/4294967296;};
  const x=Float32Array.from({length:2048},(_,i)=>.22*Math.sin(2*Math.PI*hz*i/12000+phase)+.07+(random()-.5)*.004);
  const p=d.estimate(x);assert.ok(p&&p.isUsable,hz+'Hz did not lock at phase '+phase);
  assert.ok(Math.abs(p.frequencyHz/hz-1)<.0025,hz+'Hz relative error '+p.frequencyHz);
 }
});

test('harmonic analyzer preserves inharmonic partial frequencies',()=>{
 const rate=12000,n=4096,f=[110,220,331.5],amp=[.8,.45,.3];
 const samples=Float32Array.from({length:n},(_,i)=>f.reduce((v,h,k)=>v+amp[k]*Math.sin(2*Math.PI*h*i/rate),0));
 const measured=new HarmonicAnalyzer(rate).estimate(samples,110);
 f.forEach((hz,i)=>{assert.ok(measured[i]);assert.ok(Math.abs(measured[i]-hz)<1.2);});
 assert.ok(Math.abs(measured[2]-measured[0]*3)>.5);
});
test('harmonic analyzer honors its ceiling above 6 kHz',()=>{
 const rate=48000,n=8192,base=2400;
 const samples=Float32Array.from({length:n},(_,i)=>.8*Math.sin(2*Math.PI*base*i/rate)+.45*Math.sin(4*Math.PI*base*i/rate)+.3*Math.sin(6*Math.PI*base*i/rate));
 const full=new HarmonicAnalyzer(rate,12000).estimate(samples,base);
 assert.ok(full[2]);assert.ok(Math.abs(full[2]-7200)<8);
 const limited=new HarmonicAnalyzer(rate,6000).estimate(samples,base);
 assert.equal(limited[2],null);
});


test('reused YIN buffers preserve accuracy across consecutive frequencies',()=>{const d=new YinPitchDetector(12000,25,5000);for(const hz of [27.5,55,82.4069,110,220,440,880,1760,330,73.416]){const p=d.estimate(sine(hz,12000,2048,.71));assert.ok(p&&p.isUsable,'lock '+hz);assert.ok(Math.abs(p.frequencyHz/hz-1)<.003,'error '+hz+': '+p.frequencyHz);}});
test('harmonic diagnostics expose measured frequencies and relative levels',()=>{const rate=48000,n=8192,base=110,amps=[1,.5,.25,.125,.06,.03,.015],x=Float32Array.from({length:n},(_,i)=>amps.reduce((v,a,k)=>v+a*Math.sin(2*Math.PI*base*(k+1)*i/rate),0));const details=new HarmonicAnalyzer(rate,12000).estimateDetailed(x,base);assert.equal(details.length,7);details.forEach((p,i)=>{assert.ok(p&&p.frequencyHz);assert.ok(Math.abs(p.frequencyHz-base*(i+1))<1.5);assert.ok(Number.isFinite(p.relativeDb));});assert.ok(details[1].relativeDb<0);});
test('harmonic diagnostics do not invent absent partials',()=>{const rate=48000,n=8192,base=110,x=Float32Array.from({length:n},(_,i)=>Math.sin(2*Math.PI*base*i/rate));const details=new HarmonicAnalyzer(rate,12000).estimateDetailed(x,base);assert.ok(details[0]);assert.equal(details[1],null);assert.equal(details[6],null);});
