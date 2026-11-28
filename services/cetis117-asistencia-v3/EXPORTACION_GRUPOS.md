# Exportar e importar grupos y horarios

## Exportación

`GET /api/grupos/exportar` requiere encabezado `X-Codigo-Sistema`. Descarga
grupos activos e inactivos desde React en **Registro de Alumnos > Exportar
grupos y horarios CSV**, o con `HorariosGruposCSV.bas` en Excel.

El archivo UTF-8 con BOM tiene una fila por grupo y tipo de horario:

```csv
idGrupo,nombre,horaEntrada,horaSalida,activo,fechaCreacion,tipoHorario,horario.lunes,horario.martes,horario.miercoles,horario.jueves,horario.viernes,horario.activo,horario.fechaRegistro
```

Un grupo con entrada y salida semanal configuradas aparece dos veces. Sus horas
predeterminadas se repiten en ambas filas. Sin horario semanal, exporta una
fila con `tipoHorario` vacio. Las semanas inactivas se incluyen con
`horario.activo=false`. Las fechas se escriben como `yyyy-MM-dd HH:mm:ss` en
America/Mexico_City.

## Importación en el servicio

`POST /api/grupos/importar` acepta el mismo formato. El campo `tipoHorario`
admite ENTRADA o SALIDA; si falta o está vacío, la fila se interpreta como
SALIDA para compatibilidad. Se permite repetir `idGrupo` cuando cambia el tipo,
pero no repetir grupo y tipo con semana configurada. `horaEntrada` se guarda
como `grupo.horarioEntrada`; `horaSalida` se guarda en `grupo.horaSalida`.
Los CSV antiguos siguen importándose.

## Importación en Excel

Las fuentes VBA están en `scripts/xlsm/HorariosGruposCSV.bas` y
`scripts/xlsm/ImportarGruposCSV.bas`; ambas ya están instaladas en
`data/Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm`. Si se restaura una versión
anterior, ejecuta `scripts/xlsm/install-horarios-grupos.vbs` para reinstalar
los módulos y reasignar los botones. La macro agrega las columnas nuevas si la
tabla conserva el formato anterior: `Hora Entrada` al final de Grupos y
`TipoEntrada` al final de Grupos-Horarios. La segunda hoja permite dos filas
por nombre, una por tipo. La importación valida el CSV completo y crea una
copia de respaldo XLSM antes de aplicar cambios. El libro queda sin guardar
para que el usuario lo revise.

El importador conserva grupos locales ausentes del CSV y horarios locales
cuyo tipo no venga en el archivo; reemplaza cada tipo que sí se importe.
Los errores se escriben junto al archivo como `.errores.txt`. La hoja Alumnos
no se modifica.
