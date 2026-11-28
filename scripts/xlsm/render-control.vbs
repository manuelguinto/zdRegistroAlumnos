Option Explicit
Dim app, book, sheet, chart, nombreBoton
Set app = CreateObject("Excel.Application")
app.Visible = False
app.DisplayAlerts = False
app.AutomationSecurity = 3
Set book = app.Workbooks.Open(WScript.Arguments(0), 0, True)
Set sheet = book.Worksheets("Control")
nombreBoton = "btnImportarCSVAlumnos"
If WScript.Arguments.Count > 2 Then nombreBoton = WScript.Arguments(2)
WScript.Echo "PASS: boton " & sheet.Buttons(nombreBoton).Caption & " enlazado: " & sheet.Buttons(nombreBoton).OnAction
sheet.Activate
sheet.Range("A1:K13").CopyPicture 1, -4147
Set chart = sheet.ChartObjects.Add(0, 0, sheet.Range("A1:K13").Width, sheet.Range("A1:K13").Height)
chart.Activate
chart.Chart.Paste
chart.Chart.Export WScript.Arguments(1), "PNG"
book.Close False
app.Quit
