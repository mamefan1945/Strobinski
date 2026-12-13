(() => {
  const $ = id => document.getElementById(id);
  const noteNames=['C','C♯','D','D♯','E','F','F♯','G','G♯','A','A♯','B'];
  const catalog=window.StrobinskiCatalog,dsp=window.StrobinskiDSP,fingerings=window.StrobinskiFingerings;
  const instrumentSelect=$('instrument'),presetSelect=$('preset'),temperament=$('temperament');
  let selectedInstrument=catalog.instrument(localStorage.getItem('instrument')||'bulgarian_kaval');
  let selectedPresetId=localStorage.getItem('preset')||selectedInstrument.presets[0].id,lockedStringIndex=null,automatic=true;
  const settingsIds=['a4','tolerance','sensitivity','density','damping'];
  settingsIds.forEach(id=>{const v=localStorage.getItem(id);if(v!==null&&$(id))$(id).value=v;});
  if(temperament)temperament.value=localStorage.getItem('temperament')||'equal';
  const canvas=$('gauge'),ctx=canvas.getContext('2d');
  const historyCanvas=$('history'),historyCtx=historyCanvas.getContext('2d');
  const settingsPanel=$('settings-panel'),settingsToggle=$('settings-toggle');
  let frozen=false,harmonicMode=localStorage.getItem('harmonic_mode')==='true',historyValues=[],harmonicFrequencies=Array(7).fill(null),wakeLock=null;
  const a4=$('a4'),tolerance=$('tolerance'),start=$('start');
  let audioContext,analyser,source,stream,active=false,raf=0,lastAnalysis=0,lastFrame=0;
  let pitchState=null,phases=Array(7).fill(0),velocities=Array(7).fill(0),lastCents=null;
  const buffer=new Float32Array(8192),counts=[256,128,64,32,16,8,4],TAU=Math.PI*2;
  let detector=new dsp.YinPitchDetector(12000,selectedInstrument.minFundamentalHz,selectedInstrument.maxFundamentalHz);
  const stabilizer=new dsp.PitchStabilizer();let harmonicAnalyzer=new dsp.HarmonicAnalyzer(48000,selectedInstrument.harmonicCeilingHz);
  let toneContext=null,toneOscillators=[],tonePlaying=false;
  function legacyYin(x,sampleRate){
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
    if(historyValues.length>1){const low=Math.min(...historyValues),high=Math.max(...historyValues),span=Math.max(high-low,.01);historyCtx.strokeStyle='#5be7d0';historyCtx.lineWidth=1.5;historyCtx.beginPath();historyValues.forEach((v,i)=>{const x=i/(historyValues.length-1)*w,y=h*(1-(v-low)/span);i?historyCtx.lineTo(x,y):historyCtx.moveTo(x,y);});historyCtx.stroke();}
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
    const density=Number($('density').value),ringCounts=counts.map((n,i)=>Math.max(2,Math.round(n*density/4)));
    for(let ring=0;ring<6;ring++){
      const radius=extent-(ring+.5)*band,phase=phases[harmonicMode?6-ring:ring]*TAU,step=TAU/ringCounts[ring];
      for(let j=0;j<ringCounts[ring];j++){ctx.beginPath();ctx.arc(cx,cy,radius,-Math.PI/2+j*step+phase,-Math.PI/2+(j+1)*step+phase);ctx.strokeStyle=j%2===0?'#f5f7fa':'#050608';ctx.globalAlpha=pitchState?.confidence>=.55?1:.78;ctx.lineWidth=band;ctx.lineCap='butt';ctx.stroke();}
    }
    const centerCount=ringCounts[6],step=TAU/centerCount,phase=phases[harmonicMode?0:6]*TAU;
    for(let j=0;j<centerCount;j++){ctx.beginPath();ctx.moveTo(cx,cy);ctx.arc(cx,cy,band,-Math.PI/2+j*step+phase,-Math.PI/2+(j+1)*step+phase);ctx.closePath();ctx.fillStyle=j%2===0?'#f5f7fa':'#050608';ctx.globalAlpha=pitchState?.confidence>=.55?1:.78;ctx.fill();}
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
    if(dt>0&&!frozen&&active){
      if(harmonicMode&&pitchState&&pitchState.confidence>=.55){
        phases=phases.map((phase,i)=>{const hz=harmonicFrequencies[i],target=pitchState.targetHz*(i+1);if(!hz){velocities[i]=0;return phase;}const raw=hz-target;velocities[i]+=(raw-velocities[i])*(1-Number($('damping').value)/100);return ((phase+velocities[i]*dt)%2+2)%2;});
      }else if(harmonicMode){
        const idle=[48,-62,81,-55,72,-88,61];phases=phases.map((phase,i)=>((phase+idle[i]*dt)%2+2)%2);velocities=Array(7).fill(0);
      }else if(pitchState&&pitchState.confidence>=.55){
        const raw=pitchState.hz-pitchState.targetHz, damping=Number($('damping').value)/100;
        const smoothed=velocities[0]+(raw-velocities[0])*(1-damping);
        const phase=((phases[0]+smoothed*dt)%2+2)%2;velocities=Array(7).fill(smoothed);phases=Array(7).fill(phase);
      }else{const phase=((phases[0]+48*dt)%2+2)%2;phases=Array(7).fill(phase);velocities=Array(7).fill(0);}
    }
    if(active&&analyser&&!frozen&&now-lastAnalysis>=21){
      lastAnalysis=now;analyser.getFloatTimeDomainData(buffer);
      const decimated=new Float32Array(2048);for(let i=0;i<2048;i++){const k=i*4;decimated[i]=(buffer[k]+buffer[k+1]+buffer[k+2]+buffer[k+3])*.25;}
      detector.setFrequencyRange(selectedInstrument.minFundamentalHz,selectedInstrument.maxFundamentalHz);
      detector.setThreshold(.10+(Number($('sensitivity').value)/100)*.14);
      const candidate=detector.estimate(decimated),stable=stabilizer.update(candidate,now);
      harmonicFrequencies=harmonicAnalyzer.estimate(buffer,stable?.frequencyHz||0);
      if(stable){
        const hz=stable.frequencyHz,midi=69+12*Math.log2(hz/Number(a4.value)),nearest=Math.round(midi);
        const targetInfo=getTarget(hz,nearest),targetHz=targetInfo.frequency,cents=1200*Math.log2(hz/targetHz);
        pitchState={...stable,hz,display:catalog.noteName(nearest),targetHz,targetNote:targetInfo.note};lastCents=cents;historyValues.push(hz);if(historyValues.length>80)historyValues.shift();
        updateStringGuidance(targetInfo,cents,hz,pitchState.display);
        $('status').textContent='CONFIDENCE '+Math.round(stable.confidence*100)+'% · '+(Math.abs(cents)<=Number(tolerance.value)?'IN TUNE':'ADJUST PITCH');
      }else{pitchState=null;lastCents=null;harmonicFrequencies=Array(7).fill(null);$('status').textContent=active?'NO LOCK':'WAITING FOR SIGNAL';updateStringGuidance(null,null,null,null);}
    }
    drawGauge();drawHistory();
  }
  function getTarget(frequency,nearestMidi){
    const notes=selectedPreset.strings.map((note,index)=>({note,index,midi:catalog.parseNote(note)})).filter(x=>x.midi!==null);
    if(lockedStringIndex!==null&&notes[lockedStringIndex]){const n=notes[lockedStringIndex];return {note:n.note,index:n.index,frequency:catalog.targetFrequency(Number(a4.value),n.midi,temperament.value)};}
    if(notes.length){const best=notes.map(n=>({...n,frequency:catalog.targetFrequency(Number(a4.value),n.midi,temperament.value)})).sort((a,b)=>Math.abs(1200*Math.log2(frequency/a.frequency))-Math.abs(1200*Math.log2(frequency/b.frequency)))[0];if(Math.abs(1200*Math.log2(frequency/best.frequency))<=150)return best;}
    return {note:catalog.noteName(nearestMidi),index:null,frequency:catalog.targetFrequency(Number(a4.value),nearestMidi,temperament.value)};
  }
  let selectedPreset=catalog.preset(selectedInstrument,selectedPresetId);
  function populateSelectors(){
    instrumentSelect.innerHTML='';catalog.instruments.forEach(x=>{const o=document.createElement('option');o.value=x.id;o.textContent=x.name;instrumentSelect.append(o);});instrumentSelect.value=selectedInstrument.id;
    selectedPreset=catalog.preset(selectedInstrument,selectedPresetId);presetSelect.innerHTML='';selectedInstrument.presets.forEach(x=>{const o=document.createElement('option');o.value=x.id;o.textContent=x.name;presetSelect.append(o);});presetSelect.value=selectedPreset.id;
    $('instrument-guidance').textContent=selectedInstrument.guidanceLabel+' · '+selectedPreset.strings.join(' / ');
    $('instrument-name').textContent=selectedInstrument.name.toUpperCase();$('instrument-panel').classList.toggle('duduk',selectedInstrument.id==='armenian_duduk');renderInstrumentVisual(null,null);
    localStorage.setItem('instrument',selectedInstrument.id);localStorage.setItem('preset',selectedPreset.id);
    detector.setFrequencyRange(selectedInstrument.minFundamentalHz,selectedInstrument.maxFundamentalHz);harmonicAnalyzer.maxHz=selectedInstrument.harmonicCeilingHz;
    drawGauge();
  }
  function updateStringGuidance(target,cents,hz,detectedNote){
    const status=!target?'WAITING FOR SIGNAL':cents===null?'WAITING':(cents>0?'+':'')+cents.toFixed(1)+'¢ · '+hz.toFixed(2)+' Hz';
    $('instrument-guidance').textContent=selectedInstrument.guidanceLabel+' · '+selectedPreset.strings.join(' / ');
    $('instrument-visual').dataset.note=detectedNote||'';$('instrument-visual').dataset.status=status;
    $('instrument-name').textContent=selectedInstrument.name.toUpperCase();
    $('instrument-panel').classList.toggle('duduk',selectedInstrument.id==='armenian_duduk');
    renderInstrumentVisual(target,detectedNote);
  }
  function renderInstrumentVisual(target,detectedNote){
    const host=$('instrument-visual'),id=selectedInstrument.id,note=detectedNote||null,midi=note?catalog.parseNote(note):null;
    const active=target?.index??null;
    const wrap=(label,svg,height=90)=>'<div class="visual-title">'+label+' <span>'+(note||'LISTENING')+'</span></div><svg class="instrument-svg" viewBox="0 0 500 '+height+'" role="img" aria-label="'+label+'">'+svg+'</svg>';
    if(id==='bulgarian_kaval'&&selectedPreset.id==='d'){
      const matches=note?fingerings.find(note):[];
      const renderPattern=(entry,index)=>{const y=matches.length>1?28+index*40:54,holes=entry.holes.split(''),dots=holes.slice(0,7).map((state,i)=>{const cx=125+i*42,cy=y;let shape='<circle cx="'+cx+'" cy="'+cy+'" r="8" fill="'+(state==='O'?'#fff':'#080808')+'" stroke="#8796a6" stroke-width="2"/>';if(state==='H')shape='<circle cx="'+cx+'" cy="'+cy+'" r="8" fill="#fff" stroke="#8796a6" stroke-width="2"/><path d="M '+cx+' '+(cy-8)+' A 8 8 0 0 1 '+cx+' '+(cy+8)+' Z" fill="#080808"/>';if(state==='S')shape='<circle cx="'+cx+'" cy="'+cy+'" r="8" fill="#080808" stroke="#fff" stroke-width="1.5"/><path d="M '+(cx-7)+' '+(cy+5)+' l 12 -12 M '+(cx-7)+' '+(cy-1)+' l 6 -6 M '+(cx-1)+' '+(cy+7)+' l 6 -6" stroke="#fff" stroke-width="1.3"/>';return shape;}).join('');const t=holes[7],thumb='<circle cx="91" cy="'+(y-20)+'" r="8" fill="'+(t==='O'?'#fff':'#080808')+'" stroke="#8796a6" stroke-width="2"/>'+(t==='H'?'<path d="M 91 '+(y-28)+' A 8 8 0 0 1 91 '+(y-12)+' Z" fill="#080808"/>':'');return (matches.length>1?'<text x="250" y="'+(y-14)+'" fill="#5be7d0" text-anchor="middle" font-size="10">'+entry.register+'</text>':'')+thumb+dots;};
      host.innerHTML=wrap('BULGARIAN KAVAL · D',matches.length?matches.map(renderPattern).join(''):'<text x="250" y="58" fill="#8493a5" text-anchor="middle" font-size="14">Play a charted D-kaval note</text>',matches.length>1?112:90);
      return;
    }
    if(id==='armenian_duduk'){
      const root=catalog.parseNote(selectedPreset.strings[0])??57,intervals=[-4,-2,0,2,4,5,7,9,11,12],fi=midi===null?-1:intervals.indexOf(midi-root),closed=fi<0?-1:fi<=4?8-fi:fi<=7?8-fi:0,thumb=fi>=0&&fi<=7;
      let holes='';for(let i=0;i<8;i++){const y=36+i*10,covered=closed>=0&&i<closed;holes+='<circle cx="250" cy="'+y+'" r="4" fill="'+(covered?'#080808':'#fff')+'" stroke="#b99a73" stroke-width="1.5"/>';}
      host.innerHTML=wrap('DUDUK · NOTE REFERENCE','<path d="M 238 5 H 262 L 254 27 H 246 Z" fill="#6d5540"/><rect x="244" y="27" width="12" height="82" fill="#9a7954" stroke="#6d5540"/>'+holes+'<circle cx="272" cy="36" r="3.5" fill="'+(thumb?'#080808':'#fff')+'" stroke="#b99a73"/><text x="282" y="39" fill="#b99a73" font-size="8">THUMB</text>',120);return;
    }
    if(id==='piano'){
      const white=[0,2,4,5,7,9,11];let svg='',kw=500/14;
      for(let i=0;i<14;i++){const m=48+Math.floor(i/7)*12+white[i%7];svg+='<rect x="'+(i*kw)+'" y="5" width="'+(kw-1)+'" height="76" fill="'+(midi===m?'#5be7d0':'#e5e9ed')+'" stroke="#202a35"/>';}
      [1,3,6,8,10].forEach((n,ix)=>{for(let oct=0;oct<2;oct++){const m=48+oct*12+n,x=(oct*7+[0,1,3,4,5][ix]+1)*kw-kw*.28;svg+='<rect x="'+x+'" y="5" width="'+(kw*.56)+'" height="44" rx="2" fill="'+(midi===m?'#5be7d0':'#080b10')+'"/>';}});host.innerHTML=wrap('PIANO · DETECTED KEY',svg);return;
    }
    if(id==='turkish_oud'){
      const mapping=[[10,-1,0],[11,1,0],[9,-1,1],[8,1,1],[6,-1,2],[7,1,2],[5,-1,3],[2,1,3],[4,-1,4],[1,1,4],[3,-1,5]],courses=[[11],[9,10],[7,8],[5,6],[3,4],[1,2]],pegs=active===null?[]:courses[active]||[];
      let svg='<rect x="240" y="3" width="20" height="104" rx="8" fill="#5b4636"/>';mapping.forEach(([num,side,row])=>{const y=12+row*17,x=250+side*45,on=pegs.includes(num);svg+='<path d="M '+(250+side*10)+' '+y+' L '+x+' '+y+'" stroke="#8796a6" stroke-width="2"/><circle cx="'+x+'" cy="'+y+'" r="6" fill="'+(on?'#5be7d0':'#b5a18a')+'"/><circle cx="'+x+'" cy="'+y+'" r="2" fill="#202a35"/><text x="'+(x+side*12)+'" y="'+(y+3)+'" fill="#fff" font-size="9" text-anchor="middle">'+num+'</text>';});host.innerHTML=wrap(active===null?'OUD · 11-PEG LAYOUT':'OUD · COURSE '+(6-active)+' · PEGS '+pegs.join(' & '),svg,120);return;
    }
    if(id==='flute'||id==='turkish_ney'){
      let svg='<rect x="235" y="5" width="30" height="100" rx="14" fill="#9a7954"/>';for(let i=0;i<6;i++)svg+='<circle cx="250" cy="'+(16+i*17)+'" r="5" fill="'+(midi!==null&&i===((midi%6+6)%6)?'#5be7d0':'#26313b')+'"/>';host.innerHTML=wrap((id==='flute'?'FLUTE':'NEY')+' · NOTE REFERENCE',svg);return;
    }
    const fretted=['guitar','bass_guitar','mandolin','banjo'].includes(id),strings=selectedPreset.strings.map((n,i)=>({n,i,m:catalog.parseNote(n)})).sort((a,b)=>b.m-a.m),left=fretted?65:35,right=475,top=18,bottom=82,count=strings.length,spacing=(bottom-top)/Math.max(1,count-1);
    let svg='';if(fretted){svg+='<rect x="'+(left-14)+'" y="9" width="24" height="82" rx="5" fill="#76583d"/><rect x="'+left+'" y="14" width="'+(right-left)+'" height="72" fill="#5b4636"/>';for(let f=0;f<=5;f++){const xx=left+(right-left)*(f/6);svg+='<path d="M '+xx+' 14 V 86" stroke="#8796a6" stroke-width="'+(f===0?3:1.5)+'"/>';}}
    strings.forEach((st,i)=>{const y= count===1?50:top+i*spacing,on=active===st.i;svg+='<path d="M '+left+' '+y+' H '+right+'" stroke="'+(on?'#5be7d0':'#d5dce3')+'" stroke-width="'+(on?3:1.3)+'"/><text x="8" y="'+(y+3)+'" fill="'+(on?'#5be7d0':'#8493a5')+'" font-size="10">'+st.n+'</text>';if(fretted&&midi!==null){const fret=midi-st.m;if(fret>=0&&fret<=5){const xx=fret===0?left:left+(right-left)*((fret-.5)/6);svg+='<circle cx="'+xx+'" cy="'+y+'" r="5" fill="#5be7d0"/>';}}});
    if(!fretted)svg+='<rect x="'+left+'" y="10" width="'+(right-left)+'" height="80" rx="10" fill="none" stroke="#8796a6"/>';
    host.innerHTML=wrap(selectedInstrument.name.toUpperCase()+(fretted?' · NECK / FIRST FIVE FRETS':' · STRINGS'),svg);
  }
  async function stop(){
    active=false;
    if(wakeLock){try{await wakeLock.release();}catch{}wakeLock=null;}
    if(source){try{source.disconnect()}catch{}source=null;}
    if(stream){stream.getTracks().forEach(t=>t.stop());stream=null;}
    if(audioContext){await audioContext.close();audioContext=null;}
    analyser=null;pitchState=null;lastCents=null;start.textContent='TAP TO LISTEN';start.disabled=false;$('status').textContent='Microphone stopped.';
    lastFrame=0;
  }
  start.addEventListener('click',async()=>{
    if(active){await stop();return;}
    start.disabled=true;$('status').textContent='Requesting microphone access…';
    try{
      const deviceId=$('input-device').value;stream=await navigator.mediaDevices.getUserMedia({audio:{...(deviceId?{deviceId:{exact:deviceId}}:{}),echoCancellation:false,noiseSuppression:false,autoGainControl:false},video:false});
      try{audioContext=new(window.AudioContext||window.webkitAudioContext)({sampleRate:48000});}catch{audioContext=new(window.AudioContext||window.webkitAudioContext)();}await audioContext.resume();
      detector=new dsp.YinPitchDetector(audioContext.sampleRate/4,selectedInstrument.minFundamentalHz,selectedInstrument.maxFundamentalHz);harmonicAnalyzer=new dsp.HarmonicAnalyzer(audioContext.sampleRate,selectedInstrument.harmonicCeilingHz);
      analyser=audioContext.createAnalyser();analyser.fftSize=8192;analyser.smoothingTimeConstant=0;
      source=audioContext.createMediaStreamSource(stream);source.connect(analyser);
      active=true;start.textContent='LISTENING · TAP TO STOP';$('status').textContent='Listening…';lastAnalysis=0;lastFrame=0;
      try{wakeLock=await navigator.wakeLock?.request('screen');}catch{wakeLock=null;}
      const devices=await navigator.mediaDevices.enumerateDevices(),select=$('input-device'),chosen=select.value;select.innerHTML='<option value="">System default</option>';devices.filter(d=>d.kind==='audioinput').forEach(d=>{const o=document.createElement('option');o.value=d.deviceId;o.textContent=d.label||'Microphone';select.append(o);});select.value=chosen;
    }catch(error){$('status').textContent='Microphone unavailable: '+(error.message||error);if(stream)stream.getTracks().forEach(t=>t.stop());stream=null;}
    finally{start.disabled=false;}
  });
  a4.addEventListener('input',()=>{$('a4-value').textContent=Number(a4.value).toFixed(1)+' Hz';$('a4-header').textContent='A4  '+Math.round(Number(a4.value))+' Hz';localStorage.setItem('a4',a4.value);});
  tolerance.addEventListener('input',()=>{$('tolerance-value').textContent=tolerance.value+'¢';localStorage.setItem('tolerance',tolerance.value);drawGauge();});
  window.addEventListener('resize',()=>{drawGauge();drawHistory();});
  settingsToggle.addEventListener('click',()=>{settingsPanel.hidden=!settingsPanel.hidden;});
  $('settings-tone').addEventListener('click',()=>{$('settings-panel').hidden=true;$('tone-panel').hidden=false;stop();});
  document.querySelectorAll('[data-a4]').forEach(b=>b.addEventListener('click',()=>{a4.value=Math.max(400,Math.min(480,Number(a4.value)+Number(b.dataset.a4)));a4.dispatchEvent(new Event('input'));}));
  $('settings-close').addEventListener('click',()=>{settingsPanel.hidden=true;});
  $('freeze').addEventListener('click',()=>{frozen=!frozen;$('freeze').textContent=frozen?'UNFREEZE':'FREEZE';$('freeze').classList.toggle('amber',frozen);});
  $('harmonic').addEventListener('click',()=>{harmonicMode=!harmonicMode;localStorage.setItem('harmonic_mode',String(harmonicMode));const b=$('harmonic');b.dataset.mode=harmonicMode?'harmonic':'normal';b.innerHTML='<i></i>'+(harmonicMode?'HARMONIC':'NORMAL');});
  $('tone').addEventListener('click',()=>{stop();$('tone-panel').hidden=false;});
  $('tone-close').addEventListener('click',async()=>{if(tonePlaying){$('tone-play').click();} $('tone-panel').hidden=true;if(!active)start.click();});
  function toneFrequency(){return 20*Math.pow(600,Number($('tone-frequency').value));}
  function setToneFrequency(value){const f=Math.max(20,Math.min(12000,Number(value)||440));$('tone-frequency').value=Math.log(f/20)/Math.log(600);$('tone-frequency-text').value=f.toFixed(3);$('tone-frequency-value').textContent=f.toFixed(3)+' Hz';const midi=Math.round(69+12*Math.log2(f/Number(a4.value)));$('tone-note').textContent=catalog.noteName(midi)+' · '+f.toFixed(3)+' Hz';toneOscillators.forEach(o=>{if(o.frequency)o.frequency.setTargetAtTime(f,toneContext.currentTime,.015);});refreshToneWave();}
  $('tone-frequency').addEventListener('input',()=>setToneFrequency(toneFrequency()));
  $('tone-frequency-text').addEventListener('change',e=>setToneFrequency(e.target.value));
  function buildToneWave(context){const f=toneFrequency(),count=Math.min(Number($('tone-harmonics').value),Math.max(1,Math.floor(context.sampleRate*.48/f)));const real=new Float32Array(count+1),imag=new Float32Array(count+1),shape=$('tone-waveform').value;for(let n=1;n<=count;n++){const weight=shape==='sine'?(n===1?1:0):shape==='square'?(n%2?1/n:0):shape==='triangle'?(n%2?(Math.floor(n/2)%2===0?1:-1)/(n*n):0):((n%2)?1:-1)/n;imag[n]=weight;}return context.createPeriodicWave(real,imag,{disableNormalization:false});}
  function refreshToneWave(){if(toneContext&&toneOscillators[0])toneOscillators[0].setPeriodicWave(buildToneWave(toneContext));}
  $('tone-waveform').addEventListener('change',refreshToneWave);
  $('tone-harmonics').addEventListener('input',e=>{$('tone-harmonics-value').textContent=e.target.value;refreshToneWave();});
  $('tone-volume').addEventListener('input',e=>{$('tone-volume-value').textContent=e.target.value+'%';if(toneContext?.toneGain)toneContext.toneGain.gain.setTargetAtTime(Number(e.target.value)/100,toneContext.currentTime,.02);});
  document.querySelectorAll('[data-tone]').forEach(b=>b.addEventListener('click',()=>setToneFrequency(b.dataset.tone)));
  document.querySelectorAll('[data-tone-step]').forEach(b=>b.addEventListener('click',()=>setToneFrequency(toneFrequency()+Number(b.dataset.toneStep))));
  $('tone-play').addEventListener('click',async()=>{if(tonePlaying){toneOscillators.forEach(o=>{try{o.stop();}catch{}});toneOscillators=[];tonePlaying=false;$('tone-play').textContent='PLAY TONE';if(toneContext){await toneContext.close();toneContext=null;}return;}toneContext=new(window.AudioContext||window.webkitAudioContext)();await toneContext.resume();const gain=toneContext.createGain();gain.gain.value=Number($('tone-volume').value)/100;gain.connect(toneContext.destination);toneContext.toneGain=gain;const osc=toneContext.createOscillator();osc.frequency.value=toneFrequency();osc.setPeriodicWave(buildToneWave(toneContext));osc.connect(gain);osc.start();toneOscillators=[osc];tonePlaying=true;$('tone-play').textContent='STOP TONE';});
  $('tone-self-test').addEventListener('click',()=>{const d=new dsp.YinPitchDetector(12000,20,5000),tests=[55,82.4069,110,220,440,880,1760];let failures=[],maxError=0;for(const hz of tests){const x=Float32Array.from({length:4096},(_,i)=>.75*Math.sin(2*Math.PI*hz*i/12000));const p=d.estimate(x);if(!p||!p.isUsable){failures.push(hz+'Hz:no lock');continue;}const cents=Math.abs(1200*Math.log2(p.frequencyHz/hz));maxError=Math.max(maxError,cents);if(cents>3)failures.push(hz+'Hz:'+cents.toFixed(1)+'¢');}const base=110,rich=Float32Array.from({length:4096},(_,i)=>{const p=2*Math.PI*base*i/12000;return .18*Math.sin(p)+.65*Math.sin(2*p)+.3*Math.sin(3*p);}),rp=d.estimate(rich);if(!rp||Math.abs(1200*Math.log2(rp.frequencyHz/base))>5)failures.push('harmonics:fundamental');$('tone-self-test-result').textContent=failures.length?'CHECK · '+failures.join(', '):'PASS · 8 tests · max error '+maxError.toFixed(2)+'¢';});
  setToneFrequency(440);
  instrumentSelect.addEventListener('change',e=>{selectedInstrument=catalog.instrument(e.target.value);selectedPresetId=selectedInstrument.presets[0].id;lockedStringIndex=null;automatic=true;populateSelectors();});
  presetSelect.addEventListener('change',e=>{selectedPresetId=e.target.value;selectedPreset=catalog.preset(selectedInstrument,selectedPresetId);lockedStringIndex=null;automatic=true;populateSelectors();});
  ['sensitivity','density','damping'].forEach(id=>$(id).addEventListener('input',()=>{const v=$(id).value;$(id+'-value').textContent=id==='damping'?v+'%':id==='sensitivity'?v+'%':v;localStorage.setItem(id,v);drawGauge();}));
  temperament.addEventListener('change',()=>{localStorage.setItem('temperament',temperament.value);});
  if(navigator.mediaDevices?.enumerateDevices){navigator.mediaDevices.enumerateDevices().then(ds=>{const select=$('input-device');ds.filter(d=>d.kind==='audioinput').forEach(d=>{const o=document.createElement('option');o.value=d.deviceId;o.textContent=d.label||'Microphone';select.append(o);});select.value=localStorage.getItem('input_device')||'';});}
  const inputPref=localStorage.getItem('input_device');if(inputPref)$('input-device').value=inputPref;
  $('input-device').addEventListener('change',()=>{localStorage.setItem('input_device',$('input-device').value);if(active)stop().then(()=>start.click());});
  const harmonicButton=$('harmonic');harmonicButton.dataset.mode=harmonicMode?'harmonic':'normal';harmonicButton.innerHTML='<i></i>'+(harmonicMode?'HARMONIC':'NORMAL');
  if('serviceWorker'in navigator&&location.protocol.startsWith('http'))window.addEventListener('load',()=>navigator.serviceWorker.register('./sw.js').catch(()=>{}));
  if(!navigator.mediaDevices?.getUserMedia){start.disabled=true;$('status').textContent='Microphone input requires HTTPS and a supported browser.';}
  populateSelectors();
  $('a4-value').textContent=Number(a4.value).toFixed(1)+' Hz';$('a4-header').textContent='A4  '+Math.round(Number(a4.value))+' Hz';$('tolerance-value').textContent=tolerance.value+'¢';
  drawGauge();drawHistory();render(performance.now());
})();