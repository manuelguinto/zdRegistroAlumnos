On Error Resume Next
Dim xl, wb, component, codeModule, lineCount
Set xl = CreateObject("Excel.Application")
If Err.Number <> 0 Then
  WScript.Echo "EXCEL_CREATE_ERROR " & Err.Number & " " & Err.Description
  WScript.Quit 1
End If
xl.Visible = False
xl.DisplayAlerts = False
xl.AutomationSecurity = 3
Set wb = xl.Workbooks.Open("C:\ZONAD\zdRegistroAlumnos\data\Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm", 0, True)
If Err.Number <> 0 Then
  WScript.Echo "WORKBOOK_OPEN_ERROR " & Err.Number & " " & Err.Description
  xl.Quit
  WScript.Quit 1
End If
WScript.Echo "WORKBOOK " & wb.FullName & " SAVED " & wb.Saved
For Each component In wb.VBProject.VBComponents
  Set codeModule = component.CodeModule
  lineCount = codeModule.CountOfLines
  WScript.Echo "===MODULE " & component.Name & " " & lineCount
  If lineCount > 0 Then WScript.Echo codeModule.Lines(1, lineCount)
Next
wb.Close False
xl.Quit
