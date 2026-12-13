(() => {
  const $ = id => document.getElementById(id);
  const noteEl=$('note'), freqEl=$('frequency'), centsEl=$('cents'), statusEl=$('status');
  const a4=$('a4'), tolerance=$('tolerance'), start=$('start');
  let audioContext, analyser, source, stream, active=false, raf=0, lastAnalysis=0, phase=0;
  const buffer=new Float32Array(4096);
  const noteNames=['C','C♯','D','E♭','E','F','F♯','G','A♭','A','B♭','B'];
  function yin(x, sampleRate) {
    const n=2048, minTau=Math.max(2,Math.floor(sampleRate/1000)), maxTau=Math.min(n/2-1,Math.floor(sampleRate/40));
    let mean=0; for(let i=0;i<n;i++) mean+=x[i]; mean/=n;
    let rms=0; for(let i=0;i<n;i++){const v=x[i]-mean;rms+=v*v;}
    rms=Math.sqrt(rms/n); if(rms<0.0005)return null;
    const diff=new Float64Array(maxTau+1), cmnd=new Float64Array(maxTau+1); let running=0;
    for(let tau=1;tau<=maxTau;tau++){let sum=0;for(let i=0;i<n-tau;i++){const d=(x[i]-mean)-(x[i+tau]-mean);sum+=d*d;}diff[tau]=sum;running+=sum;cmnd[tau]=running>0?sum*tau/running:1;}
    let candidate=-1;
    for(let tau=minTau;tau<=maxTau;tau++){if(cmnd[tau]<0.18){while(tau+1<=maxTau&&cmnd[tau+1]<cmnd[tau])tau++;candidate=tau;break;}}
    if(candidate<0){let best=minTau;for(let t=minTau+1;t<=maxTau;t++)if(cmnd[t]<cmnd[best])best=t;if(cmnd[best]>.35)return null;candidate=best;}
    const l=diff[Math.max(minTau,candidate-1)],c=diff[candidate],r=diff[Math.min(maxTau,candidate+1)],den=l-2*c+r;
    const shift=Math.abs(den)>1e-12?Math.max(-1,Math.min(1,.5*(l-r)/den)):0;
    const hz=sampleRate/(candidate+shift);
    return Number.isFinite(hz)&&hz>=40&&hz<=1000?{hz,confidence:1-cmnd[candidate],rms}:null;
  }
  function render() {
    raf=requestAnimationFrame(render);
    const now=performance.now(); if(now-lastAnalysis<65)return; lastAnalysis=now;
    if(!analyser)return;
    analyser.getFloatTimeDomainData(buffer);
    const frame=buffer.subarray(buffer.length-2048);
    const pitch=yin(frame,audioContext.sampleRate);
    if(!pitch||pitch.confidence<.55){statusEl.textContent='Listening… no stable pitch detected';return;}
    const ref=Number(a4.value), midi=69+12*Math.log2(pitch.hz/ref), nearest=Math.round(midi);
    const cents=(midi-nearest)*100, hz=ref*Math.pow(2,(nearest-69)/12);
    const name=noteNames[(nearest%12+12)%12], octave=Math.floor(nearest/12)-1;
    noteEl.textContent=name+octave;freqEl.textContent=pitch.hz.toFixed(2)+' Hz';
    centsEl.textContent=(cents>0?'+':'')+cents.toFixed(1)+' cents';
    $('gauge-value').textContent=(cents>0?'+':'')+cents.toFixed(1)+'¢';
    const marker=Math.max(-50,Math.min(50,cents));$('meter-marker').style.left=(50+marker)+'%';
    const inTune=Math.abs(cents)<=Number(tolerance.value);
    centsEl.style.color=inTune?'#79c99b':'#d6d0c3';
    statusEl.textContent=inTune?'In tune':'Adjust instrument pitch';
    const speed=cents*0.9; phase=(phase+speed*.065)%360;
    document.querySelector('.ring-outer').style.transform='rotate('+phase+'deg)';
    document.querySelector('.ring-middle').style.transform='rotate('+(-phase*1.7)+'deg)';
    document.querySelector('.ring-inner').style.transform='rotate('+(phase*2.4)+'deg)';
  }
  async function stop() {
    active=false;cancelAnimationFrame(raf);
    if(source){try{source.disconnect()}catch{}source=null;}
    if(stream){stream.getTracks().forEach(t=>t.stop());stream=null;}
    if(audioContext){await audioContext.close();audioContext=null;}
    analyser=null;start.textContent='Start microphone';start.disabled=false;
    statusEl.textContent='Microphone stopped.';
  }
  start.addEventListener('click',async()=>{
    if(active){await stop();return;}
    start.disabled=true;statusEl.textContent='Requesting microphone access…';
    try{
      stream=await navigator.mediaDevices.getUserMedia({audio:{echoCancellation:false,noiseSuppression:false,autoGainControl:false},video:false});
      audioContext=new (window.AudioContext||window.webkitAudioContext)();
      await audioContext.resume(); analyser=audioContext.createAnalyser();analyser.fftSize=4096;analyser.smoothingTimeConstant=0;
      source=audioContext.createMediaStreamSource(stream);source.connect(analyser);
      active=true;start.textContent='Stop microphone';statusEl.textContent='Listening…';render();
    }catch(error){statusEl.textContent='Microphone unavailable: '+(error.message||error);if(stream)stream.getTracks().forEach(t=>t.stop());stream=null;}
    finally{start.disabled=false;}
  });
  a4.addEventListener('input',()=>{$('a4-value').textContent=Number(a4.value).toFixed(1)+' Hz';});
  tolerance.addEventListener('input',()=>{$('tolerance-value').textContent=tolerance.value+'¢';});
  if('serviceWorker'in navigator&&location.protocol.startsWith('http'))window.addEventListener('load',()=>navigator.serviceWorker.register('./sw.js').catch(()=>{}));
  if(!navigator.mediaDevices?.getUserMedia){start.disabled=true;statusEl.textContent='Microphone input requires HTTPS and a supported browser.';}
})();
