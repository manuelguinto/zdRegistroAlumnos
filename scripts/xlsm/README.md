# Importacion CSV de alumnos en la plantilla

## Horarios de entrada y salida

Las macros `HorariosGruposCSV.bas` y `ImportarGruposCSV.bas` están incorporadas
en `data/Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm`. El botón de generación
exporta una fila por grupo/tipo (ENTRADA o SALIDA); el botón de importación
acepta ambos tipos y mantiene horarios de un tipo que no venga en el CSV.
Agrega `Hora Entrada` en Grupos!F y `TipoEntrada` en Grupos-Horarios!I cuando
la tabla aún usa el formato anterior.

Para instalar los módulos después de restaurar una copia previa, cierra el
libro y ejecuta desde la raíz del repo:

```powershell
cscript.exe //nologo scripts/xlsm/install-horarios-grupos.vbs data/Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm
```

El instalador crea una copia de seguridad antes de sustituir los dos módulos
y actualizar las macros de los botones. Si Excel impide el acceso al proyecto
VBA, habilítalo de forma temporal para la instalación o importa manualmente
los archivos `.bas` con Alt+F11 > Archivo > Importar archivo.

## Estado de incorporacion

La macro ya se incorporo a `data/Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm`,
con boton **IMPORTAR ALUMNOS** en la hoja **Control** (resumen).
Se verifico en Excel con datos ficticios y comparando macros/datos originales.
Respaldo anterior: `data/Plantilla_Antes_Importacion_20261122_230813.xlsm`.
Excel requiere acceso al proyecto VBA para una instalacion programatica;
el instalador no cambia configuraciones de seguridad. Ya incorporada la macro,
se puede restaurar la opcion de confianza sin quitar la funcionalidad.

Una vez que el usuario permita acceso al modelo de objetos de VBA, el agente
puede ejecutar:

```powershell
cscript.exe //nologo scripts/xlsm/install-import.vbs C:\ZONAD\zdRegistroAlumnos\data\Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm
```

El instalador crea copia de respaldo antes de editar, conserva los modulos
existentes y agrega el boton IMPORTAR ALUMNOS en la hoja Control.
Si ya existe el modulo, se detiene para no reemplazar cambios sin revisarlos.
Despues de incorporar la macro se puede restaurar la opcion de confianza.

Alternativa manual: con la plantilla abierta, Alt+F11, Archivo > Importar
archivo, seleccionar ImportarAlumnosCSV.bas. Volver a Excel, Alt+F8 y ejecutar
ImportarCSVAlumnos. Esto no requiere acceso programatico al proyecto VBA.
El boton se puede asignar manualmente a ImportarCSVAlumnos.

## Comportamiento

- Lee UTF-8 con o sin BOM y CSV separado por comas, incluidas comillas escapadas,
  comas y saltos de linea dentro de campos entrecomillados.
- Requiere las 16 columnas del servicio GET /api/alumnos/exportar.
- Valida todo antes de escribir. Registra errores de todas las filas en
  un archivo junto al CSV con extension adicional .errores.txt.
- Actualiza alumnos por idAlumno. Deja primero TODOS los alumnos del CSV,
  en el mismo orden del archivo. Luego conserva las filas exclusivas de Excel,
  respetando su orden anterior, incluso capturas pendientes sin ID.
- No elimina alumnos locales ausentes del CSV ni filas locales pendientes sin ID.
- No genera IDs, iniciales, codigo de tutor ni huellas nuevos.
- Busca idGrupo en la hoja Grupos y escribe su nombre en la columna Grupo.
  Si falta un grupo, rechaza la importacion completa hasta corregir el catalogo.
- Conserva como texto IDs, codigos y telefonos, incluyendo ceros iniciales.
- Respeta activo=true/false; fechas del CSV en yyyy-mm-dd hh:mm:ss.
- Mantiene tblAlumnos, amplia la tabla si hace falta y no toca las otras macros.
- Crea respaldo del XLSM antes de aplicar datos; no guarda automaticamente
  los datos importados. El usuario debe revisar y guardar el libro.

No se implemento la alternativa destructiva de vaciar la plantilla porque
si fue posible combinar los registros conservando los alumnos locales.
Si falta un grupo o hay un error, no modifica datos y genera un reporte junto
al CSV. Corregir el catalogo/datos y reintentar.

Pruebas ejecutadas: parser CSV con comas/comillas/saltos de linea, errores
estructurales y ceros iniciales; integracion en Excel con actualizacion,
orden de filas, locales sin ID, grupos, fechas, activo=false, ampliacion de
tabla, reimportacion sin duplicados y validacion sin escrituras ante fallo.
Se compararon los modulos anteriores y las hojas Alumnos/Grupos con respaldo
y se reviso visualmente el nuevo boton.

El modulo usa ADODB.Stream y Scripting.Dictionary mediante late binding:
no necesita referencias adicionales marcadas en VBA. Es para Excel de Windows.
La validacion estricta puede rechazar historicos incompletos exportados por
el servicio; debe corregirse el dato de origen, no regenerar IDs/codigos.
