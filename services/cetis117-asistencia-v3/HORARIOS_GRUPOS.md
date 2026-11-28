# Horarios de entrada y salida

## Datos de Firestore

`grupo.horarioEntrada` es la hora de entrada predeterminada; `grupo.horaSalida`
continua siendo la salida predeterminada. `horarioGrupo` tiene como máximo un
documento por grupo y tipo, con `tipoHorario` igual a `ENTRADA` o `SALIDA`,
`idGrupo`, lunes a viernes, `activo` y `fechaRegistro`. Los documentos antiguos
sin `tipoHorario` se leen como `SALIDA`.

Para cada dia hábil se usa el valor semanal si el horario de ese tipo esta
activo y ese dia tiene hora. Si no, se usa el campo predeterminado del grupo.
Fin de semana y dia vacío tambien usan el predeterminado. La hora de salida
mantiene las reglas de tolerancia y autorizaciones existentes.

## API administrativa

- `GET /api/grupos/{idGrupo}/horarios?tipoHorario=ENTRADA|SALIDA`
- `PUT /api/grupos/{idGrupo}/horarios` con encabezado `X-Codigo-Sistema` y JSON
  con `horarios` como una lista que contiene exactamente un horario ENTRADA y
  uno SALIDA. El servicio los guarda en un solo lote.
- `POST /api/grupos` acepta `horaEntrada`, `horaSalida`, y opcionalmente
  `tipoHorario` junto a `horarios` para guardar el horario semanal inicial.

El editor React está en **Registro de Alumnos > Horarios de grupo**. Al guardar,
crea o actualiza ambos documentos del grupo: ENTRADA arriba y SALIDA abajo; los
tipos son etiquetas de solo lectura. Los valores iniciales son 07:00 para
ENTRADA y 14:00 para SALIDA, de lunes a viernes. Al crear un grupo,
`horarioEntrada` también inicia en 07:00. La alta de grupo puede incluir las
dos semanas. Los horarios aparecen en la consulta del alumno.

## CSV, servicio y macro

El CSV exportado por React y por `HorariosGruposCSV.bas` usa una fila por
grupo/tipo de horario. Un grupo con ambas semanas configuradas aparecerá dos
veces; los campos predeterminados se repiten en las filas. Un grupo sin semana
configurada tiene una fila con `tipoHorario` vacío.

```csv
idGrupo,nombre,horaEntrada,horaSalida,activo,fechaCreacion,tipoHorario,horario.lunes,horario.martes,horario.miercoles,horario.jueves,horario.viernes,horario.activo,horario.fechaRegistro
1,Primero A,07:10,14:00,true,,ENTRADA,07:00,07:00,07:10,07:00,07:00,true,
1,Primero A,07:10,14:00,true,,SALIDA,14:00,14:00,14:10,14:00,14:00,true,
```

`POST /api/grupos/importar` permite IDs de grupo repetidos si cada fila tiene
un tipo diferente; rechaza un tipo repetido para el mismo grupo. CSV antiguos
sin `horaEntrada` o `tipoHorario` siguen aceptándose: horario sin tipo se toma
como SALIDA. Las celdas semanales vacías usan el predeterminado. Si toda la
semana y `horario.activo` están vacíos, la importación conserva la semana
existente. Para quitar una semana, envíe `horario.activo=false`.

En el XLSM, **Grupos** agrega `Hora Entrada` en F y **Grupos-Horarios** agrega
`TipoEntrada` en I. Los horarios semanales se capturan en filas separadas para
el mismo grupo y tipo ENTRADA/SALIDA. Las macros actualizadas están en
`data/Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm`; sus fuentes están en
`scripts/xlsm/HorariosGruposCSV.bas` y `scripts/xlsm/ImportarGruposCSV.bas`.
Si se restaura una plantilla anterior, `scripts/xlsm/install-horarios-grupos.vbs`
las reinstala y reasigna los botones. La importación genera respaldo XLSM
antes de actualizar las hojas.

## Retardos informativos

`GET /api/asistencia/retardos?fecha=YYYY-MM-DD` requiere `X-Codigo-Sistema`.
Compara cada entrada registrada ese día con la hora efectiva ENTRADA de su
grupo. Una entrada posterior a la hora programada se presenta como retardo,
con minutos completos de diferencia. No crea ni modifica registros, y no
infiere faltas para alumnos sin entrada registrada. React muestra el reporte
en el menú administrativo **Retardos**.
