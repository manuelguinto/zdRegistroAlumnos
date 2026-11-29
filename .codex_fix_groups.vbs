Option Explicit
On Error Resume Next
Dim xl, wb, ws, cm, startLine, lineCount, procText, row
Set xl = CreateObject("Excel.Application")
If Err.Number <> 0 Then WScript.Echo "EXCEL_ERROR " & Err.Description: WScript.Quit 1
xl.Visible = False
xl.DisplayAlerts = False
xl.AutomationSecurity = 3
Set wb = xl.Workbooks.Open("C:\ZONAD\zdRegistroAlumnos\data\Plantilla_Alta_Alumnos_Grupos_CETis117.xlsm", 0, False)
If Err.Number <> 0 Then WScript.Echo "OPEN_ERROR " & Err.Number & " " & Err.Description: xl.Quit: WScript.Quit 1
If wb.ReadOnly Then WScript.Echo "READ_ONLY": wb.Close False: xl.Quit: WScript.Quit 1
Set ws = wb.Worksheets("Grupos")
Set cm = wb.VBProject.VBComponents("ExportacionCETis117").CodeModule
If Err.Number <> 0 Then WScript.Echo "VBPROJECT_ERROR " & Err.Number & " " & Err.Description: wb.Close False: xl.Quit: WScript.Quit 1

procText = "Private Sub CompletarHorariosGrupos(ByVal ws As Worksheet)" & vbCrLf & _
"    Dim ultimaFila As Long" & vbCrLf & "    Dim fila As Long" & vbCrLf & _
"    ultimaFila = ws.Cells(ws.Rows.Count, ""B"").End(xlUp).Row" & vbCrLf & _
"    For fila = FILA_INICIO To ultimaFila" & vbCrLf & _
"        If Trim(CStr(ws.Cells(fila, ""B"").Value)) <> """" Then" & vbCrLf & _
"            If Trim(CStr(ws.Cells(fila, ""C"").Value)) = """" Then" & vbCrLf & _
"                ws.Cells(fila, ""C"").Value = TimeValue(""07:00"")" & vbCrLf & _
"                ws.Cells(fila, ""C"").NumberFormat = ""hh:mm""" & vbCrLf & "            End If" & vbCrLf & _
"            If Trim(CStr(ws.Cells(fila, ""D"").Value)) = """" Then" & vbCrLf & _
"                ws.Cells(fila, ""D"").Value = TimeValue(""14:00"")" & vbCrLf & _
"                ws.Cells(fila, ""D"").NumberFormat = ""hh:mm""" & vbCrLf & "            End If" & vbCrLf & _
"        End If" & vbCrLf & "    Next fila" & vbCrLf & "End Sub"
startLine = cm.ProcStartLine("CompletarHorariosGrupos", 0): lineCount = cm.ProcCountLines("CompletarHorariosGrupos", 0)
cm.DeleteLines startLine, lineCount: cm.InsertLines startLine, procText

procText = "Private Sub CompletarFechasGrupos(ByVal ws As Worksheet)" & vbCrLf & _
"    Dim ultimaFila As Long" & vbCrLf & "    Dim fila As Long" & vbCrLf & _
"    ultimaFila = ws.Cells(ws.Rows.Count, ""B"").End(xlUp).Row" & vbCrLf & _
"    For fila = FILA_INICIO To ultimaFila" & vbCrLf & _
"        If Trim(CStr(ws.Cells(fila, ""B"").Value)) <> """" Then" & vbCrLf & _
"            If Trim(CStr(ws.Cells(fila, ""F"").Value)) = """" Then" & vbCrLf & _
"                ws.Cells(fila, ""F"").Value = Now" & vbCrLf & _
"                ws.Cells(fila, ""F"").NumberFormat = ""dd/mm/yyyy hh:mm""" & vbCrLf & "            End If" & vbCrLf & _
"        End If" & vbCrLf & "    Next fila" & vbCrLf & "End Sub"
startLine = cm.ProcStartLine("CompletarFechasGrupos", 0): lineCount = cm.ProcCountLines("CompletarFechasGrupos", 0)
cm.DeleteLines startLine, lineCount: cm.InsertLines startLine, procText

procText = "Private Sub ActivarTodosLosGrupos(ByVal ws As Worksheet)" & vbCrLf & _
"    Dim ultimaFila As Long" & vbCrLf & "    Dim fila As Long" & vbCrLf & _
"    ultimaFila = ws.Cells(ws.Rows.Count, ""B"").End(xlUp).Row" & vbCrLf & _
"    For fila = FILA_INICIO To ultimaFila" & vbCrLf & _
"        If Trim(CStr(ws.Cells(fila, ""B"").Value)) <> """" Then ws.Cells(fila, ""E"").Value = True" & vbCrLf & _
"    Next fila" & vbCrLf & "End Sub"
startLine = cm.ProcStartLine("ActivarTodosLosGrupos", 0): lineCount = cm.ProcCountLines("ActivarTodosLosGrupos", 0)
cm.DeleteLines startLine, lineCount: cm.InsertLines startLine, procText

' Repair the single known row corrupted by the old column assignments.
row = 5
If CStr(ws.Cells(row, "A").Value) = "1" And CStr(ws.Cells(row, "B").Value) <> "" Then
    ws.Cells(row, "C").Value = TimeValue("07:00"): ws.Cells(row, "C").NumberFormat = "hh:mm"
    ws.Cells(row, "D").Value = TimeValue("14:00"): ws.Cells(row, "D").NumberFormat = "hh:mm"
    ws.Cells(row, "E").Value = True
    ws.Cells(row, "F").Value = Now: ws.Cells(row, "F").NumberFormat = "dd/mm/yyyy hh:mm"
Else
    WScript.Echo "ROW5_MISMATCH " & CStr(ws.Cells(row, "A").Value) & " | " & CStr(ws.Cells(row, "B").Value)
    wb.Close False: xl.Quit: WScript.Quit 1
End If

If Err.Number <> 0 Then
    WScript.Echo "EDIT_ERROR " & Err.Number & " " & Err.Description
    wb.Close False: xl.Quit: WScript.Quit 1
End If
wb.Save
If Err.Number <> 0 Then WScript.Echo "SAVE_ERROR " & Err.Number & " " & Err.Description: wb.Close False: xl.Quit: WScript.Quit 1
WScript.Echo "SAVED=" & wb.Saved & " ROW5=" & CStr(ws.Cells(5, "C").Text) & "|" & CStr(ws.Cells(5, "D").Text) & "|" & CStr(ws.Cells(5, "E").Value) & "|" & CStr(ws.Cells(5, "F").Text)
wb.Close True
xl.Quit



