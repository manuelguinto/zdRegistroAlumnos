const fs=require('fs');
const p='tmp/pdfs/GenerateManual.java';
let s=fs.readFileSync(p,'utf8');
const pairs=[['Ã“N','ÓN'],['Ãš','Ú'],['MÃ“','MÓ'],['MIÃ‰','MIÉ'],['SITUACIÃ“N','SITUACIÓN'],['QUÃ‰','QUÉ'],['ACCIÃ“N','ACCIÓN'],['EDICIÃ“N','EDICIÓN'],['IMPORTACIÃ“N','IMPORTACIÓN'],['ÃšLTIMO','ÚLTIMO'],['MÃ“DULO','MÓDULO'],['Dise��o de pǭgina','Diseño de página'],['F��rmulas','Fórmulas'],['�����?o��  ','Microsoft Excel  |  '],['ǽ����  ','AVISO  '],['M��dulo','Módulo'],['validaci��n','validación'],['despuǸs','después'],['quǸ','qué']];
for(const [a,b] of pairs)s=s.split(a).join(b);
s=s.replace('Graphics2D g=fresh(width,height,new Color(0xf4f5f7));','Graphics2D g=b.createGraphics();g.setColor(new Color(0xf4f5f7));g.fillRect(0,0,width,height);');
fs.writeFileSync(p,s.replace(/^\uFEFF/,''),'utf8');
