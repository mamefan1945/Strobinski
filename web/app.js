(() => {
  const $ = id => document.getElementById(id);
  const buildInfo = $('build-info');
  if (buildInfo) {
    const build = window.STROBINSKI_BUILD;
    buildInfo.textContent = build
      ? `BUILD ${build.number}.${build.attempt} · ${build.datetime} UTC · ${build.commit}`
      : 'BUILD DEV · LOCAL';
  }
    const catalog=window.StrobinskiCatalog,dsp=window.StrobinskiDSP,fingerings=window.StrobinskiFingerings,tuningStore=window.StrobinskiTunings.createStore(localStorage),customInstrumentStore=window.StrobinskiCustomInstruments.createStore(localStorage);
  const instrumentSelect=$('instrument'),presetSelect=$('preset'),temperament=$('temperament');
  const getInstrumentById=id=>customInstrumentStore.list().find(x=>x.id===id)||catalog.instrument(id);
  const allInstruments=()=>[...catalog.instruments,...customInstrumentStore.list()];
  let selectedInstrument=getInstrumentById(localStorage.getItem('instrument')||catalog.instruments[0].id);
  let selectedPresetId=localStorage.getItem('preset')||selectedInstrument.presets[0].id;
  const customTuningInstruments=new Set(['guitar','bass_guitar','banjo','mandolin','turkish_oud','cello','viola','violin']);
  const settingsIds=['a4','tolerance','sensitivity','density','damping'];
  settingsIds.forEach(id=>{const v=localStorage.getItem(id);if(v!==null&&$(id))$(id).value=v;});
  if(temperament)temperament.value=localStorage.getItem('temperament')||'equal';
  const canvas=$('gauge'),ctx=canvas.getContext('2d');
  const historyCanvas=$('history'),historyCtx=historyCanvas.getContext('2d');
  const settingsPanel=$('settings-panel'),settingsToggle=$('settings-toggle');
  const settingHelp={
    instrument:['Instrument','Select a built-in instrument or create your own. Custom string instruments support 1–12 strings; custom wind instruments support up to 24 holes and note-by-note fingering patterns.'],
    preset:['Tuning preset','Choose a built-in or custom tuning. Custom tunings can be named, saved on this device, edited, and deleted; the open-string targets and string guidance update to match.'],
    a4:['Reference pitch','Sets the tuning reference for A4. The standard is 440 Hz; changing it shifts every note target by the same reference adjustment.'],
    tolerance:['In-tune window','Sets how close the measured pitch must be to its target, in cents, to count as in tune. A smaller window is stricter; a larger window is more forgiving.'],
    sensitivity:['Sensitivity','Adjusts how readily the pitch detector accepts quieter or weaker signals. Increase it for a quiet instrument; reduce it if background noise causes unstable readings.'],
    density:['Stripe density','Changes the number of moving markers in each of the seven strobe zones. Higher density gives a finer visual pattern; lower density makes the marks more widely spaced.'],
    damping:['Strobe damping','Controls smoothing of strobe movement. More damping steadies the display but makes it respond more slowly; less damping responds faster but may look more lively.'],
    temperament:['Temperament','Chooses how note targets are spaced. Equal temperament uses evenly spaced semitones; Just intonation and Pythagorean use their respective C-based interval ratios.'],
    'input-device':['Microphone input','Select which microphone or audio input the tuner listens to. System default lets the browser choose. Changing the input restarts listening when the tuner is active.'],
    'tone-frequency-text':['Tone frequency','Enter the exact frequency, in hertz, for the built-in reference tone. The value is limited to the generator’s supported range.'],
    'tone-frequency':['Frequency adjust','Fine-adjust the generated tone across its full frequency range. The note name and numeric frequency update together.'],
    'tone-waveform':['Waveform','Choose the tone’s basic shape. Sine is the cleanest reference; square, triangle, and sawtooth add different harmonic content.'],
    'tone-harmonics':['Harmonic content','Sets how many harmonics are included in the generated tone. This changes its timbre, not its fundamental frequency.'],
    'tone-volume':['Output level','Sets the generated tone’s output level. Start low, especially when using headphones or external speakers.']
  };
  const helpDialog=$('setting-help-dialog'),helpTitle=$('setting-help-title'),helpBody=$('setting-help-body');
  document.querySelectorAll('#settings-panel label, #tone-panel label').forEach(label=>{
    const key=label.htmlFor,help=settingHelp[key];
    if(!help||label.querySelector('.setting-info'))return;
    const textNode=Array.from(label.childNodes).find(node=>node.nodeType===3&&node.textContent.trim());
    if(textNode){const span=document.createElement('span');span.className='setting-label-text';span.textContent=textNode.textContent.trim();label.replaceChild(span,textNode);}
    const info=document.createElement('button');info.type='button';info.className='setting-info';info.textContent='i';
    info.setAttribute('aria-label','Explain '+help[0]);info.title='About '+help[0];
    const output=label.querySelector('output');
    if(output)label.insertBefore(info,output);else label.append(info);
    info.addEventListener('click',event=>{
      event.preventDefault();event.stopPropagation();
      helpTitle.textContent=help[0];helpBody.textContent=help[1];helpDialog.showModal();
    });
  });
  $('setting-help-close').addEventListener('click',()=>helpDialog.close());
  helpDialog.addEventListener('click',event=>{if(event.target===helpDialog)helpDialog.close();});
  window.StrobinskiSettingHelp=Object.freeze(settingHelp);
  let frozen=false,harmonicMode=localStorage.getItem('harmonic_mode')==='true',historyValues=[],historyPoints=[],harmonicFrequencies=Array(7).fill(null),harmonicDetails=Array(7).fill(null),wakeLock=null,analysisMs=0;
  const a4=$('a4'),tolerance=$('tolerance'),start=$('start');
  let audioContext,analyser,source,stream,active=false,raf=0,lastAnalysis=0,lastFrame=0;
  let pitchState=null,phases=Array(7).fill(0),velocities=Array(7).fill(0),lastCents=null;
  const buffer=new Float32Array(8192),TAU=Math.PI*2;
  let detector=new dsp.YinPitchDetector(12000,selectedInstrument.minFundamentalHz,selectedInstrument.maxFundamentalHz);
  let stabilizer=new dsp.PitchStabilizer();let harmonicAnalyzer=new dsp.HarmonicAnalyzer(48000,selectedInstrument.harmonicCeilingHz);
  let toneContext=null,toneOscillators=[],tonePlaying=false,returnToSettings=false;
  function drawHistory(){
    const dpr=Math.min(window.devicePixelRatio||1,2),w=Math.max(1,historyCanvas.clientWidth),h=Math.max(1,historyCanvas.clientHeight);
    if(historyCanvas.width!==Math.round(w*dpr)||historyCanvas.height!==Math.round(h*dpr)){historyCanvas.width=Math.round(w*dpr);historyCanvas.height=Math.round(h*dpr);}
    historyCtx.setTransform(dpr,0,0,dpr,0,0);historyCtx.clearRect(0,0,w,h);
    historyCtx.strokeStyle='#43515e';historyCtx.lineWidth=1;historyCtx.beginPath();historyCtx.moveTo(0,h-5);historyCtx.lineTo(w,h-5);historyCtx.stroke();
    for(let i=1;i<8;i++){const x=w*i/8;historyCtx.strokeStyle='#293541';historyCtx.beginPath();historyCtx.moveTo(x,h-12);historyCtx.lineTo(x,h);historyCtx.stroke();}
    if(historyPoints.length>1){const now=performance.now(),valid=historyPoints.filter(p=>now-p.time<=12000);historyCtx.strokeStyle='#43515e';historyCtx.setLineDash([3,3]);historyCtx.beginPath();historyCtx.moveTo(0,h/2);historyCtx.lineTo(w,h/2);historyCtx.stroke();historyCtx.setLineDash([]);historyCtx.strokeStyle='#5be7d0';historyCtx.lineWidth=1.5;historyCtx.beginPath();valid.forEach((p,i)=>{const x=w*(1-(now-p.time)/12000),y=h/2-Math.max(-50,Math.min(50,p.cents))/50*(h*.43);i?historyCtx.lineTo(x,y):historyCtx.moveTo(x,y);});historyCtx.stroke();}const last=historyPoints[historyPoints.length-1];$('history-readout').textContent=last?'12s · '+(last.cents>0?'+':'')+last.cents.toFixed(1)+'¢ · '+last.note:'No pitch samples yet';
  }
  function drawGauge(){
    const dpr=Math.min(window.devicePixelRatio||1,2),w=600;
    if(canvas.width!==Math.round(w*dpr)||canvas.height!==Math.round(w*dpr))canvas.width=canvas.height=Math.round(w*dpr);
    ctx.setTransform(dpr,0,0,dpr,0,0);ctx.clearRect(0,0,w,w);
    // The Android bezel's outer machined lip extends beyond the face radius.
    // Scale the complete dial inside its square viewport so no part is clipped.
    ctx.translate(300,300);ctx.scale(.90,.90);ctx.translate(-300,-300);
    const cx=300,cy=306,side=600,rim=side*.035,face=side*.465;
    const brass=ctx.createConicGradient?.(Math.PI/2,cx,cy)||ctx.createLinearGradient(0,0,side,side);
    ['#68451f','#e1bc70','#9a682e','#f0d18b','#795027','#d5a95d','#68451f'].forEach((color,i)=>brass.addColorStop(i/6,color));
    ctx.beginPath();ctx.arc(cx,cy,face+rim*1.9,0,TAU);ctx.fillStyle='#17130e';ctx.fill();
    ctx.beginPath();ctx.arc(cx,cy,face+rim*1.45,0,TAU);ctx.strokeStyle=brass;ctx.lineWidth=rim*1.7;ctx.stroke();
    for(let i=0;i<240;i++){const a=TAU*i/240,ri=face+rim*.60,ro=face+rim*2.30;ctx.beginPath();ctx.moveTo(cx+Math.cos(a)*ri,cy+Math.sin(a)*ri);ctx.lineTo(cx+Math.cos(a)*ro,cy+Math.sin(a)*ro);ctx.strokeStyle=i%3===0?'rgba(255,229,163,.23)':'rgba(96,64,24,.16)';ctx.lineWidth=side*.0011;ctx.stroke();}
    [[face+rim*1.45,'#4a3018',rim*.12],[face+rim*.55,'#e8c77c',rim*.22],[face,'#6c4a24',rim*.32]].forEach(([r,c,l])=>{ctx.beginPath();ctx.arc(cx,cy,r,0,TAU);ctx.strokeStyle=c;ctx.lineWidth=l;ctx.stroke();});
    ctx.beginPath();ctx.arc(cx,cy,face-rim*.15,0,TAU);ctx.fillStyle='#263746';ctx.fill();
    const extent=face*.86,band=extent/7;
    ctx.save();ctx.beginPath();ctx.rect(cx-face,cy-face*1.01,face*2,face*1.01);ctx.clip();
    const ringCounts=dsp.strobeMarkerCounts(Number($('density').value));
    for(let ring=0;ring<6;ring++){
      const radius=extent-(ring+.5)*band,phase=(harmonicMode?phases[6-ring]:phases[0])*TAU,step=TAU/ringCounts[ring];
      for(let j=0;j<ringCounts[ring];j++){ctx.beginPath();ctx.arc(cx,cy,radius,-Math.PI/2+j*step+phase,-Math.PI/2+(j+1)*step+phase);ctx.strokeStyle=j%2===0?'#ffffff':'#000000';const phaseIndex=harmonicMode?6-ring:ring;const hasPhase=!harmonicMode||!(pitchState?.confidence>=.55)||Boolean(harmonicFrequencies[phaseIndex]);ctx.globalAlpha=active&&hasPhase?1:.72;ctx.lineWidth=band;ctx.lineCap='butt';ctx.stroke();}
    }
    const centerCount=ringCounts[6],step=TAU/centerCount,phase=phases[0]*TAU;
    for(let j=0;j<centerCount;j++){ctx.beginPath();ctx.moveTo(cx,cy);ctx.arc(cx,cy,band,-Math.PI/2+j*step+phase,-Math.PI/2+(j+1)*step+phase);ctx.closePath();ctx.fillStyle=j%2===0?'#ffffff':'#000000';const hasCenterPhase=!harmonicMode||!(pitchState?.confidence>=.55)||Boolean(harmonicFrequencies[0]);ctx.globalAlpha=active&&hasCenterPhase?1:.72;ctx.fill();}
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
    ctx.fillStyle='#e2e7eb';ctx.font='20px sans-serif';ctx.fillText(!active?'WAITING FOR SIGNAL':harmonicMode?'HARMONIC ANALYSIS':'LIVE STROBE TUNER',cx,cy+side*.43);
  }
  function render(now){
    raf=requestAnimationFrame(render);
    const dt=lastFrame?Math.min((now-lastFrame)/1000,.05):0;lastFrame=now;
    if(dt>0&&!frozen&&active){
      if(harmonicMode&&pitchState&&pitchState.confidence>=.55){
        phases=phases.map((phase,i)=>{const hz=harmonicFrequencies[i],target=pitchState.targetHz*(i+1);if(!hz){velocities[i]=0;return 0;}const raw=hz-target;velocities[i]+=(raw-velocities[i])*(1-Number($('damping').value)/100);return ((phase+velocities[i]*dt)%2+2)%2;});
      }else if(harmonicMode){
        const idle=[48,-62,81,-55,72,-88,61];phases=phases.map((phase,i)=>((phase+idle[i]*dt)%2+2)%2);velocities=Array(7).fill(0);
      }else if(pitchState&&pitchState.confidence>=.55){
        const raw=pitchState.hz-pitchState.targetHz, damping=Number($('damping').value)/100;
        const smoothed=velocities[0]+(raw-velocities[0])*(1-damping);
        const phase=((phases[0]+smoothed*dt)%2+2)%2;velocities=Array(7).fill(smoothed);phases=Array(7).fill(phase);
      }else{const phase=((phases[0]+48*dt)%2+2)%2;phases=Array(7).fill(phase);velocities=Array(7).fill(0);}
    }
    if(active&&analyser&&!frozen&&now-lastAnalysis>=21){
      lastAnalysis=now;const analysisStarted=performance.now();analyser.getFloatTimeDomainData(buffer);
      const decimated=new Float32Array(2048);for(let i=0;i<2048;i++){const k=i*4;decimated[i]=(buffer[k]+buffer[k+1]+buffer[k+2]+buffer[k+3])*.25;}
      detector.setFrequencyRange(selectedInstrument.minFundamentalHz,selectedInstrument.maxFundamentalHz);
      detector.setThreshold(.10+(Number($('sensitivity').value)/100)*.14);
      const candidate=detector.estimate(decimated),stable=stabilizer.update(candidate,now);
      if(candidate?.isUsable&&stable){harmonicDetails=harmonicAnalyzer.estimateDetailed(buffer,candidate.frequencyHz);harmonicFrequencies=harmonicDetails.map(x=>x?.frequencyHz??null);}else if(!stable){harmonicFrequencies=Array(7).fill(null);harmonicDetails=Array(7).fill(null);}
      if(stable){
        const hz=stable.frequencyHz,midi=69+12*Math.log2(hz/Number(a4.value)),nearest=Math.round(midi);
        const targetInfo=getTarget(hz,nearest),targetHz=targetInfo.frequency,cents=1200*Math.log2(hz/targetHz);
        pitchState={...stable,hz,display:catalog.noteName(nearest),targetHz,targetNote:targetInfo.note};lastCents=cents;historyValues.push(hz);if(historyValues.length>80)historyValues.shift();historyPoints.push({time:now,cents,note:pitchState.display});historyPoints=historyPoints.filter(p=>now-p.time<=12000);
        updateInstrumentVisual(targetInfo,pitchState.display);
        $('status').textContent='CONFIDENCE '+Math.round(stable.confidence*100)+'% · '+(Math.abs(cents)<=Number(tolerance.value)?'IN TUNE':'ADJUST PITCH');
      }else{pitchState=null;lastCents=null;harmonicFrequencies=Array(7).fill(null);harmonicDetails=Array(7).fill(null);$('status').textContent=active?'NO LOCK':'WAITING FOR SIGNAL';updateInstrumentVisual(null,null);}
      analysisMs=performance.now()-analysisStarted;renderDiagnostics();
    }
    drawGauge();drawHistory();
  }
  function renderDiagnostics(){const panel=$('harmonic-diagnostics');panel.hidden=!harmonicMode;$('analysis-latency').textContent='DSP '+analysisMs.toFixed(1)+' ms';if(!harmonicMode)return;$('harmonic-readout').innerHTML=harmonicDetails.map((p,i)=>{const hz=p?.frequencyHz,level=p?Math.max(0,Math.min(100,(p.relativeDb+60)/60*100)):0;return '<div class="harmonic-cell"><b>'+(hz?hz.toFixed(1)+' Hz':'—')+'</b><small>H'+(i+1)+' · '+(p?p.relativeDb.toFixed(1)+' dB':'NO PEAK')+'</small><i style="--level:'+level+'%"></i></div>';}).join('');}
  function getTarget(frequency,nearestMidi){
    const notes=selectedPreset.strings.map((note,index)=>({note,index,midi:catalog.parseNote(note)})).filter(x=>x.midi!==null);
    if(notes.length){const best=notes.map(n=>({...n,frequency:catalog.targetFrequency(Number(a4.value),n.midi,temperament.value)})).sort((a,b)=>Math.abs(1200*Math.log2(frequency/a.frequency))-Math.abs(1200*Math.log2(frequency/b.frequency)))[0];if(Math.abs(1200*Math.log2(frequency/best.frequency))<=150)return best;}
    return {note:catalog.noteName(nearestMidi),index:null,frequency:catalog.targetFrequency(Number(a4.value),nearestMidi,temperament.value)};
  }
  function getPresetById(instrument,id){return instrument.presets.find(x=>x.id===id)||tuningStore.list(instrument.id).find(x=>x.id===id)||instrument.presets[0];}
  let selectedPreset=getPresetById(selectedInstrument,selectedPresetId);
  const customDialog=$('custom-tuning-dialog');let editingCustomId=null;
  function openCustomEditor(record=null){editingCustomId=record?.id||null;$('custom-tuning-title').textContent=record?'EDIT CUSTOM TUNING':'CREATE CUSTOM TUNING';$('custom-tuning-name').value=record?.name||'';$('custom-tuning-notes').value=(record?.strings||selectedPreset.strings).join(' ');$('custom-tuning-error').textContent='';$('custom-tuning-save').textContent=record?'SAVE CHANGES':'SAVE TUNING';customDialog.showModal();$('custom-tuning-name').focus();}
  function refreshCustomTuningControls(){const supported=customTuningInstruments.has(selectedInstrument.id)||(selectedInstrument.customInstrument&&selectedInstrument.kind==='strings');$('custom-tuning-actions').hidden=!supported;const custom=Boolean(selectedPreset.custom);$('custom-tuning-edit').hidden=!custom;$('custom-tuning-delete').hidden=!custom;const customProfile=Boolean(selectedInstrument.customInstrument);$('custom-instrument-edit').hidden=!customProfile;$('custom-instrument-delete').hidden=!customProfile;}
  $('custom-tuning-add').addEventListener('click',()=>openCustomEditor());
  $('custom-tuning-edit').addEventListener('click',()=>{if(selectedPreset.custom)openCustomEditor(selectedPreset);});
  $('custom-tuning-close').addEventListener('click',()=>customDialog.close());$('custom-tuning-cancel').addEventListener('click',()=>customDialog.close());
  $('custom-tuning-save').addEventListener('click',()=>{try{const notes=$('custom-tuning-notes').value;if(selectedInstrument.id==='turkish_oud'&&notes.trim().replace(/,/g,' ').split(/\s+/).filter(Boolean).length!==6)throw new Error('Turkish Oud has six courses. Enter exactly six course notes in the displayed order.');const record=tuningStore.save(selectedInstrument.id,{id:editingCustomId,name:$('custom-tuning-name').value,strings:notes});selectedPresetId=record.id;customDialog.close();populateSelectors();}catch(error){$('custom-tuning-error').textContent=error.message||'Could not save this tuning.';}});
  $('custom-tuning-delete').addEventListener('click',()=>{if(!selectedPreset.custom)return;tuningStore.remove(selectedInstrument.id,selectedPreset.id);selectedPresetId=selectedInstrument.presets[0].id;populateSelectors();});
  const customInstrumentDialog=$('custom-instrument-dialog');let editingInstrumentId=null;
  function updateCustomInstrumentEditorKind(){const wind=$('custom-instrument-kind').value==='wind';$('custom-instrument-strings').hidden=wind;$('custom-instrument-wind').hidden=!wind;}
  function openCustomInstrumentEditor(record=null){
    editingInstrumentId=record?.id||null;$('custom-instrument-title').textContent=record?'EDIT CUSTOM INSTRUMENT':'CREATE CUSTOM INSTRUMENT';
    $('custom-instrument-name').value=record?.name||'';
    $('custom-instrument-kind').value=record?.kind||'strings';
    $('custom-instrument-notes').value=record?.kind==='strings'?record.strings.join(' '):(selectedInstrument.kind==='strings'?selectedPreset.strings.join(' '):'E2 A2 D3 G3 B3 E4');
    $('custom-instrument-fretted').checked=record?Boolean(record.fretted):true;
    $('custom-instrument-hole-count').value=record?.holeCount??6;
    $('custom-instrument-patterns').value=record?.patterns?.map(x=>x.note+': '+x.holes).join('\n')||'C4: CCCCCO\nD4: CCCCOO\nE4: CCCOOO';
    $('custom-instrument-error').textContent='';updateCustomInstrumentEditorKind();customInstrumentDialog.showModal();$('custom-instrument-name').focus();
  }
  $('custom-instrument-add').addEventListener('click',()=>openCustomInstrumentEditor());
  $('custom-instrument-edit').addEventListener('click',()=>{if(selectedInstrument.customInstrument)openCustomInstrumentEditor(selectedInstrument);});
  $('custom-instrument-close').addEventListener('click',()=>customInstrumentDialog.close());
  $('custom-instrument-cancel').addEventListener('click',()=>customInstrumentDialog.close());
  $('custom-instrument-kind').addEventListener('change',updateCustomInstrumentEditorKind);
  $('custom-instrument-save').addEventListener('click',()=>{
    try{
      const kind=$('custom-instrument-kind').value;
      const record=customInstrumentStore.save({id:editingInstrumentId,name:$('custom-instrument-name').value,kind,strings:$('custom-instrument-notes').value,fretted:$('custom-instrument-fretted').checked,holeCount:$('custom-instrument-hole-count').value,patterns:$('custom-instrument-patterns').value});
      selectedInstrument=record;selectedPresetId=record.presets[0].id;customInstrumentDialog.close();populateSelectors();
    }catch(error){$('custom-instrument-error').textContent=error.message||'Could not save this instrument.';}
  });
  $('custom-instrument-delete').addEventListener('click',()=>{
    if(!selectedInstrument.customInstrument)return;
    customInstrumentStore.remove(selectedInstrument.id);selectedInstrument=catalog.instruments[0];selectedPresetId=selectedInstrument.presets[0].id;populateSelectors();
  });

  function populateSelectors(){
    instrumentSelect.innerHTML='';allInstruments().forEach(x=>{const o=document.createElement('option');o.value=x.id;o.textContent=x.customInstrument?'★ '+x.name:x.name;instrumentSelect.append(o);});instrumentSelect.value=selectedInstrument.id;
    selectedPreset=getPresetById(selectedInstrument,selectedPresetId);selectedPresetId=selectedPreset.id;presetSelect.innerHTML='';[...selectedInstrument.presets,...tuningStore.list(selectedInstrument.id)].forEach(x=>{const o=document.createElement('option');o.value=x.id;o.textContent=x.custom?'★ '+x.name:x.name;presetSelect.append(o);});presetSelect.value=selectedPreset.id;
    $('preset-label').textContent=selectedInstrument.subOptionLabel;$('preset-notes').textContent=selectedPreset.strings.join('   ');refreshCustomTuningControls();
    $('instrument-panel').classList.toggle('duduk',selectedInstrument.id==='armenian_duduk');$('instrument-panel').classList.toggle('many-strings',selectedPreset.strings.length>8);renderInstrumentVisual(null,null);
    localStorage.setItem('instrument',selectedInstrument.id);localStorage.setItem('preset',selectedPreset.id);
    detector.setFrequencyRange(selectedInstrument.minFundamentalHz,selectedInstrument.maxFundamentalHz);harmonicAnalyzer.maxHz=selectedInstrument.harmonicCeilingHz;
    drawGauge();
  }
  function updateInstrumentVisual(target,detectedNote){
    $('instrument-visual').dataset.note=detectedNote||'';
    $('instrument-panel').classList.toggle('duduk',selectedInstrument.id==='armenian_duduk');
    $('instrument-panel').classList.toggle('many-strings',selectedPreset.strings.length>8);
    renderInstrumentVisual(target,detectedNote);
  }
  function renderInstrumentVisual(target,detectedNote){
    const host=$('instrument-visual'),id=selectedInstrument.id,note=detectedNote||null,midi=note?catalog.parseNote(note):null;
    // Android highlights only a measured open-string match. Fretted notes are
    // shown independently as position markers on every playable string.
    const fretted=selectedInstrument.customInstrument?selectedInstrument.kind==='strings'&&selectedInstrument.fretted:['guitar','bass_guitar','mandolin','banjo'].includes(id);
    const active=Number.isInteger(target?.index)?target.index:null;
    const activeName=active===null||(selectedInstrument.customInstrument&&selectedInstrument.kind==='wind')?null:selectedPreset.strings[active];
    const wrap=(label,svg,height=90)=>'<div class="visual-title">'+label+' <span>'+(activeName?'STRING '+activeName:(note||'LISTENING'))+'</span></div><svg class="instrument-svg" viewBox="0 0 500 '+height+'" role="img" aria-label="'+label+(activeName?' active string '+activeName:'')+'">'+svg+'</svg>';
    if(id==='bulgarian_kaval'&&selectedPreset.id==='d'){
      const matches=note?fingerings.find(note):[];
      const renderPattern=(entry,index)=>{
        const compact=matches.length>1,y=compact?28+index*40:58,step=compact?30.5:42,firstX=250-step*3,radius=compact?6.25:10,holes=entry.holes.split('');
        const dot=(state,cx,cy,r,tag)=>{const inner=r*.78,id='k'+index+tag;let svg='<circle cx="'+cx+'" cy="'+cy+'" r="'+r+'" fill="#526171"/><circle cx="'+cx+'" cy="'+cy+'" r="'+inner+'" fill="'+(state==='C'||state==='S'?'#080808':'#fff')+'"/>';if(state==='H')svg+='<path d="M '+cx+' '+(cy-inner)+' A '+inner+' '+inner+' 0 0 1 '+cx+' '+(cy+inner)+' L '+cx+' '+cy+' Z" fill="#080808"/>';if(state==='S')svg+='<defs><clipPath id="'+id+'"><circle cx="'+cx+'" cy="'+cy+'" r="'+inner+'"/></clipPath></defs><path d="M '+(cx-r)+' '+(cy+r*.5)+' L '+(cx+r)+' '+(cy-r*.5)+' M '+(cx-r)+' '+(cy-r*.3)+' L '+(cx+r*.4)+' '+(cy-r)+' M '+(cx-r*.4)+' '+(cy+r)+' L '+(cx+r)+' '+(cy+r*.3)+'" stroke="#fff" stroke-width="'+(compact?1.1:1.5)+'" clip-path="url(#'+id+')"/>';return svg;};
        const dots=holes.slice(0,7).map((state,i)=>dot(state,firstX+step*i,y,radius,'f'+i)).join('');
        const thumbY=compact?y-20:y-40,thumb=dot(holes[7],firstX-26.4,thumbY,radius,'t');
        return '<text x="250" y="'+(y-14)+'" fill="#5be7d0" text-anchor="middle" font-size="'+(compact?8:10)+'">'+entry.register+'</text>'+thumb+dots;
      };
      host.innerHTML=wrap('BULGARIAN KAVAL · D',matches.length?matches.map(renderPattern).join(''):'<text x="250" y="58" fill="#8493a5" text-anchor="middle" font-size="14">Play a charted D-kaval note</text>',matches.length>1?112:90)+'<div class="fingering-legend">○ open&nbsp;&nbsp; ◐ half&nbsp;&nbsp; ● covered&nbsp;&nbsp; ▨ support</div>';
      return;
    }
    if(selectedInstrument.customInstrument&&selectedInstrument.kind==='wind'){
      const entry=selectedInstrument.patterns.find(x=>catalog.parseNote(x.note)===midi),states=entry?.holes||'';
      const count=selectedInstrument.holeCount,height=120,top=12,bottom=height-12;
      let svg='<rect x="235" y="5" width="30" height="'+(height-10)+'" rx="14" fill="#9a7954" stroke="#6d5540"/>';
      for(let i=0;i<count;i++){const y=count===1?(top+bottom)/2:top+i*(bottom-top)/(count-1),state=states[i]||'O',x=i%2===0?226:274,rad=count>16?4:5;svg+='<circle cx="'+x+'" cy="'+y+'" r="'+rad+'" fill="'+(state==='C'?'#080808':'#fff')+'" stroke="#b99a73" stroke-width="1.5"/>';if(state==='H')svg+='<path d="M '+x+' '+(y-rad)+' A '+rad+' '+rad+' 0 0 1 '+x+' '+(y+rad)+' L '+x+' '+y+' Z" fill="#080808"/>';svg+='<text x="'+(x===226?210:290)+'" y="'+(y+2)+'" fill="#aebbc6" text-anchor="middle" font-size="6">'+(i+1)+'</text>';}
      svg+='<text x="250" y="'+(height-2)+'" fill="#5be7d0" text-anchor="middle" font-size="10">'+(note||'PLAY A DEFINED NOTE')+'</text>';
      host.innerHTML=wrap(selectedInstrument.name.toUpperCase()+' · '+count+' HOLES',svg,height+10)+'<div class="fingering-legend">○ open&nbsp;&nbsp; ◐ half&nbsp;&nbsp; ● covered</div>';return;
    }
    if(id==='armenian_duduk'){
      const root=catalog.parseNote(selectedPreset.strings[0])??57,intervals=[-4,-2,0,2,4,5,7,9,11,12],fi=midi===null?-1:intervals.indexOf(midi-root),closed=fi<0?-1:fi<=4?8-fi:fi<=7?8-fi:0,thumb=fi>=0&&fi<=7;
      let holes='';for(let i=0;i<8;i++){const y=40+i*16,covered=closed>=0&&i<closed;holes+='<circle cx="250" cy="'+y+'" r="4" fill="'+(covered?'#080808':'#fff')+'" stroke="#b99a73" stroke-width="1.5"/>';}
      host.innerHTML=wrap('DUDUK · NOTE REFERENCE','<path d="M 240 5 H 260 L 253 30 H 247 Z" fill="#6d5540"/><rect x="240" y="30" width="20" height="140" fill="#9a7954" stroke="#6d5540"/>'+holes+'<circle cx="276" cy="40" r="3.5" fill="'+(thumb?'#080808':'#fff')+'" stroke="#b99a73"/><text x="286" y="43" fill="#b99a73" font-size="8">THUMB</text><text x="286" y="105" fill="#5be7d0" font-size="12" font-weight="bold">'+(note||'—')+'</text>',180);return;
    }
    if(id==='piano'){
      const whitePcs=[0,2,4,5,7,9,11],blackPcs=[1,3,6,8,10],whiteMidi=[];for(let m=21;m<=108;m++)if(whitePcs.includes((m-12)%12))whiteMidi.push(m);const keyW=500/whiteMidi.length;let svg='';whiteMidi.forEach((m,i)=>{svg+='<rect x="'+(i*keyW)+'" y="5" width="'+Math.max(.5,keyW-.35)+'" height="76" fill="'+(midi===m?'#5be7d0':'#e5e9ed')+'" stroke="#202a35" stroke-width=".35"/>';});let whiteBefore=0;for(let m=21;m<=108;m++){const pc=(m-12)%12;if(blackPcs.includes(pc)){const x=whiteBefore*keyW-keyW*.31;svg+='<rect x="'+x+'" y="5" width="'+(keyW*.62)+'" height="45" rx=".7" fill="'+(midi===m?'#5be7d0':'#080b10')+'" stroke="#303b46" stroke-width=".3"/>';}else whiteBefore++;}host.innerHTML=wrap('PIANO · 88-KEY RANGE',svg);return;
    }
    if(id==='turkish_oud'){
      const mapping=[[10,-1,0],[11,1,0],[9,-1,1],[8,1,1],[6,-1,2],[7,1,2],[5,-1,3],[2,1,3],[4,-1,4],[1,1,4],[3,-1,5]],courses=[[11],[9,10],[7,8],[5,6],[3,4],[1,2]],pegs=active===null?[]:courses[active]||[];
      let svg='<g class="oud-pegbox" transform="rotate(-90 250 55)"><rect x="240" y="3" width="20" height="104" rx="8" fill="#5b4636"/>';mapping.forEach(([num,side,row])=>{const y=12+row*17+(side===1?8.5:0),x=250+side*45,on=pegs.includes(num);svg+='<path d="M '+(250+side*10)+' '+y+' L '+x+' '+y+'" stroke="#8796a6" stroke-width="2"/><circle cx="'+x+'" cy="'+y+'" r="6" fill="'+(on?'#5be7d0':'#b5a18a')+'"/><circle cx="'+x+'" cy="'+y+'" r="2" fill="#202a35"/><text x="'+(x+side*12)+'" y="'+(y+3)+'" fill="#fff" font-size="9" text-anchor="middle">'+num+'</text>';});svg+='</g><text x="250" y="126" fill="#d5dce3" text-anchor="middle" font-size="8">'+selectedPreset.strings.join('  ·  ')+'</text>';host.innerHTML=wrap(active===null?'OUD · 11-PEG LAYOUT':'OUD · COURSE '+(6-active)+' · PEGS '+pegs.join(' & '),svg,140);return;
    }
    if(id==='flute'||id==='turkish_ney'){
      let svg='<rect x="235" y="5" width="30" height="100" rx="14" fill="#9a7954"/>';for(let i=0;i<6;i++)svg+='<circle cx="250" cy="'+(16+i*17)+'" r="5" fill="'+(midi!==null&&i===((midi%6+6)%6)?'#5be7d0':'#26313b')+'"/>';host.innerHTML=wrap((id==='flute'?'FLUTE':'NEY')+' · NOTE REFERENCE',svg);return;
    }
    const strings=selectedPreset.strings.map((n,i)=>({n,i,m:catalog.parseNote(n)}));
    const displayStrings=fretted?catalog.fretboardModel(selectedPreset.strings,midi,active):strings;
    if(fretted){
      // Mirror InstrumentNoteVisual.kt: a wooden neck, headstock heel, metal nut,
      // five fret wires, pitch-ordered strings, open-string highlight and note dots.
      const visualHeight=Math.max(104,displayStrings.length*11+26),left=76,right=488,top=13,bottom=visualHeight-13,span=right-left;
      const count=displayStrings.length,spacing=(bottom-top)/Math.max(1,count-1);
      let svg='<rect x="48" y="5" width="30" height="94" rx="5" fill="#76583d" stroke="#9b7958" stroke-width="1"/>';
      svg+='<rect x="'+left+'" y="'+top+'" width="'+span+'" height="'+(bottom-top)+'" fill="#5b4636" stroke="#382a20" stroke-width="1"/>';
      // Five fret wires, numbered from the nut toward the bridge.
      for(let fret=1;fret<=5;fret++){
        const x=left+span*(fret/6);
        svg+='<line x1="'+x+'" y1="'+top+'" x2="'+x+'" y2="'+bottom+'" stroke="#aeb9c3" stroke-width="2"/>';
        svg+='<text x="'+(left+span*((fret-.5)/6))+'" y="9" text-anchor="middle" fill="#9aa8b4" font-size="7">'+fret+'</text>';
      }
      // The nut is a distinct, broad light strip at fret zero.
      svg+='<line x1="'+left+'" y1="'+(top-2)+'" x2="'+left+'" y2="'+(bottom+2)+'" stroke="#e2c58e" stroke-width="5"/>';
      displayStrings.forEach((st,i)=>{
        const y=count===1?(top+bottom)/2:top+i*spacing;
        const open=st.open;
        const thickness=Math.max(1.15,2.15-i*.12);
        svg+='<text x="5" y="'+(y+3)+'" fill="'+(open?'#5be7d0':'#aebbc6')+'" font-size="'+(count>8?7:10)+'" font-family="monospace" font-weight="'+(open?'bold':'normal')+'">'+st.n+'</text>';
        svg+='<line x1="'+(left-3)+'" y1="'+y+'" x2="'+right+'" y2="'+y+'" stroke="'+(open?'#5be7d0':'#d5dce3')+'" stroke-width="'+(open?3:thickness)+'" stroke-linecap="round"/>';
        if(st.fret!==null){
          const x=st.fret===0?left:left+span*((st.fret-.5)/6);
          svg+='<circle cx="'+x+'" cy="'+y+'" r="5.2" fill="#5be7d0" stroke="#10231f" stroke-width="1.5"/>';
          svg+='<circle cx="'+x+'" cy="'+y+'" r="1.5" fill="#eafffb"/>';
        }
      });
      const title=selectedInstrument.name.toUpperCase()+' · NECK / FIRST FIVE FRETS';
      host.innerHTML=wrap(title,svg,visualHeight);
      return;
    }
    const count=displayStrings.length,visualHeight=Math.max(100,count*10+28),left=35,right=475,top=14,bottom=visualHeight-14,spacing=(bottom-top)/Math.max(1,count-1);
    let svg='';
    displayStrings.forEach((st,i)=>{const y=count===1?(top+bottom)/2:top+i*spacing,open=st.i===active;svg+='<path d="M '+left+' '+y+' H '+right+'" stroke="'+(open?'#5be7d0':'#d5dce3')+'" stroke-width="'+(open?2.5:1.3)+'" stroke-linecap="round"/><text x="8" y="'+(y+3)+'" fill="'+(open?'#5be7d0':'#8493a5')+'" font-size="'+(count>8?7:10)+'">'+st.n+'</text>';});
    svg+='<rect x="'+left+'" y="10" width="'+(right-left)+'" height="'+(visualHeight-20)+'" rx="10" fill="none" stroke="#8796a6"/>';if(midi!==null)svg+='<circle cx="'+(left+(right-left)*(((midi%12)+12)%12/11))+'" cy="'+(top+bottom)/2+'" r="5" fill="#5be7d0"/>';
    host.innerHTML=wrap(selectedInstrument.name.toUpperCase()+' · STRINGS',svg,visualHeight);
  }
  async function stop(){
    active=false;
    if(wakeLock){try{await wakeLock.release();}catch{}wakeLock=null;}
    if(source){try{source.disconnect()}catch{}source=null;}
    if(stream){stream.getTracks().forEach(t=>t.stop());stream=null;}
    if(audioContext){await audioContext.close();audioContext=null;}
    analyser=null;pitchState=null;lastCents=null;harmonicFrequencies=Array(7).fill(null);start.textContent='TAP TO LISTEN';start.disabled=false;$('status').textContent='TAP THE SCREEN TO ENABLE THE MICROPHONE';updateInstrumentVisual(null,null);drawGauge();
    lastFrame=0;
  }
  // Browsers require a user gesture for microphone permission. Keep the tuner face clean
  // like Android; the first tap on the instrument or dial starts listening.
  const enableMicrophone=()=>{if(!active&&!start.disabled)start.click();};
  canvas.addEventListener('pointerdown',enableMicrophone);
  $('instrument-visual').addEventListener('pointerdown',enableMicrophone);
  start.addEventListener('click',async()=>{
    if(active){await stop();return;}
    start.disabled=true;$('status').textContent='Requesting microphone access…';stabilizer=new dsp.PitchStabilizer();
    try{
      const deviceId=$('input-device').value;stream=await navigator.mediaDevices.getUserMedia({audio:{...(deviceId?{deviceId:{exact:deviceId}}:{}),sampleRate:{ideal:48000},channelCount:{ideal:1},latency:{ideal:0.01},echoCancellation:false,noiseSuppression:false,autoGainControl:false},video:false});
      try{audioContext=new(window.AudioContext||window.webkitAudioContext)({sampleRate:48000,latencyHint:'interactive'});}catch{audioContext=new(window.AudioContext||window.webkitAudioContext)({latencyHint:'interactive'});}await audioContext.resume();
      detector=new dsp.YinPitchDetector(audioContext.sampleRate/4,selectedInstrument.minFundamentalHz,selectedInstrument.maxFundamentalHz);harmonicAnalyzer=new dsp.HarmonicAnalyzer(audioContext.sampleRate,selectedInstrument.harmonicCeilingHz);
      analyser=audioContext.createAnalyser();analyser.fftSize=8192;analyser.smoothingTimeConstant=0;
      source=audioContext.createMediaStreamSource(stream);source.connect(analyser);
      active=true;start.textContent='LISTENING';$('status').textContent='LISTENING';lastAnalysis=0;lastFrame=0;
      try{wakeLock=await navigator.wakeLock?.request('screen');wakeLock?.addEventListener('release',()=>{wakeLock=null;});}catch{wakeLock=null;}
      const devices=await navigator.mediaDevices.enumerateDevices().catch(()=>[]),select=$('input-device'),chosen=select.value;select.innerHTML='<option value="">System default</option>';devices.filter(d=>d.kind==='audioinput').forEach(d=>{const o=document.createElement('option');o.value=d.deviceId;o.textContent=d.label||'Microphone';select.append(o);});select.value=chosen;
    }catch(error){active=false;if(wakeLock){try{await wakeLock.release();}catch{}wakeLock=null;}$('status').textContent='Microphone unavailable: '+(error.message||error);start.textContent='TAP TO LISTEN';if(stream)stream.getTracks().forEach(t=>t.stop());stream=null;if(audioContext){try{await audioContext.close();}catch{}audioContext=null;}analyser=null;}
    finally{start.disabled=false;}
  });
  a4.addEventListener('input',()=>{$('a4-value').textContent=Number(a4.value).toFixed(1)+' Hz';$('a4-header').textContent='A4  '+Math.round(Number(a4.value))+' Hz';localStorage.setItem('a4',a4.value);});
  tolerance.addEventListener('input',()=>{$('tolerance-value').textContent=tolerance.value+'¢';localStorage.setItem('tolerance',tolerance.value);drawGauge();});
  window.addEventListener('resize',()=>{drawGauge();drawHistory();});
  settingsToggle.addEventListener('click',()=>{settingsPanel.hidden=!settingsPanel.hidden;});
  $('settings-tone').addEventListener('click',()=>{returnToSettings=true;$('settings-panel').hidden=true;$('tone-panel').hidden=false;stop();});
  document.querySelectorAll('[data-a4]').forEach(b=>b.addEventListener('click',()=>{a4.value=Math.max(400,Math.min(480,Number(a4.value)+Number(b.dataset.a4)));a4.dispatchEvent(new Event('input'));}));
  $('settings-close').addEventListener('click',()=>{settingsPanel.hidden=true;});
  $('history-clear').addEventListener('click',()=>{historyPoints=[];historyValues=[];drawHistory();});
  $('freeze').addEventListener('click',()=>{frozen=!frozen;$('freeze').textContent=frozen?'UNFREEZE':'FREEZE';$('freeze').classList.toggle('amber',frozen);});
  $('harmonic').addEventListener('click',()=>{harmonicMode=!harmonicMode;localStorage.setItem('harmonic_mode',String(harmonicMode));const b=$('harmonic');b.dataset.mode=harmonicMode?'harmonic':'normal';b.innerHTML='<i></i>'+(harmonicMode?'HARMONIC':'NORMAL');renderDiagnostics();});
  $('tone').addEventListener('click',()=>{returnToSettings=false;stop();$('tone-panel').hidden=false;});
  $('tone-close').addEventListener('click',async()=>{await stopTone();$('tone-panel').hidden=true;if(returnToSettings){$('settings-panel').hidden=false;returnToSettings=false;}if(!active)start.click();});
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
  async function stopTone(){toneOscillators.forEach(o=>{try{o.stop();}catch{}});toneOscillators=[];tonePlaying=false;$('tone-play').textContent='PLAY TONE';if(toneContext){try{await toneContext.close();}catch{}toneContext=null;}}
  $('tone-play').addEventListener('click',async()=>{if(tonePlaying){await stopTone();return;}toneContext=new(window.AudioContext||window.webkitAudioContext)();await toneContext.resume();const gain=toneContext.createGain();gain.gain.value=Number($('tone-volume').value)/100;gain.connect(toneContext.destination);toneContext.toneGain=gain;const osc=toneContext.createOscillator();osc.frequency.value=toneFrequency();osc.setPeriodicWave(buildToneWave(toneContext));osc.connect(gain);osc.start();toneOscillators=[osc];tonePlaying=true;$('tone-play').textContent='STOP TONE';});
  $('tone-self-test').addEventListener('click',()=>{const d=new dsp.YinPitchDetector(12000,20,5000),tests=[55,82.4069,110,220,440,880,1760];let failures=[],maxError=0;for(const hz of tests){const x=Float32Array.from({length:4096},(_,i)=>.75*Math.sin(2*Math.PI*hz*i/12000));const p=d.estimate(x);if(!p||!p.isUsable){failures.push(hz+'Hz:no lock');continue;}const cents=Math.abs(1200*Math.log2(p.frequencyHz/hz));maxError=Math.max(maxError,cents);if(cents>3)failures.push(hz+'Hz:'+cents.toFixed(1)+'¢');}const base=110,rich=Float32Array.from({length:4096},(_,i)=>{const p=2*Math.PI*base*i/12000;return .18*Math.sin(p)+.65*Math.sin(2*p)+.3*Math.sin(3*p);}),rp=d.estimate(rich);if(!rp||Math.abs(1200*Math.log2(rp.frequencyHz/base))>5)failures.push('harmonics:fundamental');$('tone-self-test-result').textContent=failures.length?'CHECK · '+failures.join(', '):'PASS · 8 tests · max error '+maxError.toFixed(2)+'¢';});
  setToneFrequency(440);
  instrumentSelect.addEventListener('change',e=>{selectedInstrument=getInstrumentById(e.target.value);selectedPresetId=selectedInstrument.presets[0].id;populateSelectors();});
  presetSelect.addEventListener('change',e=>{selectedPresetId=e.target.value;selectedPreset=getPresetById(selectedInstrument,selectedPresetId);populateSelectors();});
  ['sensitivity','density','damping'].forEach(id=>$(id).addEventListener('input',()=>{const v=$(id).value;$(id+'-value').textContent=id==='damping'?v+'%':id==='sensitivity'?v+'%':v;localStorage.setItem(id,v);drawGauge();}));
  temperament.addEventListener('change',()=>{localStorage.setItem('temperament',temperament.value);});
  if(navigator.mediaDevices?.enumerateDevices){navigator.mediaDevices.enumerateDevices().then(ds=>{const select=$('input-device');ds.filter(d=>d.kind==='audioinput').forEach(d=>{const o=document.createElement('option');o.value=d.deviceId;o.textContent=d.label||'Microphone';select.append(o);});select.value=localStorage.getItem('input_device')||'';}).catch(()=>{});}
  const inputPref=localStorage.getItem('input_device');if(inputPref)$('input-device').value=inputPref;
  $('input-device').addEventListener('change',()=>{localStorage.setItem('input_device',$('input-device').value);if(active)stop().then(()=>start.click());});
  $('input-refresh').disabled=!navigator.mediaDevices?.enumerateDevices;
  $('input-refresh').addEventListener('click',async()=>{if(!navigator.mediaDevices?.enumerateDevices)return;const select=$('input-device'),chosen=select.value,devices=await navigator.mediaDevices.enumerateDevices().catch(()=>[]);select.innerHTML='<option value="">System default</option>';devices.filter(d=>d.kind==='audioinput').forEach(d=>{const o=document.createElement('option');o.value=d.deviceId;o.textContent=d.label||'Microphone';select.append(o);});select.value=chosen;});
  document.addEventListener('visibilitychange',async()=>{if(active&&document.visibilityState==='visible'&&!wakeLock){try{wakeLock=await navigator.wakeLock?.request('screen');wakeLock?.addEventListener('release',()=>{wakeLock=null;});}catch{wakeLock=null;}}});
  const harmonicButton=$('harmonic');harmonicButton.dataset.mode=harmonicMode?'harmonic':'normal';harmonicButton.innerHTML='<i></i>'+(harmonicMode?'HARMONIC':'NORMAL');
  let deferredInstallPrompt=null;
  const installButton=$('install-app');
  if(installButton){
    window.addEventListener('beforeinstallprompt',event=>{event.preventDefault();deferredInstallPrompt=event;installButton.hidden=false;});
    installButton.addEventListener('click',async()=>{
      if(!deferredInstallPrompt)return;
      deferredInstallPrompt.prompt();
      await deferredInstallPrompt.userChoice;
      deferredInstallPrompt=null;
      installButton.hidden=true;
    });
    window.addEventListener('appinstalled',()=>{deferredInstallPrompt=null;installButton.hidden=true;});
  }
  if('serviceWorker'in navigator&&location.protocol.startsWith('http'))window.addEventListener('load',()=>navigator.serviceWorker.register('./sw.js',{updateViaCache:'none'}).then(registration=>registration.update()).catch(()=>{}));
  if(!navigator.mediaDevices?.getUserMedia){start.disabled=true;$('status').textContent='Microphone input requires HTTPS and a supported browser.';}
  populateSelectors();
  $('a4-value').textContent=Number(a4.value).toFixed(1)+' Hz';$('a4-header').textContent='A4  '+Math.round(Number(a4.value))+' Hz';$('tolerance-value').textContent=tolerance.value+'¢';
  drawGauge();drawHistory();render(performance.now());
})();