Option Explicit
Dim app, book, ws, wg, control, fs, path, modulePath, csv, out, result, tabla, heads, i, j, codigoError
Set fs = CreateObject("Scripting.FileSystemObject")
path = fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "prueba_importacion.xlsm")
modulePath = fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "ImportarAlumnosCSV.bas")
csv = fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "prueba_alumnos.csv")
Set app = CreateObject("Excel.Application")
app.Visible = False
app.DisplayAlerts = False
app.AutomationSecurity = 3
Set book = app.Workbooks.Add
Set control = book.Worksheets(1)
control.Name = "Control"
Set wg = book.Worksheets.Add
wg.Name = "Grupos"
Set ws = book.Worksheets.Add
ws.Name = "Alumnos"
wg.Cells(5, 1).Value2 = "2"
wg.Cells(5, 2).Value2 = "Segundo B"
heads = Split("idAlumno,nombre,apellidoPaterno,apellidoMaterno,idGrupo,fingerprintId,iniciales,codigoTutorHash,tutor.nombre,tutor.parentesco,tutor.telefono,tutor.telefonoAlternativo,tutor.correo,activo,fechaRegistro,fechaActualizacion", ",")
For i = 0 To 15
  ws.Cells(4, i + 1).Value2 = heads(i)
Next
Set tabla = ws.ListObjects.Add(1, ws.Range("A4:P7"), , 1)
tabla.Name = "tblAlumnos"
ws.Range("A5:P8").NumberFormat = "@"
ws.Cells(5, 1).Value2 = "9"
ws.Cells(5, 2).Value2 = "Alumno local"
ws.Cells(5, 8).Value2 = "000009"
ws.Cells(6, 1).Value2 = "7"
ws.Cells(6, 2).Value2 = "Nombre anterior"
ws.Cells(6, 8).Value2 = "000007"
ws.Cells(7, 2).Value2 = "Pendiente sin ID"
ws.Cells(7, 3).Value2 = "Local"
book.VBProject.VBComponents.Import modulePath
Dim wrapper
Set wrapper = book.VBProject.VBComponents.Add(1)
wrapper.Name = "PruebaSegura"
wrapper.CodeModule.AddFromString "Public Function EjecutarPrueba(ByVal ruta As String) As String" & vbCrLf & _
  "On Error GoTo Fallo" & vbCrLf & _
  "EjecutarPrueba = ActualizarAlumnosDesdeCSV(ruta)" & vbCrLf & _
  "Exit Function" & vbCrLf & _
  "Fallo:" & vbCrLf & _
  "EjecutarPrueba = ""ERROR: "" & Err.Description" & vbCrLf & _
  "End Function"
book.SaveAs path, 52
Set out = fs.CreateTextFile(csv, True, False)
out.WriteLine Join(heads, ",")
out.WriteLine "7,Ana Actualizada,Lopez,Perez,2,7,AALP,000007,Tutor,Madre,001234,,tutor@example.com,true,2026-11-22 09:00:00,2026-11-22 10:00:00"
out.WriteLine "2,Alumno Nuevo,Lopez,Perez,2,2,ANLP,000002,Tutor,Padre,005678,,otro@example.com,false,,"
out.Close
On Error Resume Next
result = app.Run("'" & book.Name & "'!EjecutarPrueba", csv)
If Err.Number <> 0 Then
  WScript.Echo "RUN_ERROR: " & Err.Description
  book.Close False
  app.Quit
  WScript.Quit 1
End If
On Error GoTo 0
Assert Left(result, 6) <> "ERROR:", result
Assert ws.Cells(5, 1).Value2 = "7", "CSV primero, respeta orden"
Assert ws.Cells(5, 2).Value2 = "Ana Actualizada", "actualiza alumno existente"
Assert ws.Cells(6, 1).Value2 = "2", "agrega alumno CSV nuevo"
Assert ws.Cells(7, 1).Value2 = "9", "conserva alumno local al final"
Assert ws.Cells(8, 2).Value2 = "Pendiente sin ID", "conserva captura local pendiente"
Assert ws.Cells(5, 5).Value2 = "Segundo B", "resuelve nombre de grupo"
Assert ws.Cells(5, 8).Value2 = "000007", "conserva codigo con ceros"
Assert ws.Cells(5, 11).Value2 = "001234", "conserva telefono con ceros"
Assert ws.Cells(6, 14).Value2 = False, "conserva estado inactivo"
Assert IsNumeric(ws.Cells(5, 15).Value2), "convierte fecha a valor Excel"
Assert ws.Cells(9, 1).Value2 = "", "no deja duplicados antiguos"
Assert tabla.Range.Rows.Count = 5, "amplia la tabla para conservar locales"
Assert book.Worksheets("Grupos").Cells(5, 2).Value2 = "Segundo B", "no cambia grupos"
WScript.Echo "PASS: orden CSV, actualizacion, altas, filas locales, grupo, ceros, fecha, activo y no duplicados"
WScript.Sleep 1100
result = app.Run("'" & book.Name & "'!EjecutarPrueba", csv)
Assert Left(result, 6) <> "ERROR:", result
Assert ws.Cells(5, 1).Value2 = "7", "reimportacion conserva orden"
Assert ws.Cells(7, 1).Value2 = "9", "reimportacion conserva locales"
Assert ws.Cells(8, 2).Value2 = "Pendiente sin ID", "reimportacion conserva pendientes"
Assert ws.Cells(9, 1).Value2 = "", "reimportacion no duplica filas"
WScript.Echo "PASS: reimportacion sin duplicados y ampliacion de tabla"
Set out = fs.CreateTextFile(csv, True, False)
out.WriteLine Join(heads, ",")
out.WriteLine "7,No debe guardarse,Lopez,Perez,99,7,NLP,000007,Tutor,Madre,001234,,tutor@example.com,true,,"
out.Close
On Error Resume Next
result = app.Run("'" & book.Name & "'!EjecutarPrueba", csv)
codigoError = Err.Number
Err.Clear
On Error GoTo 0
Assert Left(result, 6) = "ERROR:", "rechaza grupo inexistente"
Assert ws.Cells(5, 2).Value2 = "Ana Actualizada", "fallo no cambia datos"
Assert ws.Cells(7, 1).Value2 = "9", "fallo conserva locales"
Assert fs.FileExists(csv & ".errores.txt"), "genera reporte de errores"
WScript.Echo "PASS: validacion previa sin cambios ante error y reporte completo"
book.Close False
app.Quit

Sub Assert(value, message)
  If Not value Then
    WScript.Echo "FAIL: " & message
    book.Close False
    app.Quit
    WScript.Quit 2
  End If
End Sub
