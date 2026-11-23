Option Explicit
Dim app, book, sheet, component, fs, out, i, p
Set app = CreateObject("Excel.Application")
app.Visible = False
app.DisplayAlerts = False
app.AutomationSecurity = 3
On Error Resume Next
Set book = app.Workbooks.Open(WScript.Arguments(0), 0, True)
If Err.Number <> 0 Then
  WScript.Echo "OPEN_ERROR: " & Err.Description
  app.Quit
  WScript.Quit 1
End If
On Error GoTo 0
For Each sheet In book.Worksheets
  WScript.Echo "SHEET " & sheet.Name & " " & sheet.UsedRange.Address
Next
On Error Resume Next
i = book.VBProject.VBComponents.Count
If Err.Number <> 0 Then
  WScript.Echo "VBA_ACCESS_ERROR: " & Err.Description
Else
  Set fs = CreateObject("Scripting.FileSystemObject")
  Set out = fs.CreateTextFile(WScript.Arguments(1), True, True)
  For Each component In book.VBProject.VBComponents
    WScript.Echo "MODULE " & component.Name
    If component.CodeModule.CountOfLines > 0 Then
      out.WriteLine "MODULE: " & component.Name
      out.WriteLine component.CodeModule.Lines(1, component.CodeModule.CountOfLines)
    End If
  Next
  out.Close
End If
book.Close False
app.Quit
