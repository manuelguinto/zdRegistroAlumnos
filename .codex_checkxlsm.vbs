On Error Resume Next
Dim xl, wb, ws, r, c, shp
Set xl = CreateObject("Excel.Application")
xl.Visible = False
xl.DisplayAlerts = False
xl.AutomationSecurity = 3
Set wb = xl.Workbooks.Open("C:\ZONAD\zdRegistroAlumnos\data\Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm", 0, True)
If Err.Number <> 0 Then WScript.Echo "OPEN_ERROR " & Err.Number & " " & Err.Description: xl.Quit: WScript.Quit 1
WScript.Echo "Saved=" & wb.Saved
Set ws = wb.Worksheets("Grupos")
For r = 4 To 6
  WScript.Echo "ROW" & r & " " & ws.Range("A" & r).Text & "|" & ws.Range("B" & r).Text & "|" & ws.Range("C" & r).Text & "|" & ws.Range("D" & r).Text & "|" & ws.Range("E" & r).Text & "|" & ws.Range("F" & r).Text
Next
For Each shp In ws.Shapes
  WScript.Echo "SHAPE " & shp.Name & " " & shp.OnAction & " " & shp.TopLeftCell.Address
Next
wb.Close False
xl.Quit
