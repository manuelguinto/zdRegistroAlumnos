const fs=require('fs');
const p='documentacion/cetis117/Manual_Operacion_CAE_Version_2_0.html';
let s=fs.readFileSync(p,'utf8');
s=s.replace('padding:8px max(18px,calc((100% - 1120px)/2);','padding:8px max(18px,calc((100% - 1120px)/2));');
fs.writeFileSync(p,s,'utf8');
console.log({bytes:Buffer.byteLength(s),embeddedLogos:s.split('data:image/png;base64,').length-1,hasExternalCss:s.includes('<link rel='),hasExternalScripts:s.includes('<script src=')});
