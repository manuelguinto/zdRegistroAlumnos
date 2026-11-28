Option Explicit
Dim app, book, g, h, fs, carpeta, csvPath, stream, wrapper, resultado, header, modulo
Set fs = CreateObject("Scripting.FileSystemObject")
carpeta = fs.GetParentFolderName(WScript.ScriptFullName)
Set app = CreateObject("Excel.Application")
app.Visible = False: app.DisplayAlerts = False: app.AutomationSecurity = 3
Set book = app.Workbooks.Add
Set g = book.Worksheets(1): g.Name = "Grupos"
Set h = book.Worksheets.Add: h.Name = "Grupos-Horarios"
Dim j
For j = 1 To 5: g.Cells(4, j).Value2 = "Campo" & j: Next
For j = 1 To 8: h.Cells(4, j).Value2 = "Campo" & j: Next
g.ListObjects.Add 1, g.Range("A4:E7"), , 1
h.ListObjects.Add 1, h.Range("A4:H8"), , 1
book.Names.Add "ListaNombresGrupos", "=Grupos!$B$5:$B$7"
g.Range("A5:B7").NumberFormat = "@"
g.Cells(5, 1).Value2 = "7": g.Cells(5, 2).Value2 = "Anterior"
g.Cells(6, 1).Value2 = "9": g.Cells(6, 2).Value2 = "Local"
g.Cells(7, 2).Value2 = "Pendiente"
h.Cells(5, 1).Value2 = "Anterior": h.Cells(5, 3).Value2 = 14 / 24
h.Cells(6, 1).Value2 = "Local": h.Cells(6, 3).Value2 = 18 / 24
h.Cells(7, 1).Value2 = "Pendiente"
h.Cells(8, 1).Value2 = "Nuevo": h.Cells(8, 3).Value2 = 16 / 24
Set modulo = book.VBProject.VBComponents.Import(fs.BuildPath(carpeta, "ImportarGruposCSV.bas"))
Set wrapper = book.VBProject.VBComponents.Add(1)
wrapper.Name = "PruebaImportarGrupos"
wrapper.CodeModule.AddFromString "Public Function Ejecutar(ByVal ruta As String) As String" & vbCrLf & _
  "On Error GoTo Fallo" & vbCrLf & "Ejecutar = ActualizarGruposDesdeCSV(ruta)" & vbCrLf & _
  "Exit Function" & vbCrLf & "Fallo:" & vbCrLf & "Ejecutar = ""ERROR: "" & Err.Description" & vbCrLf & "End Function"
book.SaveAs fs.BuildPath(carpeta, "prueba_import_grupos.xlsm"), 52
csvPath = fs.BuildPath(carpeta, "prueba_import_grupos.csv")
header = "idGrupo,nombre,horaSalida,activo,fechaCreacion,horario.lunes,horario.martes,horario.miercoles,horario.jueves,horario.viernes,horario.activo,horario.fechaRegistro"
Guardar header & vbCrLf & "7,Actualizado,14:00,true,2026-11-25 09:00:00,,17:00,,,,true,2026-11-25 09:00:00" & vbCrLf & "2,Nuevo,14:00,false,,,,,,,," & vbCrLf
resultado = app.Run("'" & book.Name & "'!Ejecutar", csvPath)
Assert Left(resultado, 6) <> "ERROR:", resultado
Assert g.Cells(5, 1).Value2 = "7", "CSV primero"
Assert g.Cells(5, 2).Value2 = "Actualizado", "actualiza por ID"
Assert g.Cells(6, 1).Value2 = "2", "grupo nuevo del CSV"
Assert g.Cells(7, 1).Value2 = "9", "local al final"
Assert g.Cells(8, 2).Value2 = "Pendiente", "pendiente sin ID conservado"
Assert h.Cells(5, 1).Value2 = "Actualizado", "horario del grupo renombrado"
Assert Abs(h.Cells(5, 3).Value2 - 17 / 24) < 0.000001, "martes 17:00"
Assert h.Cells(5, 2).Value2 = "", "lunes vacio sin inventar hora"
Assert h.Cells(6, 1).Value2 = "Local", "horario local conservado"
Assert Abs(h.Cells(6, 3).Value2 - 18 / 24) < 0.000001, "hora local conservada"
Assert h.Cells(7, 1).Value2 = "Pendiente", "horario pendiente conservado"
Assert h.Cells(8, 1).Value2 = "", "no conserva horario viejo del grupo sin configuracion"
Assert g.Cells(6, 4).Value2 = False, "grupo inactivo"
Assert g.ListObjects(1).Range.Rows.Count = 5, "amplia tabla de grupos"
Assert InStr(book.Names("ListaNombresGrupos").RefersTo, "$B$8") > 0, "amplia lista de grupos"
WScript.Echo "PASS: CSV primero, locales y pendientes al final; horarios, renombre, estado, tablas y lista"
resultado = app.Run("'" & book.Name & "'!Ejecutar", csvPath)
Assert Left(resultado, 6) <> "ERROR:", resultado
Assert g.Cells(8, 2).Value2 = "Pendiente", "reimportacion sin duplicados"
Assert h.Cells(7, 1).Value2 = "Pendiente", "reimportacion horarios sin duplicados"
Guardar header & vbCrLf & "7,No guardar,14:00,true,,,25:00,,,,true," & vbCrLf
resultado = app.Run("'" & book.Name & "'!Ejecutar", csvPath)
Assert Left(resultado, 6) = "ERROR:", "valida horas"
Assert g.Cells(5, 2).Value2 = "Actualizado", "error no cambia grupos"
Assert h.Cells(5, 1).Value2 = "Actualizado", "error no cambia horarios"
WScript.Echo "PASS: reimportacion sin duplicados y rechazo de error sin modificar ambas hojas"
book.Close False
app.Quit

Sub Guardar(contenido)
  Set stream = CreateObject("ADODB.Stream")
  stream.Type = 2: stream.Charset = "utf-8": stream.Open
  stream.WriteText contenido: stream.SaveToFile csvPath, 2: stream.Close
End Sub
Sub Assert(valor, mensaje)
  If Not valor Then
    WScript.Echo "FAIL: " & mensaje
    book.Close False: app.Quit: WScript.Quit 1
  End If
End Sub
