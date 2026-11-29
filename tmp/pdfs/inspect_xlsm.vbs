Option Explicit
On Error Resume Next
Dim xl, wb, ws, r, c, line, path
path = "C:\ZONAD\zdRegistroAlumnos\data\Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm"
Set xl = CreateObject("Excel.Application")
If Err.Number <> 0 Then WScript.Echo "EXCEL_ERROR " & Err.Description: WScript.Quit 1
xl.Visible = False
xl.DisplayAlerts = False
xl.AutomationSecurity = 3
Set wb = xl.Workbooks.Open(path, 0, True)
If Err.Number <> 0 Then WScript.Echo "OPEN_ERROR " & Err.Description: xl.Quit: WScript.Quit 1
For Each ws In wb.Worksheets
    WScript.Echo "SHEET " & ws.Name
    For r = 1 To 7
        line = "R" & r & " "
        For c = 1 To 20
            If Trim(CStr(ws.Cells(r, c).Text)) <> "" Then line = line & ws.Cells(r, c).Address(False, False) & "=" & Replace(CStr(ws.Cells(r, c).Text), vbCrLf, " ") & " | "
        Next
        If line <> "R" & r & " " Then WScript.Echo line
    Next
Next
wb.Close False
xl.Quit

