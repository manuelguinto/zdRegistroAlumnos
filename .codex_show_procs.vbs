On Error Resume Next
Dim xl, wb, component, codeModule, proc, startLine, lineCount
Set xl = CreateObject("Excel.Application")
xl.Visible = False
xl.DisplayAlerts = False
xl.AutomationSecurity = 3
Set wb = xl.Workbooks.Open("C:\ZONAD\zdRegistroAlumnos\data\Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm", 0, True)
If Err.Number <> 0 Then
  WScript.Echo "OPEN_ERROR " & Err.Number & " " & Err.Description
  xl.Quit
  WScript.Quit 1
End If
Set codeModule = wb.VBProject.VBComponents("ExportacionCETis117").CodeModule
For Each proc In Array("CompletarGenerales", "CompletarDatos", "CompletarHorariosGrupos", "CompletarFechasGrupos", "ActivarTodosLosGrupos", "ActivarTodosLosAlumnos")
  Err.Clear
  startLine = codeModule.ProcStartLine(CStr(proc), 0)
  If Err.Number = 0 Then
    lineCount = codeModule.ProcCountLines(CStr(proc), 0)
    WScript.Echo "=== " & proc & " lines " & startLine & "-" & startLine + lineCount - 1
    WScript.Echo codeModule.Lines(startLine, lineCount)
  Else
    WScript.Echo "=== " & proc & " NOT_FOUND"
  End If
Next
wb.Close False
xl.Quit
