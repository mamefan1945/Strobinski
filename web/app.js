(() => {
  const $ = id => document.getElementById(id);
  const noteNames=['C','C♯','D','D♯','E','F','F♯','G','G♯','A','A♯','B'];
  const canvas=$('gauge'),ctx=canvas.getContext('2d');
  const historyCanvas=$('history'),historyCtx=historyCanvas.getContext('2d');
  const settingsPanel=$('settings-panel'),settingsToggle=$('settings-toggle');
  let frozen=false,historyValues=[];
  const a4=$('a4'),tolerance=$('tolerance'),start=$('start');
  let audioContext,analyser,source,stream,active=false,raf=0,lastAnalysis=0,lastFrame=0;
  let pitchState=null,phases=Array(7).fill(0),velocities=Array(7).fill(0),lastCents=null;
  const buffer=new Float32Array(4096),counts=[256,128,64,32,16,8,4],TAU=Math.PI*2;
  function yin(x,sampleRate){
    const n=2048,minTau=Math.max(2,Math.floor(sampleRate/1000)),maxTau=Math.min(n/2-1,Math.floor(sampleRate/40));
    let mean=0;for(let i=0;i<n;i++)mean+=x[i];mean/=n;
    let rms=0;for(let i=0;i<n;i++){const v=x[i]-mean;rms+=v*v;}rms=Math.sqrt(rms/n);if(rms<.0005)return null;
    const diff=new Float64Array(maxTau+1),cmnd=new Float64Array(maxTau+1);let running=0;
    for(let tau=1;tau<=maxTau;tau++){let sum=0;for(let i=0;i<n-tau;i++){const d=(x[i]-mean)-(x[i+tau]-mean);sum+=d*d;}diff[tau]=sum;running+=sum;cmnd[tau]=running>0?sum*tau/running:1;}
    let candidate=-1;
    for(let tau=minTau;tau<=maxTau;tau++){if(cmnd[tau]<.18){while(tau+1<=maxTau&&cmnd[tau+1]<cmnd[tau])tau++;candidate=tau;break;}}
    if(candidate<0){let best=minTau;for(let t=minTau+1;t<=maxTau;t++)if(cmnd[t]<cmnd[best])best=t;if(cmnd[best]>.35)return null;candidate=best;}
    const l=diff[Math.max(minTau,candidate-1)],c=diff[candidate],r=diff[Math.min(maxTau,candidate+1)],den=l-2*c+r;
    const shift=Math.abs(den)>1e-12?Math.max(-1,Math.min(1,.5*(l-r)/den)):0;
    const hz=sampleRate/(candidate+shift);
    return Number.isFinite(hz)&&hz>=40&&hz<=1000?{hz,confidence:1-cmnd[candidate],rms}:null;
  }
  function drawHistory(){
    const dpr=Math.min(window.devicePixelRatio||1,2),w=Math.max(1,historyCanvas.clientWidth),h=Math.max(1,historyCanvas.clientHeight);
    if(historyCanvas.width!==Math.round(w*dpr)||historyCanvas.height!==Math.round(h*dpr)){historyCanvas.width=Math.round(w*dpr);historyCanvas.height=Math.round(h*dpr);}
    historyCtx.setTransform(dpr,0,0,dpr,0,0);historyCtx.clearRect(0,0,w,h);
    historyCtx.strokeStyle='#43515e';historyCtx.lineWidth=1;historyCtx.beginPath();historyCtx.moveTo(0,h-5);historyCtx.lineTo(w,h-5);historyCtx.stroke();
    for(let i=1;i<8;i++){const x=w*i/8;historyCtx.strokeStyle='#293541';historyCtx.beginPath();historyCtx.moveTo(x,h-12);historyCtx.lineTo(x,h);historyCtx.stroke();}
    if(historyValues.length>1){historyCtx.strokeStyle='#5be7d0';historyCtx.lineWidth=1.5;historyCtx.beginPath();historyValues.forEach((v,i)=>{const x=i/(historyValues.length-1)*w,y=h/2-Math.max(-50,Math.min(50,v))/50*(h*.38);i?historyCtx.lineTo(x,y):historyCtx.moveTo(x,y);});historyCtx.stroke();}
  }
  function drawGauge(){
    const dpr=Math.min(window.devicePixelRatio||1,2),w=600;
    if(canvas.width!==Math.round(w*dpr)||canvas.height!==Math.round(w*dpr))canvas.width=canvas.height=Math.round(w*dpr);
    ctx.setTransform(dpr,0,0,dpr,0,0);ctx.clearRect(0,0,w,w);
    const cx=300,cy=306,side=600,rim=side*.035,face=side*.465;
    const brass=ctx.createRadialGradient(cx-100,cy-150,20,cx,cy,face+rim*2);
    brass.addColorStop(0,'#f0d18b');brass.addColorStop(.22,'#b8873e');brass.addColorStop(.43,'#604018');brass.addColorStop(.62,'#e1bc70');brass.addColorStop(.82,'#795027');brass.addColorStop(1,'#d5a95d');
    ctx.beginPath();ctx.arc(cx,cy,face+rim*1.9,0,TAU);ctx.fillStyle='#17130e';ctx.fill();
    ctx.beginPath();ctx.arc(cx,cy,face+rim*1.45,0,TAU);ctx.strokeStyle=brass;ctx.lineWidth=rim*1.7;ctx.stroke();
    for(let i=0;i<240;i++){const a=TAU*i/240,ri=face+rim*.60,ro=face+rim*2.30;ctx.beginPath();ctx.moveTo(cx+Math.cos(a)*ri,cy+Math.sin(a)*ri);ctx.lineTo(cx+Math.cos(a)*ro,cy+Math.sin(a)*ro);ctx.strokeStyle=i%3===0?'rgba(255,229,163,.23)':'rgba(96,64,24,.16)';ctx.lineWidth=side*.0011;ctx.stroke();}
    [[face+rim*1.45,'#4a3018',rim*.12],[face+rim*.55,'#e8c77c',rim*.22],[face,'#6c4a24',rim*.32]].forEach(([r,c,l])=>{ctx.beginPath();ctx.arc(cx,cy,r,0,TAU);ctx.strokeStyle=c;ctx.lineWidth=l;ctx.stroke();});
    ctx.beginPath();ctx.arc(cx,cy,face-rim*.15,0,TAU);ctx.fillStyle='#263746';ctx.fill();
    const extent=face*.86,band=extent/7;
    ctx.save();ctx.beginPath();ctx.rect(cx-face,cy-face*1.01,face*2,face*1.01);ctx.clip();
    for(let ring=0;ring<6;ring++){
      const radius=extent-(ring+.5)*band,phase=phases[ring]*TAU,step=TAU/counts[ring];
      for(let j=0;j<counts[ring];j++){ctx.beginPath();ctx.arc(cx,cy,radius,-Math.PI/2+j*step+phase,-Math.PI/2+(j+1)*step+phase);ctx.strokeStyle=j%2===0?'#f5f7fa':'#050608';ctx.globalAlpha=pitchState?.confidence>=.55?1:.78;ctx.lineWidth=band;ctx.lineCap='butt';ctx.stroke();}
    }
    const step=TAU/4,phase=phases[6]*TAU;
    for(let j=0;j<4;j++){ctx.beginPath();ctx.moveTo(cx,cy);ctx.arc(cx,cy,band,-Math.PI/2+j*step+phase,-Math.PI/2+(j+1)*step+phase);ctx.closePath();ctx.fillStyle=j%2===0?'#f5f7fa':'#050608';ctx.globalAlpha=pitchState?.confidence>=.55?1:.78;ctx.fill();}
    ctx.restore();ctx.globalAlpha=1;
    const tickOuter=face*.97;
    for(let i=0;i<=40;i++){const a=Math.PI+Math.PI*i/40,major=i%4===0,inner=tickOuter-(major?side*.045:side*.022);ctx.beginPath();ctx.moveTo(cx+Math.cos(a)*inner,cy+Math.sin(a)*inner);ctx.lineTo(cx+Math.cos(a)*tickOuter,cy+Math.sin(a)*tickOuter);ctx.strokeStyle='#9aa6b2';ctx.lineWidth=major?side*.0045:side*.0022;ctx.stroke();}
    ctx.beginPath();ctx.moveTo(cx,cy-face*.99);ctx.lineTo(cx,cy+face*.12);ctx.strokeStyle='#e9e5d9';ctx.lineWidth=side*.006;ctx.stroke();
    const my=cy+side*.025,left=cx-face*.91,right=cx+face*.91,mw=right-left,mh=side*.018;
    ctx.beginPath();ctx.roundRect(left,my-mh/2,mw,mh,mh/2);ctx.fillStyle='#35414d';ctx.fill();
    const green=mw*(Number(tolerance.value)/50);
    ctx.beginPath();ctx.roundRect(cx-green,my-mh/2,green*2,mh,mh/2);ctx.fillStyle='#1f9d63';ctx.fill();
    if(lastCents!==null){const mx=cx+Math.max(-1,Math.min(1,lastCents/50))*mw/2;ctx.beginPath();ctx.moveTo(mx,my-side*.035);ctx.lineTo(mx,my+side*.035);ctx.strokeStyle='#fff';ctx.lineWidth=side*.008;ctx.stroke();ctx.beginPath();ctx.arc(mx,my,side*.009,0,TAU);ctx.fillStyle='#fff';ctx.fill();}
    else{ctx.beginPath();ctx.moveTo(cx,my-side*.025);ctx.lineTo(cx,my+side*.025);ctx.strokeStyle='#cbd2d8';ctx.lineWidth=side*.004;ctx.stroke();}
    ctx.textAlign='center';ctx.fillStyle='#e2e7eb';ctx.font='500 25px sans-serif';
    ['−50','−25','0','+25','+50'].forEach((v,i)=>ctx.fillText(v,cx-face*.78+face*1.56*i/4,cy+side*.12));
    ctx.font='500 31px sans-serif';ctx.fillText('FLAT',cx-face*.70,cy+side*.17);ctx.fillText('SHARP',cx+face*.70,cy+side*.17);
    const detected=pitchState?.confidence>=.55?pitchState:null;
    ctx.fillStyle='#e2e7eb';ctx.font='300 84px sans-serif';ctx.fillText(detected?detected.display:'—',cx,cy+side*.285);
    ctx.fillStyle='#c5d0dc';ctx.font='24px monospace';ctx.fillText(detected?detected.hz.toFixed(2)+' Hz':'— Hz',cx,cy+side*.335);
    ctx.fillStyle=lastCents===null?'#9aa6b2':Math.abs(lastCents)<=Number(tolerance.value)?'#45dc9e':'#ffbe5a';
    ctx.font='500 26px sans-serif';ctx.fillText(lastCents===null?'—¢':(lastCents>0?'+':'')+lastCents.toFixed(1)+'¢',cx,cy+side*.385);
    ctx.fillStyle='#e2e7eb';ctx.font='20px sans-serif';ctx.fillText(!active?'WAITING FOR SIGNAL':'LIVE STROBE TUNER',cx,cy+side*.43);
  }
  function render(now){
    raf=requestAnimationFrame(render);
    const dt=lastFrame?Math.min((now-lastFrame)/1000,.05):0;lastFrame=now;
    if(dt>0&&!frozen){
      if(pitchState&&pitchState.confidence>=.55){
        // Match Android normal mode: all seven density zones share one phase
        // and one frequency-error velocity, anchored to the outer phase.
        const raw=pitchState.hz-pitchState.targetHz;
        const smoothed=velocities[0]+(raw-velocities[0])*.75;
        const phase=((phases[0]+smoothed*dt)%2+2)%2;
        velocities=Array(7).fill(smoothed);
        phases=Array(7).fill(phase);
      }else{
        // Android normal mode idles all zones together; asynchronous motion
        // is reserved for harmonic mode, which this browser UI does not expose.
        const phase=((phases[0]+48*dt)%2+2)%2;
        phases=Array(7).fill(phase);
        velocities=Array(7).fill(0);
      }
    }
    if(active&&analyser&&!frozen&&now-lastAnalysis>=65){
      lastAnalysis=now;analyser.getFloatTimeDomainData(buffer);
      const pitch=yin(buffer.subarray(buffer.length-2048),audioContext.sampleRate);
      if(pitch&&pitch.confidence>=.55){
        const midi=69+12*Math.log2(pitch.hz/Number(a4.value)),nearest=Math.round(midi);
        const hz=Number(a4.value)*Math.pow(2,(nearest-69)/12),cents=1200*Math.log2(pitch.hz/hz);
        pitchState={...pitch,display:noteNames[(nearest%12+12)%12]+(Math.floor(nearest/12)-1),targetHz:hz};lastCents=cents;historyValues.push(cents);if(historyValues.length>80)historyValues.shift();
        $('status').textContent=Math.abs(cents)<=Number(tolerance.value)?'In tune':'Adjust instrument pitch';
      }else{pitchState=null;lastCents=null;$('status').textContent='Listening… no stable pitch detected';}
    }
    drawGauge();drawHistory();
  }
  async function stop(){
    active=false;cancelAnimationFrame(raf);
    if(source){try{source.disconnect()}catch{}source=null;}
    if(stream){stream.getTracks().forEach(t=>t.stop());stream=null;}
    if(audioContext){await audioContext.close();audioContext=null;}
    analyser=null;pitchState=null;lastCents=null;start.textContent='TAP TO LISTEN';start.disabled=false;$('listen-state').textContent='MICROPHONE OFF';$('status').textContent='Microphone stopped.';
    lastFrame=0;
  }
  start.addEventListener('click',async()=>{
    if(active){await stop();return;}
    start.disabled=true;$('status').textContent='Requesting microphone access…';
    try{
      stream=await navigator.mediaDevices.getUserMedia({audio:{echoCancellation:false,noiseSuppression:false,autoGainControl:false},video:false});
      audioContext=new(window.AudioContext||window.webkitAudioContext)();await audioContext.resume();
      analyser=audioContext.createAnalyser();analyser.fftSize=4096;analyser.smoothingTimeConstant=0;
      source=audioContext.createMediaStreamSource(stream);source.connect(analyser);
      active=true;start.textContent='LISTENING';$('listen-state').textContent='LISTENING';$('status').textContent='Listening…';lastAnalysis=0;lastFrame=0;
    }catch(error){$('status').textContent='Microphone unavailable: '+(error.message||error);if(stream)stream.getTracks().forEach(t=>t.stop());stream=null;}
    finally{start.disabled=false;}
  });
  a4.addEventListener('input',()=>{$('a4-value').textContent=Number(a4.value).toFixed(1)+' Hz';$('a4-header').textContent='A4  '+Math.round(Number(a4.value))+' Hz';});
  tolerance.addEventListener('input',()=>{$('tolerance-value').textContent=tolerance.value+'¢';drawGauge();});
  window.addEventListener('resize',()=>{drawGauge();drawHistory();});
  settingsToggle.addEventListener('click',()=>{settingsPanel.hidden=!settingsPanel.hidden;});
  $('settings-close').addEventListener('click',()=>{settingsPanel.hidden=true;});
  $('freeze').addEventListener('click',()=>{frozen=!frozen;$('freeze').textContent=frozen?'UNFREEZE':'FREEZE';$('freeze').classList.toggle('amber',frozen);});
  $('harmonic').addEventListener('click',()=>{const b=$('harmonic'),on=b.dataset.mode!=='harmonic';b.dataset.mode=on?'harmonic':'normal';b.innerHTML='<i></i>'+(on?'HARMONIC':'NORMAL');});
  $('tone').addEventListener('click',()=>{$('status').textContent='Tone generator is not yet available in the browser version.';});
  $('instrument').addEventListener('change',e=>{const names={bulgarian_kaval:'Play a charted D-kaval note',armenian_duduk:'Play a note in the selected duduk key',guitar:'Play a single open string',turkish_ney:'Play the selected ney reference note',turkish_oud:'Play a single open course',violin:'Play an open string',viola:'Play an open string',cello:'Play an open string',bass_guitar:'Play an open string',banjo:'Play an open string',mandolin:'Play an open string',flute:'Play the selected reference note',piano:'Play a single piano note'};$('instrument-guidance').textContent=names[e.target.value]||'Play a note';});
  if('serviceWorker'in navigator&&location.protocol.startsWith('http'))window.addEventListener('load',()=>navigator.serviceWorker.register('./sw.js').catch(()=>{}));
  if(!navigator.mediaDevices?.getUserMedia){start.disabled=true;$('status').textContent='Microphone input requires HTTPS and a supported browser.';}
  drawGauge();drawHistory();render(performance.now());
})();