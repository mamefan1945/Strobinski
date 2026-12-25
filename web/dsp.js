/* Browser DSP: sample-rate-aware YIN, temporal stabilization, and measured spectral partials. */
(() => {
  class YinPitchDetector {
    constructor(sampleRate=12000,minHz=25,maxHz=5000,threshold=.15){this.sampleRate=sampleRate;this.minHz=minHz;this.maxHz=maxHz;this.threshold=threshold;this.diff=new Float64Array(2049);this.cmnd=new Float64Array(2049);}
    setFrequencyRange(min,max){if(!(min>0&&max>min&&max<this.sampleRate/2))throw Error("Invalid pitch range");this.minHz=min;this.maxHz=max;}
    setThreshold(v){if(v<.05||v>.35)throw Error("Threshold must be 0.05–0.35");this.threshold=v;}
    estimate(samples){
      if(samples.length<2048)return null;
      let mean=0;for(let i=0;i<samples.length;i++)mean+=samples[i];mean/=samples.length;
      let energy=0;for(let i=0;i<samples.length;i++){const v=samples[i]-mean;energy+=v*v;}
      const rms=Math.sqrt(energy/samples.length);if(rms<.0004)return null;
      const minTau=Math.max(2,Math.floor(this.sampleRate/this.maxHz)),maxTau=Math.min(Math.floor(samples.length/2),Math.floor(this.sampleRate/this.minHz));
      if(maxTau<=minTau+2)return null;
      if(this.diff.length<=maxTau){this.diff=new Float64Array(maxTau+1);this.cmnd=new Float64Array(maxTau+1);}
      const diff=this.diff,cmnd=this.cmnd;diff.fill(0,0,maxTau+1);cmnd.fill(0,0,maxTau+1);
      for(let tau=1;tau<=maxTau;tau++){let sum=0;for(let i=0,limit=samples.length-tau;i<limit;i++){const delta=samples[i]-samples[i+tau];sum+=delta*delta;}diff[tau]=sum;}
      cmnd[0]=1;let running=0;
      for(let tau=1;tau<=maxTau;tau++){running+=diff[tau];cmnd[tau]=running>0?diff[tau]*tau/running:1;}
      let candidate=-1;
      for(let tau=minTau;tau<=maxTau;tau++){if(cmnd[tau]<this.threshold){while(tau+1<=maxTau&&cmnd[tau+1]<cmnd[tau])tau++;candidate=tau;break;}}
      if(candidate<0){let best=minTau;for(let i=minTau;i<=maxTau;i++)if(cmnd[i]<cmnd[best])best=i;if(cmnd[best]>.35)return null;candidate=best;}
      const l=diff[Math.max(minTau,candidate-1)],c=diff[candidate],r=diff[Math.min(maxTau,candidate+1)],den=l-2*c+r;
      const shift=Math.abs(den)>1e-12?Math.max(-1,Math.min(1,.5*(l-r)/den)):0,frequency=this.sampleRate/(candidate+shift),confidence=Math.max(0,Math.min(1,1-cmnd[candidate]));
      if(!Number.isFinite(frequency)||frequency<this.minHz||frequency>this.maxHz)return null;
      return {frequencyHz:frequency,confidence,rms,isUsable:confidence>=.55};
    }
  }
  class PitchStabilizer {
    constructor(historySize=3,snapCents=150,snapConfidence=.90,dropoutMs=700){this.size=historySize;this.snapCents=snapCents;this.snapConfidence=snapConfidence;this.dropoutMs=dropoutMs;this.history=[];this.last=null;this.lastAt=0;}
    update(candidate,now=performance.now()){
      if(!candidate?.isUsable){if(this.last&&now-this.lastAt<=this.dropoutMs)return this.last;this.history=[];this.last=null;this.lastAt=0;return null;}
      if(this.last){const cents=1200*Math.log2(candidate.frequencyHz/this.last.frequencyHz);if(Math.abs(cents)>=this.snapCents){if(candidate.confidence<this.snapConfidence)return this.last;this.history=[];}}
      this.history.push(candidate);while(this.history.length>this.size)this.history.shift();
      const sorted=this.history.map(x=>x.frequencyHz).sort((a,b)=>a-b),frequencyHz=this.history.length<this.size?candidate.frequencyHz:sorted[Math.floor(this.history.length/2)];
      this.last={...candidate,frequencyHz};this.lastAt=now;return this.last;
    }
  }
  class HarmonicAnalyzer {
    constructor(sampleRate=48000,maxHz=12000){this.sampleRate=sampleRate;this.maxHz=maxHz;this.re=null;this.im=null;this.window=null;this.windowSize=0;}
    estimate(samples,fundamentalHz){return this.estimateDetailed(samples,fundamentalHz).map(x=>x?.frequencyHz??null);}
    estimateDetailed(samples,fundamentalHz){
      const n=samples.length;if(n<256||(n&(n-1))!==0||fundamentalHz<=0)return Array(7).fill(null);
      if(this.windowSize!==n){this.re=new Float64Array(n);this.im=new Float64Array(n);this.window=Float64Array.from({length:n},(_,i)=>.5-.5*Math.cos(2*Math.PI*i/(n-1)));this.windowSize=n;}
      const re=this.re,im=this.im;re.fill(0);im.fill(0);
      for(let i=0;i<n;i++)re[i]=samples[i]*this.window[i];
      this.fft(re,im);
      const peaks=Array(7).fill(0),bins=Array(7).fill(0);
      for(let h=1;h<=7;h++){
        const expected=fundamentalHz*h;if(expected>=Math.min(this.maxHz,this.sampleRate*.49))continue;
        const eb=expected*n/this.sampleRate,radius=Math.max(2,Math.ceil(eb*.07)),first=Math.max(1,Math.floor(eb)-radius),last=Math.min(n/2-1,Math.floor(eb)+radius);
        let best=-1,power=0;for(let b=first;b<=last;b++){const q=re[b]*re[b]+im[b]*im[b];if(q>power){power=q;best=b;}}
        if(best>0){const logMag=b=>Math.log(Math.max(1e-20,Math.hypot(re[b],im[b]))),l=logMag(best-1),c=logMag(best),r=logMag(best+1),den=l-2*c+r,correction=Math.abs(den)>1e-12?Math.max(-.5,Math.min(.5,.5*(l-r)/den)):0;bins[h-1]=best+correction;peaks[h-1]=power;}
      }
      const base=peaks[0],baseAmplitude=Math.sqrt(base);
      return peaks.map((power,i)=>{if(!power||(i>0&&power<base*.0001))return null;const amplitude=Math.sqrt(power),relativeDb=20*Math.log10(Math.max(1e-12,amplitude/baseAmplitude));return {frequencyHz:bins[i]*this.sampleRate/n,amplitude,relativeDb,confidence:Math.max(0,Math.min(1,(relativeDb+60)/60))};});
    }
    fft(re,im){const n=re.length;let j=0;for(let i=1;i<n;i++){let bit=n>>1;for(;j&bit;bit>>=1)j^=bit;j^=bit;if(i<j){[re[i],re[j]]=[re[j],re[i]];[im[i],im[j]]=[im[j],im[i]];}}for(let len=2;len<=n;len<<=1){const a=-2*Math.PI/len,cr=Math.cos(a),ci=Math.sin(a);for(let s=0;s<n;s+=len){let wr=1,wi=0;for(let o=0;o<len/2;o++){const e=s+o,k=e+len/2,tr=wr*re[k]-wi*im[k],ti=wr*im[k]+wi*re[k];re[k]=re[e]-tr;im[k]=im[e]-ti;re[e]+=tr;im[e]+=ti;const nr=wr*cr-wi*ci;wi=wr*ci+wi*cr;wr=nr;}}}}
  }
  function strobeMarkerCounts(density=4){const scale=Math.max(2,Math.min(8,density))/4;return [256,128,64,32,16,8,4].map(n=>Math.max(2,Math.round(n*scale)));}
  window.StrobinskiDSP={YinPitchDetector,PitchStabilizer,HarmonicAnalyzer,strobeMarkerCounts};
})();