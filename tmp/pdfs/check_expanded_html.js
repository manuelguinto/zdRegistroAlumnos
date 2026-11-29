const fs=require('fs');const s=fs.readFileSync('documentacion/cetis117/Manual_Operacion_CAE_Version_2_0.html','utf8');
const sections=(s.match(/<section\b/g)||[]).length, closes=(s.match(/<\/section>/g)||[]).length;
const ids=[...s.matchAll(/id="([^"]+)"/g)].map(m=>m[1]);const dup=ids.filter((x,i)=>ids.indexOf(x)!==i);
console.log({sections,sectionClosings:closes,duplicateIds:dup,embeddedImages:(s.match(/data:image\/png;base64,/g)||[]).length,externalStyles:s.includes('<link rel='),externalScripts:s.includes('<script src=')});
