Option Explicit
Dim app, book, before, fs, component, oldComponent, sheet, oldSheet, button, i, j, a, b, chart, picture, target
Set fs = CreateObject("Scripting.FileSystemObject")
Set app = CreateObject("Excel.Application")
app.Visible = False
app.DisplayAlerts = False
app.AutomationSecurity = 3
Set book = app.Workbooks.Open(WScript.Arguments(0), 0, True)
Set before = app.Workbooks.Open(WScript.Arguments(1), 0, True)
For Each oldComponent In before.VBProject.VBComponents
  Set component = book.VBProject.VBComponents(oldComponent.Name)
  If component.CodeModule.CountOfLines <> oldComponent.CodeModule.CountOfLines Then Fail "Macro anterior modificada: " & oldComponent.Name
  If oldComponent.CodeModule.CountOfLines > 0 Then
    If component.CodeModule.Lines(1, component.CodeModule.CountOfLines) <> oldComponent.CodeModule.Lines(1, oldComponent.CodeModule.CountOfLines) Then Fail "Codigo anterior alterado"
  End If
Next
WScript.Echo "PASS: todos los modulos VBA anteriores conservados"
For Each sheet In book.Worksheets
  Set oldSheet = before.Worksheets(sheet.Name)
  If sheet.Name <> "Control" Then
    a = sheet.UsedRange.Formula
    b = oldSheet.UsedRange.Formula
    If sheet.UsedRange.Address <> oldSheet.UsedRange.Address Then Fail "Rango modificado: " & sheet.Name
    For i = 1 To UBound(a, 1)
      For j = 1 To UBound(a, 2)
        If CStr(a(i, j)) <> CStr(b(i, j)) Then Fail "Dato/formula modificado: " & sheet.Name
      Next
    Next
    If sheet.ListObjects.Count <> oldSheet.ListObjects.Count Then Fail "Tablas alteradas"
  End If
Next
WScript.Echo "PASS: datos, formulas, hojas y tablas originales conservados"
Set sheet = book.Worksheets("Control")
Set button = sheet.Buttons("btnImportarCSVAlumnos")
If button.Caption <> "IMPORTAR ALUMNOS" Then Fail "Texto de boton incorrecto"
If InStr(button.OnAction, "ImportarCSVAlumnos") = 0 Then Fail "Accion no asignada"
WScript.Echo "PASS: boton IMPORTAR ALUMNOS enlazado a la macro"
before.Close False
' Render de la hoja Control sin guardar cambios en el archivo.
On Error Resume Next
sheet.Activate
sheet.Range("A1:K13").CopyPicture 1, -4147
Set chart = sheet.ChartObjects.Add(0, 0, sheet.Range("A1:K13").Width, sheet.Range("A1:K13").Height)
chart.Activate
chart.Chart.Paste
chart.Chart.Export WScript.Arguments(2), "PNG"
If Err.Number <> 0 Then WScript.Echo "RENDER_ERROR: " & Err.Description
On Error GoTo 0
book.Close False
app.Quit

Sub Fail(message)
  WScript.Echo "FAIL: " & message
  before.Close False
  book.Close False
  app.Quit
  WScript.Quit 1
End Sub
