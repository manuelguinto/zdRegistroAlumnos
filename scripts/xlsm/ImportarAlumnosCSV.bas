Attribute VB_Name = "ImportarAlumnosCSV"
Option Explicit

Public Sub ImportarCSVAlumnos()
    Dim ruta As Variant, resultado As String
    ruta = Application.GetOpenFilename("Archivos CSV (*.csv),*.csv", , "Selecciona el CSV exportado de alumnos")
    If VarType(ruta) = vbBoolean Then Exit Sub
    On Error GoTo Fallo
    resultado = ActualizarAlumnosDesdeCSV(CStr(ruta))
    MsgBox resultado, vbInformation, "Actualizar alumnos"
    Exit Sub
Fallo:
    MsgBox Err.Description, vbExclamation, "No se importo el CSV"
End Sub

Public Function ActualizarAlumnosDesdeCSV(ByVal ruta As String) As String
    Dim ws As Worksheet, wg As Worksheet, tabla As ListObject
    Dim filas As Collection, cab As Collection, fila As Collection, ordenCSV As New Collection
    Dim encabezados As Object, grupos As Object, ids As Object, recibidos As Object, codigos As Object
    Dim campos As Variant, datos As Variant, original As Variant, copia As String, salida As Variant
    Dim origenLocal() As Long, formatos() As String, formulas() As Boolean
    Dim errores As String, id As String, idGrupo As String, clave As String, valor As String
    Dim i As Long, j As Long, destino As Long, ultima As Long, total As Long
    Dim nuevas As Long, actualizadas As Long, registro As Long, ultimaTabla As Long
    Dim ultimaOriginal As Long, cantidad As Long, locales As Long, indice As Variant
    Dim eventos As Boolean, pantalla As Boolean, aplicando As Boolean, fecha As Variant
    Dim descripcion As String, texto As String, fso As Object

    eventos = Application.EnableEvents
    pantalla = Application.ScreenUpdating
    On Error GoTo Fallo
    If ThisWorkbook.ReadOnly Then Err.Raise vbObjectError + 117, , "La plantilla esta abierta en solo lectura."
    Set ws = ThisWorkbook.Worksheets("Alumnos")
    Set wg = ThisWorkbook.Worksheets("Grupos")
    Set tabla = ws.ListObjects("tblAlumnos")
    If tabla.Range.Row <> 4 Or tabla.Range.Column <> 1 Or tabla.ListColumns.Count <> 16 Then _
        Err.Raise vbObjectError + 117, , "La tabla tblAlumnos debe conservar sus 16 columnas desde A4."
    If ws.ProtectContents Then Err.Raise vbObjectError + 117, , "La hoja Alumnos esta protegida."

    campos = Split("idAlumno,nombre,apellidoPaterno,apellidoMaterno,idGrupo,fingerprintId,iniciales,codigoTutorHash,tutor.nombre,tutor.parentesco,tutor.telefono,tutor.telefonoAlternativo,tutor.correo,activo,fechaRegistro,fechaActualizacion", ",")
    Set filas = LeerCSV(LeerUTF8(ruta))
    If filas.Count < 1 Then Err.Raise vbObjectError + 117, , "El archivo esta vacio."
    Set cab = filas(1)
    Set encabezados = CreateObject("Scripting.Dictionary")
    encabezados.CompareMode = vbTextCompare
    For j = 1 To cab.Count
        clave = Trim$(CStr(cab(j)))
        If encabezados.Exists(clave) Then Err.Raise vbObjectError + 117, , "Encabezado duplicado: " & clave
        encabezados.Add clave, j
    Next j
    For j = 0 To 15
        If Not encabezados.Exists(campos(j)) Then AgregarError errores, 1, "Falta columna " & campos(j)
    Next j
    If Len(errores) > 0 Then Rechazar ruta, errores

    Set grupos = CreateObject("Scripting.Dictionary")
    For i = 5 To wg.Cells(wg.Rows.Count, 1).End(xlUp).Row
        clave = Trim$(CStr(wg.Cells(i, 1).Value2))
        If Len(clave) > 0 Then
            If IDValido(clave) And Len(Trim$(CStr(wg.Cells(i, 2).Value2))) > 0 Then
                clave = CStr(CLng(clave))
                If grupos.Exists(clave) Then Err.Raise vbObjectError + 117, , "Hay IDs duplicados en la hoja Grupos: " & clave
                grupos.Add clave, CStr(wg.Cells(i, 2).Value2)
            End If
        End If
    Next i

    ultimaTabla = tabla.Range.Row + tabla.Range.Rows.Count - 1
    ultima = 4
    For i = 5 To ultimaTabla
        If Application.CountA(ws.Range(ws.Cells(i, 1), ws.Cells(i, 16))) > 0 Then ultima = i
    Next i
    total = Application.Max(ultimaTabla, ultima + filas.Count)
    ultimaOriginal = ultima
    ReDim datos(1 To total - 4, 1 To 16)
    ReDim formatos(1 To total - 4, 1 To 16)
    ReDim formulas(1 To total - 4, 1 To 16)
    original = ws.Range("A5:P" & total).Formula
    For i = 5 To total
        For j = 1 To 16
            formatos(i - 4, j) = ws.Cells(i, j).NumberFormat
            formulas(i - 4, j) = ws.Cells(i, j).HasFormula
        Next j
    Next i
    For i = 5 To ultima
        For j = 1 To 16
            datos(i - 4, j) = ws.Cells(i, j).Value2
        Next j
    Next i
    Set ids = CreateObject("Scripting.Dictionary")
    For i = 5 To ultima
        clave = Trim$(CStr(ws.Cells(i, 1).Value2))
        If Len(clave) > 0 Then
            If Not IDValido(clave) Then Err.Raise vbObjectError + 117, , "ID invalido en la plantilla, fila " & i
            clave = CStr(CLng(clave))
            If ids.Exists(clave) Then Err.Raise vbObjectError + 117, , "ID duplicado en la plantilla: " & clave
            ids.Add clave, i - 4
        End If
    Next i
    Set recibidos = CreateObject("Scripting.Dictionary")

    For registro = 2 To filas.Count
        Set fila = filas(registro)
        If Not FilaVacia(fila) Then
            If fila.Count <> cab.Count Then
                AgregarError errores, registro, "Cantidad de columnas incorrecta"
            Else
                texto = ""
                id = Campo(fila, encabezados, "idAlumno")
                If Not IDValido(id) Then
                    AgregarError texto, registro, "idAlumno debe estar entre 1 y 1000"
                Else
                    id = CStr(CLng(id))
                    If recibidos.Exists(id) Then
                        AgregarError texto, registro, "idAlumno duplicado: " & id
                    Else
                        recibidos.Add id, True
                    End If
                End If
                valor = Campo(fila, encabezados, "fingerprintId")
                If Not IDValido(valor) Then
                    AgregarError texto, registro, "fingerprintId invalido"
                ElseIf IDValido(id) Then
                    If CLng(valor) <> CLng(id) Then AgregarError texto, registro, "fingerprintId no coincide con idAlumno"
                End If
                idGrupo = Campo(fila, encabezados, "idGrupo")
                If Not IDValido(idGrupo) Then
                    AgregarError texto, registro, "idGrupo invalido"
                Else
                    idGrupo = CStr(CLng(idGrupo))
                    If Not grupos.Exists(idGrupo) Then AgregarError texto, registro, "Grupo " & idGrupo & " no existe en la hoja Grupos. Actualiza el catalogo primero."
                End If
                For j = 0 To 15
                    clave = campos(j)
                    If j <> 11 And j <> 14 And j <> 15 Then
                        If Len(Campo(fila, encabezados, clave)) = 0 Then AgregarError texto, registro, "Falta " & clave
                    End If
                Next j
                valor = Campo(fila, encabezados, "codigoTutorHash")
                If Not Digitos(valor, 6) Then AgregarError texto, registro, "codigoTutorHash debe tener seis digitos"
                valor = LCase$(Campo(fila, encabezados, "activo"))
                If valor <> "true" And valor <> "false" Then AgregarError texto, registro, "activo debe ser true o false"
                For j = 14 To 15
                    valor = Campo(fila, encabezados, campos(j))
                    If Len(valor) > 0 Then
                        If Not FechaValida(valor) Then AgregarError texto, registro, "Fecha invalida: " & campos(j) & ". Usa yyyy-mm-dd hh:mm:ss"
                    End If
                Next j
                errores = errores & texto
                If Len(texto) = 0 Then
                    ordenCSV.Add id
                    If ids.Exists(id) Then
                        destino = ids(id)
                        actualizadas = actualizadas + 1
                    Else
                        ultima = ultima + 1
                        destino = ultima - 4
                        ids.Add id, destino
                        nuevas = nuevas + 1
                    End If
                    For j = 0 To 15
                        datos(destino, j + 1) = Campo(fila, encabezados, campos(j))
                    Next j
                    datos(destino, 1) = id
                    datos(destino, 5) = grupos(idGrupo)
                    datos(destino, 6) = id
                    datos(destino, 14) = (LCase$(Campo(fila, encabezados, "activo")) = "true")
                    For j = 15 To 16
                        valor = CStr(datos(destino, j))
                        If Len(valor) > 0 Then datos(destino, j) = CDbl(FechaCSV(valor))
                    Next j
                End If
            End If
        End If
    Next registro
    If recibidos.Count = 0 And Len(errores) = 0 Then Err.Raise vbObjectError + 117, , "El CSV no contiene alumnos. No se cambio la plantilla."

    Set codigos = CreateObject("Scripting.Dictionary")
    For i = 1 To ultima - 4
        clave = CStr(datos(i, 8))
        If Len(clave) > 0 Then
            If codigos.Exists(clave) Then
                AgregarError errores, i + 4, "Codigo de tutor repetido en el resultado. Revisa los alumnos " & codigos(clave) & " y " & CStr(datos(i, 1))
            Else
                codigos.Add clave, CStr(datos(i, 1))
            End If
        End If
    Next i
    If Len(errores) > 0 Then Rechazar ruta, errores

    ' Primero CSV en su mismo orden; despues filas locales ausentes del CSV.
    ReDim salida(1 To total - 4, 1 To 16)
    ReDim origenLocal(1 To total - 4)
    For Each indice In ordenCSV
        cantidad = cantidad + 1
        destino = ids(CStr(indice))
        For j = 1 To 16
            salida(cantidad, j) = datos(destino, j)
        Next j
    Next indice
    For i = 1 To ultimaOriginal - 4
        clave = Trim$(CStr(datos(i, 1)))
        If Not recibidos.Exists(clave) Then
            If Application.CountA(ws.Range(ws.Cells(i + 4, 1), ws.Cells(i + 4, 16))) > 0 Then
                cantidad = cantidad + 1
                locales = locales + 1
                origenLocal(cantidad) = i
                For j = 1 To 16
                    salida(cantidad, j) = datos(i, j)
                Next j
            End If
        End If
    Next i

    ' Validacion completa antes de la primera modificacion de datos.
    copia = ThisWorkbook.Path & Application.PathSeparator & "Plantilla_Respaldo_" & Format$(Now, "yyyymmdd_hhnnss") & ".xlsm"
    Set fso = CreateObject("Scripting.FileSystemObject")
    If fso.FileExists(copia) Then Err.Raise vbObjectError + 117, , "Ya existe un respaldo con esta hora. Espera un segundo e intenta otra vez."
    ThisWorkbook.SaveCopyAs copia
    Application.EnableEvents = False
    Application.ScreenUpdating = False
    aplicando = True
    If cantidad + 4 > ultimaTabla Then tabla.Resize ws.Range("A4:P" & cantidad + 4)
    ws.Range("A5:P" & Application.Max(ultimaOriginal, cantidad + 4)).ClearContents
    For i = 1 To cantidad
        For j = 1 To 16
            If origenLocal(i) > 0 Then
                ws.Cells(i + 4, j).NumberFormat = formatos(origenLocal(i), j)
                If formulas(origenLocal(i), j) Then
                    ws.Cells(i + 4, j).Formula = original(origenLocal(i), j)
                Else
                    ws.Cells(i + 4, j).Value2 = salida(i, j)
                End If
            ElseIf j <= 13 Then
                ws.Cells(i + 4, j).NumberFormat = "@"
                ws.Cells(i + 4, j).Value2 = CStr(salida(i, j))
            ElseIf j = 14 Then
                ws.Cells(i + 4, j).Value2 = salida(i, j)
            Else
                ws.Cells(i + 4, j).NumberFormat = "dd/mm/yyyy hh:mm:ss"
                ws.Cells(i + 4, j).Value2 = salida(i, j)
            End If
        Next j
    Next i
    Application.EnableEvents = eventos
    Application.ScreenUpdating = pantalla
    ActualizarAlumnosDesdeCSV = "Plantilla actualizada: " & nuevas & " alumnos nuevos y " & actualizadas & " actualizados." & vbCrLf & _
        "CSV al inicio; " & locales & " alumnos locales conservados al final." & vbCrLf & "Respaldo: " & copia & vbCrLf & "Guarda el XLSM para conservar los cambios."
    Exit Function
Fallo:
    descripcion = Err.Description
    On Error Resume Next
    If aplicando Then
        ws.Range("A5:P" & total).Formula = original
        For i = 1 To total - 4
            For j = 1 To 16
                ws.Cells(i + 4, j).NumberFormat = formatos(i, j)
            Next j
        Next i
        tabla.Resize ws.Range("A4:P" & ultimaTabla)
    End If
    Application.EnableEvents = eventos
    Application.ScreenUpdating = pantalla
    On Error GoTo 0
    Err.Raise vbObjectError + 117, "ImportarAlumnosCSV", descripcion
End Function

Private Function Campo(ByVal fila As Collection, ByVal encabezados As Object, ByVal nombre As String) As String
    Campo = Trim$(CStr(fila(encabezados(nombre))))
End Function

Private Function Digitos(ByVal texto As String, ByVal longitud As Long) As Boolean
    Dim i As Long
    If Len(texto) <> longitud Then Exit Function
    For i = 1 To Len(texto)
        If Mid$(texto, i, 1) < "0" Or Mid$(texto, i, 1) > "9" Then Exit Function
    Next i
    Digitos = True
End Function

Private Function IDValido(ByVal texto As String) As Boolean
    If Len(texto) = 0 Or Len(texto) > 4 Then Exit Function
    If Not Digitos(texto, Len(texto)) Then Exit Function
    IDValido = CLng(texto) >= 1 And CLng(texto) <= 1000
End Function

Private Function FechaCSV(ByVal texto As String) As Date
    FechaCSV = DateSerial(CInt(Left$(texto, 4)), CInt(Mid$(texto, 6, 2)), CInt(Mid$(texto, 9, 2))) + _
        TimeSerial(CInt(Mid$(texto, 12, 2)), CInt(Mid$(texto, 15, 2)), CInt(Right$(texto, 2)))
End Function

Private Function FechaValida(ByVal texto As String) As Boolean
    On Error GoTo Fin
    If Len(texto) <> 19 Then Exit Function
    FechaValida = (Format$(FechaCSV(texto), "yyyy-mm-dd hh:nn:ss") = texto)
Fin:
End Function

Private Sub AgregarError(ByRef errores As String, ByVal fila As Long, ByVal descripcion As String)
    errores = errores & "Fila " & fila & ": " & descripcion & vbCrLf
End Sub

Private Sub Rechazar(ByVal ruta As String, ByVal errores As String)
    Dim stream As Object
    Set stream = CreateObject("ADODB.Stream")
    stream.Type = 2: stream.Charset = "utf-8": stream.Open
    stream.WriteText errores
    stream.SaveToFile ruta & ".errores.txt", 2
    stream.Close
    Err.Raise vbObjectError + 117, , "No se modifico la plantilla. Corrige los errores del archivo:" & vbCrLf & ruta & ".errores.txt" & vbCrLf & Left$(errores, 600)
End Sub

Private Function FilaVacia(ByVal fila As Collection) As Boolean
    Dim valor As Variant
    FilaVacia = True
    For Each valor In fila
        If Len(Trim$(CStr(valor))) > 0 Then FilaVacia = False: Exit Function
    Next valor
End Function

Private Function LeerUTF8(ByVal ruta As String) As String
    Dim stream As Object
    Set stream = CreateObject("ADODB.Stream")
    stream.Type = 2: stream.Charset = "utf-8": stream.Open
    stream.LoadFromFile ruta
    LeerUTF8 = stream.ReadText
    stream.Close
    If Left$(LeerUTF8, 1) = ChrW(&HFEFF) Then LeerUTF8 = Mid$(LeerUTF8, 2)
End Function

Private Function LeerCSV(ByVal texto As String) As Collection
    Dim filas As New Collection, fila As New Collection
    Dim i As Long, estado As Long, ch As String, valor As String
    ' 0 inicio, 1 sin comillas, 2 entre comillas, 3 comilla de cierre.
    For i = 1 To Len(texto)
        ch = Mid$(texto, i, 1)
        If estado = 2 Then
            If ch = """" Then
                If Mid$(texto, i + 1, 1) = """" Then
                    valor = valor & """": i = i + 1
                Else
                    estado = 3
                End If
            Else
                valor = valor & ch
            End If
        ElseIf ch = "," Then
            fila.Add valor: valor = "": estado = 0
        ElseIf ch = vbCr Or ch = vbLf Then
            fila.Add valor: filas.Add fila: Set fila = New Collection
            valor = "": estado = 0
            If ch = vbCr And Mid$(texto, i + 1, 1) = vbLf Then i = i + 1
        ElseIf estado = 3 Then
            If ch <> " " And ch <> vbTab Then Err.Raise vbObjectError + 117, , "CSV invalido: caracteres despues de comillas de cierre."
        ElseIf ch = """" Then
            If estado <> 0 Then Err.Raise vbObjectError + 117, , "CSV invalido: comillas dentro de campo sin escapar."
            estado = 2
        Else
            valor = valor & ch: estado = 1
        End If
    Next i
    If estado = 2 Then Err.Raise vbObjectError + 117, , "CSV invalido: comillas sin cerrar."
    If fila.Count > 0 Or Len(valor) > 0 Or estado <> 0 Then fila.Add valor: filas.Add fila
    Set LeerCSV = filas
End Function
