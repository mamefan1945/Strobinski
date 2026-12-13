
/* Offline transcription of the approved Zhivko Vasilev D-kaval chart.
 * Each code stores seven front-hole states top-to-bottom, then rear thumb:
 * O=open, H=half, C=covered, S=covered support (an existing front hole).
 */
(() => {
 const rows=[
 ["D4","Low","CCCCCCCC"],["D#4","Low","CCCCCC HC"],["E4","Low","CCCCCCOC"],["F4","Low","CCCCCOOC"],["F#4","Low","CCCCOOOC"],["G4","Low","CCCOOOSC"],["G#4","Low","CCOOOOSC"],["A4","Low","COOOOOSC"],["A#4","Low","OSOOOOSC"],["B4","Low","CCCCCCSO"],["C5","Low","OOSOOOSO"],
 ["D5","Low-mid","CCCCCCCC"],["D#5","Low-mid","CCCCCC HC"],["E5","Low-mid","CCCCCCOC"],["F5","Low-mid","CCCCCOOC"],["F#5","Low-mid","CCCCOOOC"],["G5","Low-mid","CCCOOOSC"],["G#5","Low-mid","CCOOOOSC"],["A5","Low-mid","COOOOOSC"],["A#5","Low-mid","OCOOOOSC"],
 ["A5","High-mid","CCCCCCCC"],["A#5","High-mid","CCCCCC HC"],["B5","High-mid","CCCCCCOC"],["C6","High-mid","CCCCCOOC"],["C#6","High-mid","CCCCOOOC"],["D6","High-mid","CCCOOOSC"],["D#6","High-mid","CCOOOOSC"],["E6","High-mid","COOOOOSC"],["F6","High-mid","OSOOOOSC"],["F#6","High-mid","COOOOOSO"],
 ["F#6","High","CCCCOOCC"],["G6","High","CCCOOOCC"],["G#6","High","CCOOO OCC"],["A6","High","COOOOOCC"],["A#6","High","COCCOOCC"],["B6","High","OCCOOOCC"],["C7","High","CCCCCCOC"],["C#7","High","CCOCCOOC"]
 ];
 const entries=rows.map(([note,register,raw])=>({note,register,holes:raw.split(" ").join("")})).map(x=>{if(x.holes.length!==8||!/^[OHCS]{7}[OHC]$/.test(x.holes))throw Error("Invalid D-kaval fingering "+x.note+" "+x.register+" "+x.holes);return x;});
 window.StrobinskiFingerings={dKaval:entries,find(note){return entries.filter(x=>x.note===String(note).replace("♯","#").replace("♭","b"));}};
})();