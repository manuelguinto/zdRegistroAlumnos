"""Exercise the actual VBA parser source through Windows Script Host.

Only removes VBA type declarations for VBScript compatibility. Does not
compile VBA or replace the required Excel integration test.
"""
from pathlib import Path
import re
import subprocess

base = Path(__file__).resolve().parent
source = (base / "ImportarAlumnosCSV.bas").read_text(encoding="utf-8")
parts = []
for name in ("Digitos", "IDValido", "LeerCSV"):
    block = re.search(r"Private Function " + name + r"\b.*?End Function", source, re.S).group()
    block = block.replace("Private Function", "Function")
    block = re.sub(r" As (?:New )?(?:Collection|String|Long|Boolean)\b", "", block)
    block = re.sub(r"\b(Mid|Left|Right|Trim)\$", r"\1", block)
    block = re.sub(r"(?m)^(\s*)Next \w+\s*$", r"\1Next", block)
    if name == "LeerCSV":
        block = block.replace("Dim filas, fila", "Dim filas, fila\n    Set filas = New Collection\n    Set fila = New Collection")
    parts.append(block)

harness = '''Option Explicit
Class Collection
    Private data, size
    Private Sub Class_Initialize
        Set data = CreateObject("Scripting.Dictionary")
        size = 0
    End Sub
    Public Sub Add(value)
        size = size + 1
        data.Add size, value
    End Sub
    Public Property Get Count
        Count = size
    End Property
    Public Default Property Get Item(index)
        If IsObject(data(index)) Then
            Set Item = data(index)
        Else
            Item = data(index)
        End If
    End Property
End Class
Sub Assert(value, message)
    If Not value Then
        WScript.Echo "FAIL: " & message
        WScript.Quit 1
    End If
End Sub
'''
tests = '''
Dim filas, fila, csv, errorNumero
csv = "id,nombre,codigo" & vbCrLf & "1,""Ana, Maria"",012345" & vbCrLf
Set filas = LeerCSV(csv)
Assert filas.Count = 2, "no extra row after trailing newline"
Set fila = filas(2)
Assert fila.Count = 3, "column count"
Assert fila(2) = "Ana, Maria", "quoted comma"
Assert fila(3) = "012345", "leading zero"
csv = "a,b" & vbLf & """Tutor """"A"""""",""Linea 1" & vbCrLf & "Linea 2"""
Set filas = LeerCSV(csv)
Set fila = filas(2)
Assert fila(1) = "Tutor ""A""", "escaped quotation marks"
Assert fila(2) = "Linea 1" & vbCrLf & "Linea 2", "embedded newline"
Assert IDValido("1"), "first valid ID"
Assert IDValido("1000"), "last valid ID"
Assert Not IDValido("1001"), "reject ID outside range"
Assert Not IDValido("1e2"), "reject scientific notation"
On Error Resume Next
Set filas = LeerCSV("a,b" & vbLf & "1,""sin cerrar")
errorNumero = Err.Number
Err.Clear
On Error GoTo 0
Assert errorNumero <> 0, "reject unclosed quote"
On Error Resume Next
Set filas = LeerCSV("a,b" & vbLf & "1,""dato""extra")
errorNumero = Err.Number
Err.Clear
On Error GoTo 0
Assert errorNumero <> 0, "reject content after quote"
WScript.Echo "PASS: CSV quoting, multiline, leading zeros, record counts, IDs, malformed input"
'''
target = base / "test-parser.generated.vbs"
target.write_text(harness + "\n".join(parts) + tests, encoding="ascii")
result = subprocess.run(["cscript.exe", "//nologo", str(target)], capture_output=True, text=True)
print(result.stdout)
print(result.stderr)
raise SystemExit(result.returncode)
