/* Local custom instrument definitions for the browser edition. */
(() => {
  const KEY='strobinski_custom_instruments';
  const notePattern=/^[A-G](?:#|b|♯|♭)?-?\d+$/;
  const validNote=value=>{
    const note=String(value??'').trim().replace('♯','#').replace('♭','b');
    if(!notePattern.test(note))return null;
    const m=/^([A-G])([#b])?(-?\d+)$/.exec(note),semitones={C:0,D:2,E:4,F:5,G:7,A:9,B:11};
    const midi=(Number(m[3])+1)*12+semitones[m[1]]+(m[2]==='#'?1:m[2]==='b'?-1:0);
    return midi>=0&&midi<=127?note:null;
  };
  const parseNotes=value=>String(value??'').trim().replace(/,/g,' ').split(/\s+/).filter(Boolean).map(validNote);
  const read=storage=>{try{const v=JSON.parse(storage.getItem(KEY)||'[]');return Array.isArray(v)?v:[];}catch{return [];}};
  function validate(input){
    const name=String(input.name??'').trim();
    if(!name||name.length>40)throw Error('Instrument name must be 1–40 characters.');
    const kind=input.kind==='wind'?'wind':'strings';
    if(kind==='strings'){
      const notes=parseNotes(input.strings);
      if(notes.length<1||notes.length>12||notes.some(x=>!x))throw Error('Enter 1–12 valid open-string notes, one per string.');
      return {name,kind,fretted:Boolean(input.fretted),strings:notes,holeCount:0,patterns:[]};
    }
    const holeCount=Number(input.holeCount);
    if(!Number.isInteger(holeCount)||holeCount<0||holeCount>24)throw Error('Hole count must be from 0 to 24.');
    const patterns=[];
    const lines=String(input.patterns??'').split(/\r?\n/).map(x=>x.trim()).filter(Boolean);
    for(const line of lines){
      const match=/^([A-G](?:#|b|♯|♭)?-?\d+)\s*[:=]\s*([OCH]*)$/i.exec(line);
      if(!match)throw Error('Use one fingering per line, for example C4: CCCCCO. States are O=open, C=covered, H=half.');
      const note=validNote(match[1]);
      if(!note)throw Error('A fingering contains an invalid note.');
      const states=match[2].toUpperCase();
      if(states.length!==holeCount)throw Error(note+' needs exactly '+holeCount+' hole states.');
      if(patterns.some(x=>x.note===note))throw Error('Each note may have only one fingering pattern.');
      patterns.push({note,holes:states});
    }
    if(!patterns.length)throw Error('Add at least one note and fingering pattern.');
    return {name,kind,holeCount,patterns,strings:patterns.map(x=>x.note),fretted:false};
  }
  function createStore(storage){
    return {
      list(){return read(storage).filter(x=>x&&typeof x.id==='string'&&typeof x.name==='string'&&['strings','wind'].includes(x.kind));},
      save(input){
        const clean=validate(input),items=read(storage),id=input.id||'custom-instrument-'+Date.now();
        const record={...clean,id,customInstrument:true,minFundamentalHz:25,maxFundamentalHz:5000,harmonicCeilingHz:12000,subOptionLabel:clean.kind==='strings'?'Tuning preset':'Fingering patterns',guidanceLabel:clean.kind==='wind'?'CUSTOM FINGERING':'OPEN STRINGS',presets:[{id:'custom-default',name:clean.kind==='wind'?'Custom fingering set':'Custom open-string tuning',strings:clean.strings}]};
        const at=items.findIndex(x=>x.id===id);if(at<0)items.push(record);else items[at]=record;
        storage.setItem(KEY,JSON.stringify(items));return record;
      },
      remove(id){storage.setItem(KEY,JSON.stringify(read(storage).filter(x=>x.id!==id)));}
    };
  }
  window.StrobinskiCustomInstruments=Object.freeze({createStore,validate});
})();