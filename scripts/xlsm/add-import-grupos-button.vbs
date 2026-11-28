Option Explicit
Dim app, book, ws, fs, component, button, backup, stamp, modulePath, found, n, path
Set fs = CreateObject("Scripting.FileSystemObject")
path = fs.GetAbsolutePathName(WScript.Arguments(0))
modulePath = fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "ImportarGruposCSV.bas")
Set app = CreateObject("Excel.Application")
app.Visible = False: app.DisplayAlerts = False: app.AutomationSecurity = 3
On Error Resume Next
Set book = app.Workbooks.Open(path, 0, False)
If Err.Number <> 0 Then Fail "No se pudo abrir la plantilla: " & Err.Description
If book.ReadOnly Then Fail "Cierra la plantilla en Excel para poder guardar el boton. El archivo no fue modificado."
Err.Clear
n = book.VBProject.VBComponents.Count
If Err.Number <> 0 Then Fail "Excel bloqueo el acceso al proyecto VBA. No se modifico la plantilla."
On Error GoTo 0
Set ws = book.Worksheets("Control")
Set component = Nothing
For Each component In book.VBProject.VBComponents
  On Error Resume Next
  Err.Clear
  n = component.CodeModule.ProcStartLine("ImportarCSVGruposYHorarios", 0)
  If Err.Number = 0 And n > 0 Then found = True
  Err.Clear
  On Error GoTo 0
Next
Set button = Nothing
On Error Resume Next
Set button = ws.Buttons("btnImportarGruposHorarios")
Err.Clear
On Error GoTo 0
If button Is Nothing Then
  If app.CountA(ws.Range("A8:C10")) > 0 Then Fail "A8:C10 contiene datos; no se sobrescribieron."
End If
stamp = Year(Now) & Right("0" & Month(Now), 2) & Right("0" & Day(Now), 2) & "_" & Right("0" & Hour(Now), 2) & Right("0" & Minute(Now), 2) & Right("0" & Second(Now), 2)
backup = fs.BuildPath(fs.GetParentFolderName(path), "Plantilla_Antes_Boton_Grupos_" & stamp & ".xlsm")
If fs.FileExists(backup) Then Fail "Ya existe el respaldo. Intenta nuevamente."
On Error Resume Next
book.SaveCopyAs backup
If Err.Number <> 0 Then Fail "No se pudo crear respaldo: " & Err.Description
If Not found Then
  book.VBProject.VBComponents.Import modulePath
  If Err.Number <> 0 Then Fail "No se pudo incorporar la macro: " & Err.Description
End If
With ws.Range("A8:C9")
  .Merge
  .Value2 = "IMPORTAR GRUPOS Y HORARIOS"
  .Interior.Color = RGB(211, 177, 93)
  .Font.Color = RGB(128, 24, 44)
  .Font.Bold = True
  .Font.Size = 12
  .HorizontalAlignment = -4108
  .VerticalAlignment = -4108
  .WrapText = True
End With
If button Is Nothing Then Set button = ws.Buttons.Add(ws.Range("A10").Left, ws.Range("A10").Top, ws.Range("A10:C10").Width, ws.Range("A10:C10").Height)
button.Name = "btnImportarGruposHorarios"
button.Caption = "IMPORTAR GRUPOS Y HORARIOS"
button.OnAction = "'" & Replace(book.Name, "'", "''") & "'!ImportarCSVGruposYHorarios"
button.Font.Bold = True
button.Font.Size = 10
button.Placement = 3
If Err.Number <> 0 Then Fail "No se pudo crear el boton: " & Err.Description
book.Save
If Err.Number <> 0 Then Fail "No se pudo guardar: " & Err.Description
WScript.Echo "ACTUALIZADO: boton IMPORTAR GRUPOS Y HORARIOS en Control, A10:C10"
WScript.Echo "MACRO: " & button.OnAction
WScript.Echo "RESPALDO: " & backup
book.Close False
app.Quit

Sub Fail(message)
  WScript.Echo "BLOQUEADO: " & message
  On Error Resume Next
  If IsObject(book) Then book.Close False
  app.Quit
  WScript.Quit 1
End Sub
