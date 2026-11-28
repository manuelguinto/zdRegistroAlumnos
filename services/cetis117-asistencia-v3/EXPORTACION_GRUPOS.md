# Exportar grupos y horarios / refrescar XLSM

## Descarga

GET /api/grupos/exportar, con X-Codigo-Sistema de usuario activo del sistema.
Devuelve grupos_horarios_CETis117.csv, text/csv UTF-8 con BOM, sin cache.
Solo consulta Firestore; no modifica datos. Incluye grupos activos e inactivos,
ordenados numericamante por idGrupo, una fila por grupo.

```powershell
$base = 'https://zdregistroalumnos-482614074090.us-central1.run.app'
$codigo = Read-Host 'Codigo de sistema'
Invoke-WebRequest "$base/api/grupos/exportar" `
  -Headers @{ 'X-Codigo-Sistema' = $codigo } `
  -OutFile 'grupos_horarios_CETis117.csv'
```

En React: administracion > Exportar grupos y horarios CSV. No aparece en la
vista de tutores. Descarga con las credenciales de la sesion y no usa filtros
de la consulta de alumnos.

## Formato

```csv
idGrupo,nombre,horaSalida,activo,fechaCreacion,horario.lunes,horario.martes,horario.miercoles,horario.jueves,horario.viernes,horario.activo,horario.fechaRegistro
```

Mismo formato que ExportarCSVGruposConHorarios del modulo HorariosGruposCSV.
Se combina grupo con horarioGrupo por idGrupo. El horario default se exporta
tal como esta guardado, no se sustituye por la hora efectiva del dia actual.
Dias no configurados quedan vacios. Si no existe documento semanal, los siete
campos horario.* quedan vacios. Si existe configuracion inactiva, se exporta
con horario.activo=false, conservando sus dias para edicion posterior.
Si hay varios horarios activos para el mismo grupo, se informa error en lugar
de descargar una configuracion elegida arbitrariamente.
Las fechas se exportan yyyy-MM-dd HH:mm:ss, zona America/Mexico_City.

## Importar manualmente el modulo en Excel

Modulo nuevo: scripts/xlsm/ImportarGruposCSV.bas.
No reemplaza ni modifica los modulos anteriores y no se ha incorporado
automaticamente en el XLSM, por preferencia del usuario.

1. Abre data/Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm.
2. Alt+F11 > Archivo > Importar archivo > ImportarGruposCSV.bas.
3. En la hoja Control, agrega un boton de formulario con texto
   IMPORTAR GRUPOS Y HORARIOS y asigna ImportarCSVGruposYHorarios.
   Alternativamente Alt+F8 > ImportarCSVGruposYHorarios > Ejecutar.
4. Selecciona el CSV descargado desde React y revisa el resumen.
5. Guarda el libro como XLSM.

No es necesario habilitar acceso programatico a VBA para importar el modulo
manualmente. Las macros del libro deben poder ejecutarse segun las opciones
de confianza habituales del usuario.

## Reglas de refresco de la macro

- Exige las doce columnas anteriores, valida el CSV completo antes de escribir.
- Relaciona Grupos por idGrupo; se actualizan filas existentes.
- Coloca primero los grupos del CSV, en su mismo orden, y despues conserva
  los grupos exclusivos de Excel, incluso capturas sin ID.
- En Grupos-Horarios coloca primero la configuracion del CSV y luego las
  filas locales de grupos ausentes del archivo, conservando su orden.
- Los horarios de un grupo incluido en CSV se sustituyen por lo descargado:
  si no tiene configuracion semanal, se retiran sus horarios viejos de Excel.
  Esto no elimina ni modifica datos en Firestore.
- Valida nombres locales y del CSV para evitar duplicar nombres con IDs distintos.
- Respeta dias vacios (fallback al default), grupos y horarios inactivos,
  fechas, IDs de texto y nombres con comas/acentos.
- Crea respaldo Plantilla_Respaldo_Grupos_*.xlsm antes de escribir y restaura
  datos/formato si falla la aplicacion. No guarda automaticamente los datos
  importados: revisar y guardar el libro despues.
- Conserva formulas/formatos de filas locales, tablas y controles existentes;
  amplia tablas y ListaNombresGrupos si es necesario.
- Los errores de validacion se guardan en archivo CSV.errores.txt. No se
  borran grupos locales para resolver un error: se corrige y reintenta.
- No modifica la hoja Alumnos. Si se renombraron grupos, refrescar despues
  Alumnos con su CSV para actualizar los nombres de grupo de esa hoja.

Hojas esperadas: Grupos con tabla de cinco columnas A:E, encabezado fila 4;
Grupos-Horarios con tabla de ocho columnas A:H y encabezado fila 4.
La segunda hoja relaciona por nombre porque el diseño del XLSM no tiene idGrupo
en esa tabla. Debe mantenerse unico el nombre de cada grupo.

## Pruebas

Backend: CSV vacio, orden numerico, caracteres especiales, horarios parciales,
ausentes/inactivos, fechas, cabeceras de descarga y rechazo de codigos de tutor.
React: build de produccion.
Excel: modulo probado en libro ficticio con actualizaciones, grupos nuevos,
locales y pendientes, horarios, renombres, ampliacion de tablas/listas,
reimportacion sin duplicados y fallo sin cambios en ambas hojas.
No se realizaron altas ni borrados de prueba en Firestore real.
