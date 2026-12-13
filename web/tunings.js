/* User-defined instrument tunings. Stored locally; never uploaded. */
(() => {
  const KEY='strobinski_custom_tunings';
  const notePattern=/^[A-G](?:#|b|♯|♭)?-?\d+$/;
  function validNotes(value){
    const notes=String(value??'').trim().replace(/,/g,' ').split(/\s+/).filter(Boolean);
    if(notes.length<1||notes.length>12||notes.some(n=>!notePattern.test(n)))return null;
    const normalized=notes.map(n=>n.replace('♯','#').replace('♭','b'));
    const semitones={C:0,D:2,E:4,F:5,G:7,A:9,B:11};
    for(const note of normalized){
      const match=/^([A-G])([#b])?(-?\d+)$/.exec(note);
      const midi=(Number(match[3])+1)*12+semitones[match[1]]+(match[2]==='#'?1:match[2]==='b'?-1:0);
      if(midi<0||midi>127)return null;
    }
    return normalized;
  }
  function read(storage){
    try{
      const parsed=JSON.parse(storage.getItem(KEY)||'{}');
      return parsed&&typeof parsed==='object'&&!Array.isArray(parsed)?parsed:{};
    }catch{return {};}
  }
  function createStore(storage){
    return {
      list(instrumentId){const data=read(storage),items=data[instrumentId];return Array.isArray(items)?items.filter(x=>x&&typeof x.id==='string'&&typeof x.name==='string'&&Array.isArray(x.strings)&&validNotes(x.strings.join(' '))):[];},
      save(instrumentId,{id,name,strings}){
        const cleanName=String(name??'').trim(),cleanStrings=validNotes(Array.isArray(strings)?strings.join(' '):strings);
        if(!cleanName||cleanName.length>32)throw new Error('Enter a name of 1–32 characters.');
        if(!cleanStrings)throw new Error('Enter 1–12 notes such as E2 A2 D3 G3 B3 E4. Use # or b for accidentals.');
        const data=read(storage),items=Array.isArray(data[instrumentId])?data[instrumentId].filter(x=>x&&typeof x.id==='string'):[];
        const key=id||'custom-'+Date.now(),record={id:key,name:cleanName,strings:cleanStrings,custom:true};
        const index=items.findIndex(x=>x.id===key);if(index<0)items.push(record);else items[index]=record;
        data[instrumentId]=items;storage.setItem(KEY,JSON.stringify(data));return record;
      },
      remove(instrumentId,id){
        const data=read(storage),items=Array.isArray(data[instrumentId])?data[instrumentId]:[];
        data[instrumentId]=items.filter(x=>x?.id!==id);storage.setItem(KEY,JSON.stringify(data));
      }
    };
  }
  window.StrobinskiTunings=Object.freeze({createStore,validNotes});
})();