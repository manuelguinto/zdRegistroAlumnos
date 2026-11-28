# Horarios de salida por dia de la semana

## Regla de negocio

Se usa la fecha del registro en America/Mexico_City:

1. Se busca configuracion activa en horarioGrupo por idGrupo (string).
2. De lunes a viernes, si el campo del dia tiene hora, se usa esa hora.
3. Dia vacio, sin documento, configuracion inactiva, sabado o domingo: se usa
   grupo.horaSalida. No se considera dia sin clases ni se bloquea por dia vacio.
4. Conserva tolerancia de salida, requiereAutorizacionSalida y prioridades
   de autorizacion GENERAL/ALUMNO/GRUPO existentes.

Ejemplo: grupo.horaSalida=14:00 y solo martes=17:00. Martes se permite salida
por horario a partir de 17:00 menos tolerancia. Los demas dias usan 14:00.
La autorizacion anticipada puede permitir salida antes; no se cambia su regla.

La validacion al escanear huella vive en AsistenciaService, no en la creacion
de autorizaciones. AsistenciaService y GrupoService usan HorarioGrupoService
para no mostrar un horario distinto del utilizado en el registro.

## Firestore

Coleccion horarioGrupo, un documento por grupo, con:

```json
{"idGrupo":"1","lunes":"","martes":"17:00","miercoles":"","jueves":"","viernes":"","activo":true}
```

fechaRegistro se guarda como Timestamp. Las escrituras nuevas usan ID del
documento igual al idGrupo. Si ya existe un documento con otro ID, como el
documento horarioGrupo de la captura, se actualiza ese documento por su campo
idGrupo. Se conserva fechaRegistro existente. Si hay varios activos para el
mismo grupo, se reporta error para no elegir arbitrariamente.
Los errores de lectura o horarios activos invalidos NO se convierten en un
fallback silencioso que pudiera adelantar una salida.

## API

GET /api/grupos/{idGrupo}/horarios, encabezado X-Codigo-Sistema de usuario activo.
Devuelve idGrupo, activo y lunes..viernes; sin configuracion: activo=false y
dias vacios. No crea documentos ni requiere indices compuestos.

```powershell
$base = 'http://localhost:8080'
$codigo = Read-Host 'Codigo de sistema'
Invoke-RestMethod "$base/api/grupos/1/horarios" -Headers @{ 'X-Codigo-Sistema' = $codigo }
```

Alta individual POST /api/grupos acepta horarios opcionales:

```json
{"nombre":"1 A","horaSalida":"14:00","horarios":{"lunes":"","martes":"17:00","miercoles":"","jueves":"","viernes":"","activo":true}}
```

Omitir horarios conserva comportamiento anterior. Los dias son opcionales;
un dia vacio utiliza el horario default, no una hora inventada.

## CSV de grupos en una sola fila por grupo

```csv
idGrupo,nombre,horaSalida,activo,fechaCreacion,horario.lunes,horario.martes,horario.miercoles,horario.jueves,horario.viernes,horario.activo,horario.fechaRegistro
1,1 A,14:00,true,,,17:00,,,,true,
```

POST /api/grupos/importar acepta estas columnas. Los CSV de cinco columnas
anteriores siguen funcionando. Si todos los campos semanales estan vacios,
no modifica el horario existente. Si se envia algun horario o horario.activo,
se reemplaza la semana completa: los dias vacios vuelven al default del grupo.
horario.activo=false deshabilita la configuracion y vuelve al horario default.
La fecha del CSV es informativa; el backend conserva/genera fechaRegistro.
Admite horas HH:mm y fracciones de dia de Excel, como el importador anterior.
Si existe un error en cualquier fila, no se escribe nada.

Grupo y su horario van en el mismo WriteBatch. Se cuentan ambas escrituras
para el limite de 400, evitando separar una pareja entre lotes. Los fallos
de infraestructura entre lotes siguen pudiendo dejar una importacion parcial.
No hay bloqueo global contra altas simultaneas con IDs explicitos; evitar
importaciones concurrentes de los mismos grupos.

## React

La consulta GET /api/alumnos/consulta incluye horariosGrupo con idGrupo,
nombreGrupo, horaSalidaDefault y la hora efectiva de lunes a viernes.
Se calcula con la misma regla de fallback y activo de HorarioGrupoService.
Se incluye para sistema y tutor, exclusivamente para los alumnos que su codigo
permite consultar; no se abre el endpoint administrativo a codigos de tutor.
La consulta reutiliza el resultado por grupo dentro de la misma peticion.
En el detalle del alumno se muestra encima de Informacion del tutor.
Si no hay hora configurada para un dia se muestra Sin configurar. Las salidas
anticipadas o generales siguen siendo independientes del horario habitual.

Alta de grupo conserva nombre y horaSalida. Boton Agregar horarios muestra
cinco campos time opcionales. Solo se envia horarios si se configura algun dia.
El modulo es exclusivo de usuarios de sistema. La alta masiva reconoce las
columnas nuevas sin exigir un segundo archivo.

## Excel: modulo para importar manualmente

Archivo scripts/xlsm/HorariosGruposCSV.bas. Respeta la preferencia del usuario
de incorporar el modulo manualmente; no modifica el XLSM automaticamente.

1. Abre tu XLSM, Alt+F11 > Archivo > Importar archivo y selecciona el .bas.
2. Vuelve a Control; clic derecho en el boton Generar CSV Grupos > Asignar macro.
3. Asigna ExportarCSVGruposConHorarios. Guarda el XLSM.
4. Completa IDs con el boton existente COMPLETAR DATOS antes de exportar.
5. El CSV resultante incluye horarios en la misma fila del grupo.

Lee Grupos (A=id, B=nombre, C=hora, D=activo, E=fecha) y Grupos-Horarios
(A=nombre, B..F=lunes..viernes, G=activo, H=fecha), datos desde fila 5.
Relaciona por nombre sin distinguir mayusculas, quitando espacios extremos.
No permite nombres/IDs duplicados, grupos semanales sin catalogar ni horas
invalidas. Una hoja Grupos-Horarios inexistente equivale a grupos sin horarios.
No modifica datos de las hojas ni fuerza activo=true en alumnos/grupos.
La horaSalida vacia de un grupo nuevo se exporta como 14:00.

ExportarCSVGruposConHorarios reemplaza la ACCION del boton; la macro anterior
se conserva, pero si se ejecuta directamente seguira exportando el formato viejo.

## Verificacion / alcance

Pruebas del backend: martes con override y resto de semana/default, inactivo,
dia vacio y fin de semana, hora invalida, documento existente con ID arbitrario,
CSV anterior/nuevo, horarios Excel, grupo+horario en mismo lote y validacion
sin escrituras, registro real de asistencia y estado de grupo con hora efectiva.
Prueba de macro en Excel con libro ficticio, sin tocar la plantilla real.
Compilacion React. No se modificaron datos reales de Firestore.
Requiere desplegar Cloud Run y Firebase Hosting; no se despliega por este cambio.

La limpieza antigua de catalogos no elimina horarioGrupo; si se reinician
IDs deben revisarse horarios existentes para no heredar configuraciones de
grupos anteriores. Esta tarea no ejecuta ni amplia borrados.
