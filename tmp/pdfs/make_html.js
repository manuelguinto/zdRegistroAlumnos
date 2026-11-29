const fs=require('fs');
const path=require('path');
const dir='tmp/pdfs/previews';
const out='documentacion/cetis117/Manual_Operacion_CAE_Version_2_0.html';
const files=fs.readdirSync(dir).filter(f=>/^pagina_\d{2}\.png$/.test(f)).sort();
if(files.length!==17)throw new Error('Se esperaban 17 páginas y se encontraron '+files.length);
const toc=['Portada','Índice del manual','Hoja de revisiones','Acceso al portal','Portal de padres y tutores','Portal de administradores','Consulta de alumnos','Registro de grupos y alumnos','Plantilla XLSM: Grupos','Plantilla XLSM: Alumnos','Plantilla XLSM: Grupos-Horarios','Flujo de importación CSV','Autorizaciones','Suspensiones','Monitoreo','Usuarios del sistema','Referencia rápida'];
const nav=files.map((f,i)=>`<a href="#pagina-${i+1}">${String(i+1).padStart(2,'0')} · ${toc[i]}</a>`).join('\n');
const pages=files.map((f,i)=>{const b64=fs.readFileSync(path.join(dir,f)).toString('base64');return `<section class="page" id="pagina-${i+1}" aria-label="${toc[i]}"><img src="data:image/png;base64,${b64}" alt="Página ${i+1} de 17: ${toc[i]}" width="2480" height="3508" loading="${i<2?'eager':'lazy'}"></section>`}).join('\n');
const html=`<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="description" content="Manual de operación CAE v2.0: portal para familias, portal administrativo y carga masiva con plantilla XLSM.">
<title>CAE - Control de Asistencia Escolar | Manual de operación v2.0</title>
<style>
:root{color-scheme:light;--wine:#8e1d31;--gold:#d5a13f;--cream:#f7f2e8;--ink:#272226;--muted:#746c6c}
*{box-sizing:border-box}html{scroll-behavior:smooth}body{margin:0;background:#ebe7e1;color:var(--ink);font:16px/1.5 Arial,Helvetica,sans-serif}
header{position:sticky;top:0;z-index:2;background:#fff;border-bottom:4px solid var(--gold);box-shadow:0 2px 10px #0002;padding:12px clamp(16px,4vw,48px)}
.brand{display:flex;align-items:center;justify-content:space-between;gap:20px;max-width:1240px;margin:auto}.brand strong{color:var(--wine);font-size:1.1rem}.brand small{display:block;color:var(--muted)}
main{max-width:1240px;margin:22px auto;padding:0 16px 48px}.intro{background:white;border-radius:16px;padding:20px 24px;margin-bottom:18px}.intro h1{font-size:1.5rem;color:var(--wine);margin:0 0 4px}.intro p{margin:4px 0;color:var(--muted)}
nav{display:flex;flex-wrap:wrap;gap:8px;margin-top:14px}nav a{color:var(--wine);text-decoration:none;border:1px solid #e7d6c2;background:#fff;border-radius:8px;padding:6px 10px;font-size:.88rem}nav a:hover,nav a:focus{background:var(--wine);color:#fff}
.page{margin:20px auto;background:white;box-shadow:0 5px 20px #0002;line-height:0;scroll-margin-top:92px}.page img{display:block;width:100%;height:auto}
footer{text-align:center;color:var(--muted);padding:20px;font-size:.85rem}
@media(max-width:640px){.brand{align-items:flex-start;flex-direction:column;gap:2px}header{position:static}main{margin-top:12px}.intro{padding:16px}.page{margin:12px auto;box-shadow:0 2px 9px #0002}}
@media print{@page{size:A4;margin:0}body{background:#fff}.intro,header,footer{display:none}main{max-width:none;margin:0;padding:0}.page{margin:0;box-shadow:none;break-after:page;page-break-after:always}.page img{width:210mm;height:297mm;object-fit:fill}}
</style>
</head>
<body>
<header><div class="brand"><div><strong>CAE - Control de Asistencia Escolar</strong><small>Manual de operación · Versión 2.0 · 29 de noviembre de 2026</small></div><div><a href="#inicio" style="color:var(--wine)">Volver al inicio</a></div></div></header>
<main id="inicio"><section class="intro"><h1>Manual de operación CAE · v2.0</h1><p>Portal para padres y tutores, portal administrativo y carga masiva mediante plantilla XLSM.</p><p>Portal: <a href="https://zdcontrolasistencia.web.app/">https://zdcontrolasistencia.web.app/</a></p><nav aria-label="Índice de páginas">${nav}</nav></section>
${pages}
</main><footer>CAE - Control de Asistencia Escolar · Edición 2.0 · Capturas ilustrativas con datos ficticios.</footer>
</body></html>`;
fs.writeFileSync(out,html,'utf8');
console.log(JSON.stringify({path:out,pages:files.length,bytes:Buffer.byteLength(html),externalDependencies:false}));
