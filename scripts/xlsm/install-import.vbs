Option Explicit
Dim app, book, control, component, button, fs, path, modulePath, backup, stamp, x
Set fs = CreateObject("Scripting.FileSystemObject")
path = fs.GetAbsolutePathName(WScript.Arguments(0))
modulePath = fs.BuildPath(fs.GetParentFolderName(WScript.ScriptFullName), "ImportarAlumnosCSV.bas")
If Not fs.FileExists(path) Or Not fs.FileExists(modulePath) Then
  WScript.Echo "No se encontro la plantilla o el modulo VBA."
  WScript.Quit 1
End If
Set app = CreateObject("Excel.Application")
app.Visible = False
app.DisplayAlerts = False
app.AutomationSecurity = 3
On Error Resume Next
Set book = app.Workbooks.Open(path, 0, False)
If Err.Number <> 0 Then
  WScript.Echo "No se pudo abrir: " & Err.Description
  app.Quit
  WScript.Quit 1
End If
Err.Clear
x = book.VBProject.VBComponents.Count
If Err.Number <> 0 Then
  WScript.Echo "BLOQUEADO: Excel no permite acceso al proyecto VBA. No se modifico el XLSM."
  book.Close False
  app.Quit
  WScript.Quit 2
End If
If book.ReadOnly Then
  WScript.Echo "BLOQUEADO: archivo abierto en solo lectura; cierra otras ventanas de esta plantilla."
  book.Close False
  app.Quit
  WScript.Quit 3
End If
On Error GoTo 0
stamp = Year(Now) & Right("0" & Month(Now), 2) & Right("0" & Day(Now), 2) & "_" & Right("0" & Hour(Now), 2) & Right("0" & Minute(Now), 2) & Right("0" & Second(Now), 2)
backup = fs.BuildPath(fs.GetParentFolderName(path), "Plantilla_Antes_Importacion_" & stamp & ".xlsm")
If fs.FileExists(backup) Then
  WScript.Echo "Ya existe el respaldo. Intenta nuevamente dentro de un segundo."
  book.Close False
  app.Quit
  WScript.Quit 4
End If
On Error Resume Next
book.SaveCopyAs backup
If Err.Number = 0 Then
  Set component = Nothing
  Err.Clear
  Set component = book.VBProject.VBComponents("ImportarAlumnosCSV")
  Err.Clear
  If component Is Nothing Then
    Set component = book.VBProject.VBComponents.Import(modulePath)
  Else
    Err.Raise 1001, , "El modulo ImportarAlumnosCSV ya existe. Revisarlo antes de reemplazarlo."
  End If
End If
If Err.Number = 0 Then
  Set control = book.Worksheets("Control")
  Set button = control.Buttons.Add(control.Range("A7").Left, control.Range("A7").Top, 240, 34)
  button.Name = "btnImportarCSVAlumnos"
  button.Caption = "IMPORTAR ALUMNOS"
  button.OnAction = "'" & Replace(book.Name, "'", "''") & "'!ImportarCSVAlumnos"
  button.Font.Size = 11
  button.Font.Bold = True
  button.Placement = 3
  control.Range("A10").Value2 = "CSV al inicio: actualiza por ID. Los alumnos exclusivos de Excel se conservan al final."
  control.Range("A11").Value2 = "Selecciona el CSV descargado desde la aplicacion. Si faltan grupos, actualiza primero su catalogo."
  book.Save
End If
If Err.Number <> 0 Then
  WScript.Echo "ERROR: " & Err.Description & ". No se guardaron los cambios. Respaldo: " & backup
  book.Close False
  app.Quit
  WScript.Quit 5
End If
WScript.Echo "ACTUALIZADO: " & path
WScript.Echo "RESPALDO: " & backup
book.Close False
app.Quit
