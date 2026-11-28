Option Explicit
Dim app, book, grupos, horarios, modulo, wrapper, csv, fs, stream, errorTexto
Set fs = CreateObject("Scripting.FileSystemObject")
Set app = CreateObject("Excel.Application")
app.Visible = False
app.DisplayAlerts = False
app.AutomationSecurity = 3
Set book = app.Workbooks.Add
Set grupos = book.Worksheets(1)
grupos.Name = "Grupos"
Set horarios = book.Worksheets.Add
horarios.Name = "Grupos-Horarios"
grupos.Cells(5, 1).Value2 = "1"
grupos.Cells(5, 2).Value2 = "1 A"
grupos.Cells(5, 3).Value2 = 14 / 24
grupos.Cells(5, 4).Value2 = True
grupos.Cells(6, 1).Value2 = "2"
grupos.Cells(6, 2).Value2 = "2, B"
grupos.Cells(6, 4).Value2 = True
horarios.Cells(5, 1).Value2 = "1 A"
horarios.Cells(5, 3).Value2 = 17 / 24
horarios.Cells(5, 7).Value2 = True
Set modulo = book.VBProject.VBComponents.Import(fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "HorariosGruposCSV.bas"))
Set wrapper = book.VBProject.VBComponents.Add(1)
wrapper.Name = "PruebaExportacion"
wrapper.CodeModule.AddFromString "Public Function EjecutarExportacion() As String" & vbCrLf & _
  "On Error GoTo Fallo" & vbCrLf & _
  "EjecutarExportacion = CrearCSVGruposConHorarios()" & vbCrLf & _
  "Exit Function" & vbCrLf & "Fallo:" & vbCrLf & _
  "EjecutarExportacion = ""ERROR: "" & Err.Description" & vbCrLf & "End Function"
book.SaveAs fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "prueba_horarios.xlsm"), 52
csv = app.Run("'" & book.Name & "'!EjecutarExportacion")
Assert Left(csv, 6) <> "ERROR:", csv
Assert InStr(csv, "horario.lunes,horario.martes") > 0, "nuevos encabezados"
Assert InStr(csv, """17:00""") > 0, "fraccion de Excel a HH:mm"
Assert InStr(csv, """2, B""") > 0, "nombre con coma escapado"
Set stream = CreateObject("ADODB.Stream")
stream.Type = 2: stream.Charset = "utf-8": stream.Open
stream.WriteText csv
stream.SaveToFile fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "prueba_grupos_horarios.csv"), 2
stream.Close
horarios.Cells(5, 3).NumberFormat = "@"
horarios.Cells(5, 3).Value2 = "25:00"
errorTexto = app.Run("'" & book.Name & "'!EjecutarExportacion")
Assert Left(errorTexto, 6) = "ERROR:", "rechaza hora invalida"
horarios.Cells(5, 3).Value2 = "17:00"
horarios.Cells(6, 1).Value2 = "1 A"
errorTexto = app.Run("'" & book.Name & "'!EjecutarExportacion")
Assert Left(errorTexto, 6) = "ERROR:", "rechaza horarios duplicados"
horarios.Cells(6, 1).Value2 = "Grupo inexistente"
errorTexto = app.Run("'" & book.Name & "'!EjecutarExportacion")
Assert Left(errorTexto, 6) = "ERROR:", "rechaza grupo sin catalogar"
WScript.Echo "PASS: exporta grupos y semana opcional, HH:mm y comas; rechaza horas invalidas, duplicados y grupos inexistentes"
book.Close False
app.Quit

Sub Assert(value, message)
  If Not value Then
    WScript.Echo "FAIL: " & message
    book.Close False
    app.Quit
    WScript.Quit 1
  End If
End Sub
