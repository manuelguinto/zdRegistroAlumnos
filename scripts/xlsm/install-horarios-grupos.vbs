Option Explicit
Dim fs, app, book, path, exporter, importer, component, button, ws, backup, stamp, n, name
Set fs = CreateObject("Scripting.FileSystemObject")
path = fs.GetAbsolutePathName(WScript.Arguments(0))
exporter = fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "HorariosGruposCSV.bas")
importer = fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "ImportarGruposCSV.bas")
If Not fs.FileExists(path) Or Not fs.FileExists(exporter) Or Not fs.FileExists(importer) Then Fail "No se encontro el XLSM o alguno de los modulos."
Set app = CreateObject("Excel.Application")
app.Visible = False: app.DisplayAlerts = False: app.AutomationSecurity = 3
On Error Resume Next
Set book = app.Workbooks.Open(path, 0, False)
If Err.Number <> 0 Then Fail "No se pudo abrir la plantilla: " & Err.Description
Err.Clear
n = book.VBProject.VBComponents.Count
If Err.Number <> 0 Then Fail "BLOQUEADO: Excel no permite acceso al proyecto VBA; no se modifico el XLSM."
If book.ReadOnly Then Fail "BLOQUEADO: la plantilla esta en solo lectura."
On Error GoTo 0
stamp = Year(Now) & Right("0" & Month(Now), 2) & Right("0" & Day(Now), 2) & "_" & Right("0" & Hour(Now), 2) & Right("0" & Minute(Now), 2) & Right("0" & Second(Now), 2)
backup = fs.BuildPath(fs.GetParentFolderName(path), "Plantilla_Antes_Horarios_" & stamp & ".xlsm")
book.SaveCopyAs backup
If Err.Number <> 0 Then Fail "No se pudo crear respaldo: " & Err.Description
For Each name In Array("HorariosGruposCSV", "ImportarGruposCSV")
  Set component = Nothing
  On Error Resume Next
  Set component = book.VBProject.VBComponents(CStr(name))
  Err.Clear
  On Error GoTo 0
  If Not component Is Nothing Then book.VBProject.VBComponents.Remove component
Next
book.VBProject.VBComponents.Import exporter
book.VBProject.VBComponents.Import importer
If Err.Number <> 0 Then Fail "No se pudieron incorporar las macros: " & Err.Description
For Each ws In book.Worksheets
  For Each button In ws.Buttons
    If InStr(1, button.Caption, "GENERAR CSV GRUPOS", vbTextCompare) > 0 Then
      button.OnAction = "'" & Replace(book.Name, "'", "''") & "'!ExportarCSVGruposConHorarios"
    ElseIf InStr(1, button.Caption, "IMPORTAR GRUPOS", vbTextCompare) > 0 Then
      button.OnAction = "'" & Replace(book.Name, "'", "''") & "'!ImportarCSVGruposYHorarios"
    End If
  Next
Next
If Err.Number <> 0 Then Fail "No se pudieron asignar los botones: " & Err.Description
book.Save
If Err.Number <> 0 Then Fail "No se pudo guardar la plantilla: " & Err.Description
WScript.Echo "ACTUALIZADO: macros de entrada/salida instaladas en " & path
WScript.Echo "RESPALDO: " & backup
book.Close False: app.Quit
WScript.Quit 0

Sub Fail(message)
  WScript.Echo message
  On Error Resume Next
  If IsObject(book) Then book.Close False
  app.Quit
  WScript.Quit 1
End Sub
