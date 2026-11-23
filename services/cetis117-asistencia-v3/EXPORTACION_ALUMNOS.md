# Exportar alumnos para actualizar la plantilla XLSM

## Servicio

`GET /api/alumnos/exportar`

Requiere `X-Codigo-Sistema` con el codigoHash de un usuario activo del sistema.
No acepta codigos de tutor. Devuelve un archivo `alumnos_CETis117.csv`, con
Content-Type text/csv;charset=UTF-8 y Cache-Control no-store.

Incluye todos los documentos de alumnos, tanto activos como inactivos, ordenados
numericamente por idAlumno. No modifica Firestore. Una coleccion vacia devuelve
un CSV con encabezados. No crea registros ni genera IDs/codigos faltantes:
exporta los valores almacenados y utiliza el ID del documento si falta idAlumno.

## Columnas y compatibilidad

Mismas 16 columnas y orden que `data/alumnos_CETis117.csv`:

```csv
idAlumno,nombre,apellidoPaterno,apellidoMaterno,idGrupo,fingerprintId,iniciales,codigoTutorHash,tutor.nombre,tutor.parentesco,tutor.telefono,tutor.telefonoAlternativo,tutor.correo,activo,fechaRegistro,fechaActualizacion
```

- UTF-8 con BOM para reconocimiento de acentos en Excel.
- Delimitado por comas, con escape CSV de comas, saltos de linea y comillas.
- idGrupo es la clave de Firestore, no el nombre mostrado en la hoja Alumnos.
- Tutor se obtiene del mapa anidado y se exporta en columnas tutor.*.
- Fechas en `yyyy-MM-dd HH:mm:ss`, zona America/Mexico_City.
- Campos ausentes quedan vacios; activo conserva true/false cuando existe.
- No incluye datos biometricos ni bitacora de asistencia.

## Descargar con PowerShell

```powershell
$base = 'http://localhost:8080'
# Una vez desplegado el nuevo servicio:
# $base = 'https://zdregistroalumnos-482614074090.us-central1.run.app'
$codigo = Read-Host 'Codigo de usuario del sistema'
Invoke-WebRequest -Uri "$base/api/alumnos/exportar" `
  -Headers @{ 'X-Codigo-Sistema' = $codigo } `
  -OutFile 'C:\ZONAD\zdRegistroAlumnos\data\alumnos_exportados_CETis117.csv'
```

El nombre de salida diferente evita sobrescribir el CSV de ejemplo.
En Postman: metodo GET, encabezado X-Codigo-Sistema y guardar la respuesta
como archivo (Send and Download / Save response). No enviar multipart ni JSON.

## Carga posterior en XLSM

Este cambio implementa el servicio de descarga; no modifica el archivo XLSM
ni incorpora todavia un boton/macro de importacion.

Para la futura macro o carga de Excel:

1. Hacer copia del XLSM antes de actualizarlo.
2. Leer CSV como UTF-8 delimitado por comas, respetando campos entrecomillados.
3. Importar IDs, codigoTutorHash y telefonos como TEXTO para conservar ceros
   iniciales. No basta abrir con doble clic si Excel convierte estos valores.
4. Buscar por idAlumno: actualizar filas existentes y agregar nuevas sin
   generar otro ID, codigo de tutor ni fingerprintId.
5. Convertir idGrupo al nombre mediante la hoja Grupos, porque la hoja Alumnos
   muestra nombre de grupo, aunque el CSV intercambia la clave numerica.
6. Si aparece un grupo que no existe en la plantilla, actualizar primero el
   catalogo de grupos. No asignar silenciosamente otro grupo.
7. Conservar las macros y formulas de la plantilla y guardar como XLSM.

Los datos exportados incluyen informacion de contacto y codigo de acceso del
tutor: entregar el archivo solo al personal del sistema. Al volver a importar
este CSV al backend aplican todas las validaciones existentes; registros
historicos incompletos pueden necesitar correccion. La exportacion no corrige
esos datos automaticamente.

## Verificacion y despliegue

Pruebas con Firestore simulado, sin leer datos reales: autenticacion, CSV vacio,
orden numerico, tutor anidado, acentos, comillas/comas, ceros iniciales, fechas,
alumnos inactivos y cabeceras de descarga. Ejecutar `mvn test`.
Requiere desplegar el backend para utilizar la ruta nueva desde Cloud Run.
