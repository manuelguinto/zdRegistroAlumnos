const fs=require('fs'),p='tmp/pdfs/GenerateManual.java';let s=fs.readFileSync(p,'utf8');s=s.split('ðŸŽ“').join('ALUMNO').split('â˜‘').join('SI');fs.writeFileSync(p,s,'utf8');
