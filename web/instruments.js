/* Browser-port mirror of InstrumentCatalog.kt and TuningTemperament.kt.
 * Keep IDs, preset order, note strings, and frequency ranges in sync with Android.
 */
(() => {
  const p=(id,name,strings)=>({id,name,strings});
  const profiles=[
    {id:"armenian_duduk",name:"Armenian Duduk",subOptionLabel:"Instrument key",guidanceLabel:"KEY REFERENCE NOTE",presets:[p("a","A (traditional)",["A3"]),p("bb","B♭",["Bb3"]),p("b","B",["B3"]),p("c","C",["C4"]),p("d","D",["D4"]),p("e","E",["E4"]),p("f","F",["F4"]),p("g","G",["G4"])]},
    {id:"bulgarian_kaval",name:"Bulgarian Kaval",subOptionLabel:"Instrument key",guidanceLabel:"LOWEST NOTE",presets:[p("d","D (standard)",["D4"]),p("c","C",["C4"]),p("bb","B♭",["Bb3"]),p("a","A",["A3"])]},
    {id:"guitar",name:"Guitar",subOptionLabel:"Tuning preset",presets:[p("standard","Standard E",["E2","A2","D3","G3","B3","E4"]),p("drop_d","Drop D",["D2","A2","D3","G3","B3","E4"]),p("dadgad","DADGAD",["D2","A2","D3","G3","A3","D4"]),p("open_g","Open G",["D2","G2","D3","G3","B3","D4"]),p("open_d","Open D",["D2","A2","D3","F#3","A3","D4"]),p("half_step_down","Half-step down",["Eb2","Ab2","Db3","Gb3","Bb3","Eb4"]),p("whole_step_down","Whole-step down",["D2","G2","C3","F3","A3","D4"])]},
    {id:"piano",name:"Piano",subOptionLabel:"Keyboard range",guidanceLabel:"PIANO NOTE",presets:[p("full_88","Full 88-key range (A0–C8)",Array.from({length:88},(_,i)=>{const n=i+21;return ["C","C#","D","D#","E","F","F#","G","G#","A","A#","B"][n%12]+(Math.floor(n/12)-1)}))]},
    {id:"turkish_ney",name:"Turkish Ney",subOptionLabel:"Ney type",guidanceLabel:"DÜGÂH REFERENCE NOTE",presets:[p("davud_bolahenk_mabeyni","Davud–Bolahenk Mabeyni (F)",["F3"]),p("davud","Davud (F♯)",["F#3"]),p("shah","Şah (G)",["G3"]),p("shah_mansur_mabeyni","Şah–Mansur Mabeyni (G♯)",["G#3"]),p("mansur","Mansur (A, standard)",["A3"]),p("mansur_kiz_mabeyni","Mansur–Kız Mabeyni (B♭)",["Bb3"]),p("kiz","Kız (B)",["B3"]),p("yildiz","Yıldız (C)",["C4"]),p("mustahsen","Müstahsen (C♯)",["C#4"]),p("supurde","Süpürde (D)",["D4"]),p("supurde_bolahenk_mabeyni","Süpürde–Bolahenk Mabeyni (E♭)",["Eb4"]),p("bolahenk_nisfiye","Bolahenk Nısfiye (E)",["E4"])]},
    {id:"turkish_oud",name:"Turkish Oud",subOptionLabel:"Tuning preset",presets:[p("bolahenk","Bolahenk (standard Turkish)",["C#2","F#2","B2","E3","A3","D4"])]},
    {id:"banjo",name:"Banjo",subOptionLabel:"Tuning preset",presets:[p("five_string_open_g","5-string Open G",["G4","D3","G3","B3","D4"]),p("five_string_double_c","5-string Double C",["G4","C3","G3","C4","D4"]),p("five_string_sawmill","5-string Sawmill (G modal)",["G4","D3","G3","C4","D4"]),p("tenor_cgda","Tenor CGDA",["C3","G3","D4","A4"]),p("irish_gdae","Irish GDAE",["G2","D3","A3","E4"])]},
    {id:"bass_guitar",name:"Bass Guitar",subOptionLabel:"Tuning preset",presets:[p("four_string_standard","4-string Standard",["E1","A1","D2","G2"]),p("four_string_drop_d","4-string Drop D",["D1","A1","D2","G2"]),p("five_string_standard","5-string Standard (Low B)",["B0","E1","A1","D2","G2"]),p("six_string_standard","6-string Standard",["B0","E1","A1","D2","G2","C3"])]},
    {id:"cello",name:"Cello",subOptionLabel:"Tuning preset",presets:[p("standard","Standard (C–G–D–A)",["C2","G2","D3","A3"])]},
    {id:"flute",name:"Flute",subOptionLabel:"Reference note",guidanceLabel:"CONCERT PITCH REFERENCE",presets:[p("a4","Concert A4 (440 Hz)",["A4"]),p("a3","Lower A3 reference",["A3"]),p("c4","Low C4 reference",["C4"])]},
    {id:"mandolin",name:"Mandolin",subOptionLabel:"Tuning preset",presets:[p("standard","Standard G–D–A–E",["G3","D4","A4","E5"]),p("cross_g","Cross G",["G3","D4","G4","D5"])]},
    {id:"viola",name:"Viola",subOptionLabel:"Tuning preset",presets:[p("standard","Standard C–G–D–A",["C3","G3","D4","A4"])]},
    {id:"violin",name:"Violin",subOptionLabel:"Tuning preset",presets:[p("standard","Standard G–D–A–E",["G3","D4","A4","E5"])]}
  ];
  const ranges={armenian_duduk:[100,1000,8000],bulgarian_kaval:[73,1500,8000],banjo:[73,1400,8000],bass_guitar:[25,600,4000],cello:[65,1200,8000],flute:[250,2500,10000],guitar:[40,1500,8000],mandolin:[190,1400,8000],piano:[27.5,4200,12000],turkish_ney:[80,1600,10000],turkish_oud:[65,1200,8000],viola:[130,1200,8000],violin:[190,2800,10000]};
  profiles.forEach(x=>{const r=ranges[x.id]||[25,5000,12000];[x.minFundamentalHz,x.maxFundamentalHz,x.harmonicCeilingHz]=r;});
  profiles.sort((a,b)=>a.name.localeCompare(b.name));
  const offsets={
    equal:[0,0,0,0,0,0,0,0,0,0,0,0],
    just_c:[0,-13.686,3.910,-9.775,15.641,-1.955,-15.641,1.955,-11.731,13.686,-3.910,17.596],
    pythagorean_c:[0,13.686,3.910,17.596,-5.865,7.820,-9.776,1.955,15.641,-1.955,11.731,-5.865]
  };
  const temperamentNames={equal:"Equal temperament",just_c:"Just intonation (C major)",pythagorean_c:"Pythagorean (C)"};
  const api={
    instruments:profiles,temperaments:temperamentNames,
    instrument(id){return profiles.find(x=>x.id===id)||profiles[0];},
    preset(instrument,id){return instrument.presets.find(x=>x.id===id)||instrument.presets[0];},
    parseNote(note){const m=/^([A-G])(#|b)?(-?\\d+)$/.exec(String(note).replace("♯","#").replace("♭","b"));if(!m)return null;const sem={C:0,D:2,E:4,F:5,G:7,A:9,B:11};return (Number(m[3])+1)*12+sem[m[1]]+(m[2]==="#"?1:m[2]==="b"?-1:0);},
    targetFrequency(referenceHz,midi,temperament="equal"){const o=offsets[temperament]||offsets.equal;return referenceHz*Math.pow(2,(midi-69)/12+(o[((midi%12)+12)%12]-o[9])/1200);},
    noteName(midi){return ["C","C♯","D","D♯","E","F","F♯","G","G♯","A","A♯","B"][((midi%12)+12)%12]+(Math.floor(midi/12)-1);},
    fretboardModel(strings,detectedMidi,activeIndex=null){
      return strings.map((note,index)=>({note,index,midi:this.parseNote(note)}))
        .filter(x=>x.midi!==null)
        .sort((a,b)=>b.midi-a.midi)
        .map(x=>({n:x.note,i:x.index,m:x.midi,open:x.index===activeIndex,
          fret:Number.isInteger(detectedMidi)&&detectedMidi>=x.midi&&detectedMidi-x.midi<=5?detectedMidi-x.midi:null}));
    }
  };
  window.StrobinskiCatalog=Object.freeze(api);
})();