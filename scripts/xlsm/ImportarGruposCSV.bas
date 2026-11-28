Attribute VB_Name = "ImportarGruposCSV"
Option Explicit

Public Sub ImportarCSVGruposYHorarios()
    Dim ruta As Variant, mensaje As String
    ruta = Application.GetOpenFilename("Archivos CSV (*.csv),*.csv", , "Selecciona grupos y horarios exportados")
    If VarType(ruta) = vbBoolean Then Exit Sub
    On Error GoTo Fallo
    mensaje = ActualizarGruposDesdeCSV(CStr(ruta))
    MsgBox mensaje, vbInformation, "Importar grupos y horarios"
    Exit Sub
Fallo:
    MsgBox Err.Description, vbExclamation, "No se importaron los grupos"
End Sub

Public Function ActualizarGruposDesdeCSV(ByVal ruta As String) As String
    Dim g As Worksheet, h As Worksheet, tg As ListObject, th As ListObject
    Dim filas As Collection, cab As Collection, fila As Collection
    Dim columnas As Object, idsCSV As Object, idsLocales As Object, nombresAntes As Object
    Dim nombresFinales As Object, nombresHorarios As Object, clavesTipo As Object, tipoHorario As String, claveHorario As String
    Dim salidaG() As Variant, salidaH() As Variant, origenG() As Long, origenH() As Long
    Dim originalG As Variant, originalH As Variant, formatoG() As String, formatoH() As String
    Dim formulaG() As Boolean, formulaH() As Boolean, limitesG As Long, limitesH As Long
    Dim viejasG As Long, viejasH As Long, cg As Long, ch As Long, capacidadG As Long, capacidadH As Long
    Dim i As Long, j As Long, registro As Long, id As String, nombre As String, valor As String
    Dim dias As Variant, requeridos As Variant, dato As Variant, hayHorario As Boolean
    Dim errores As String, errorFila As String, copia As String, fs As Object, aplicado As Boolean
    Dim eventos As Boolean, pantalla As Boolean, descripcion As String, clave As String
    Dim localesG As Long, localesH As Long, importadosG As Long, importadosH As Long, contador As Long
    Dim listaGrupos As Name, referenciaLista As String
    eventos = Application.EnableEvents: pantalla = Application.ScreenUpdating
    On Error GoTo Fallo
    If ThisWorkbook.ReadOnly Then Err.Raise vbObjectError + 117, , "La plantilla esta en solo lectura."
    Set g = ThisWorkbook.Worksheets("Grupos")
    Set h = ThisWorkbook.Worksheets("Grupos-Horarios")
    If g.ProtectContents Or h.ProtectContents Then Err.Raise vbObjectError + 117, , "Las hojas de grupos no deben estar protegidas."
    Set tg = g.ListObjects(1): Set th = h.ListObjects(1)
    If tg.Range.Row <> 4 Or tg.Range.Column <> 1 Or tg.ListColumns.Count <> 6 Then _
        Err.Raise vbObjectError + 117, , "La tabla de Grupos debe tener 6 columnas: Clave Grupo, Nombre, Hora Entrada, Hora Salida, Activo y Fecha de Registro."
    If th.Range.Row <> 4 Or th.Range.Column <> 1 Or th.ListColumns.Count <> 9 Then _
        Err.Raise vbObjectError + 117, , "La tabla de Grupos-Horarios debe tener 9 columnas: Nombre, Tipo Horario, Lunes a Viernes, Activo y Fecha de Registro."
    Set filas = LeerCSV(LeerUTF8(ruta))
    If filas.Count < 2 Then Err.Raise vbObjectError + 117, , "El CSV no contiene grupos. No se cambio la plantilla."
    Set cab = filas(1)
    Set columnas = DiccionarioGrupos()
    For j = 1 To cab.Count
        clave = Trim$(CStr(cab(j)))
        If columnas.Exists(clave) Then Err.Raise vbObjectError + 117, , "Columna duplicada: " & clave
        columnas.Add clave, j
    Next j
    requeridos = Split("idGrupo,nombre,horaEntrada,horaSalida,activo,fechaCreacion,tipoHorario,horario.lunes,horario.martes,horario.miercoles,horario.jueves,horario.viernes,horario.activo,horario.fechaRegistro", ",")
    dias = Split("lunes,martes,miercoles,jueves,viernes", ",")
    For Each dato In requeridos
        If Not columnas.Exists(CStr(dato)) Then AgregarError errores, 1, "Falta columna " & CStr(dato)
    Next dato
    If Len(errores) > 0 Then Rechazar ruta, errores

    viejasG = tg.Range.Rows.Count - 1: viejasH = th.Range.Rows.Count - 1
    capacidadG = viejasG + filas.Count: capacidadH = viejasH + filas.Count
    ReDim salidaG(1 To capacidadG, 1 To 6): ReDim salidaH(1 To capacidadH, 1 To 9)
    ReDim origenG(1 To capacidadG): ReDim origenH(1 To capacidadH)
    originalG = g.Range("A5:F" & capacidadG + 4).Formula
    originalH = h.Range("A5:I" & capacidadH + 4).Formula
    ReDim formatoG(1 To capacidadG, 1 To 6): ReDim formatoH(1 To capacidadH, 1 To 9)
    ReDim formulaG(1 To capacidadG, 1 To 6): ReDim formulaH(1 To capacidadH, 1 To 9)
    For i = 1 To capacidadG
        For j = 1 To 6
            formatoG(i, j) = g.Cells(i + 4, j).NumberFormat
            formulaG(i, j) = g.Cells(i + 4, j).HasFormula
        Next j
    Next i
    For i = 1 To capacidadH
        For j = 1 To 9
            formatoH(i, j) = h.Cells(i + 4, j).NumberFormat
            formulaH(i, j) = h.Cells(i + 4, j).HasFormula
        Next j
    Next i
    Set idsLocales = DiccionarioGrupos(): Set nombresAntes = DiccionarioGrupos()
    For i = 1 To viejasG
        id = Trim$(CStr(g.Cells(i + 4, 1).Value2))
        nombre = Trim$(CStr(g.Cells(i + 4, 2).Value2))
        If Len(id) > 0 Then
            If Not IDValido(id) Then Err.Raise vbObjectError + 117, , "ID local invalido en Grupos, fila " & i + 4
            id = CStr(CLng(id))
            If idsLocales.Exists(id) Then Err.Raise vbObjectError + 117, , "ID duplicado en Grupos: " & id
            idsLocales.Add id, True
        End If
        If Len(nombre) > 0 Then
            If nombresAntes.Exists(nombre) Then Err.Raise vbObjectError + 117, , "Nombre local duplicado: " & nombre
            nombresAntes.Add nombre, id
        End If
    Next i

    Set idsCSV = DiccionarioGrupos(): Set nombresFinales = DiccionarioGrupos()
    Set nombresHorarios = DiccionarioGrupos()
    Set clavesTipo = DiccionarioGrupos()
    For registro = 2 To filas.Count
        Set fila = filas(registro)
        If Not FilaVacia(fila) Then
            errorFila = ""
            If fila.Count <> cab.Count Then
                AgregarError errorFila, registro, "Cantidad de columnas incorrecta"
            Else
                id = Campo(fila, columnas, "idGrupo")
                nombre = Campo(fila, columnas, "nombre")
                If Not IDValido(id) Then
                    AgregarError errorFila, registro, "idGrupo debe estar entre 1 y 1000"
                Else
                    id = CStr(CLng(id))
                    If idsCSV.Exists(id) Then
                        If idsCSV(id) <> nombre Then AgregarError errorFila, registro, "El idGrupo aparece con nombres distintos: " & id
                    End If
                End If
                If Len(nombre) = 0 Then AgregarError errorFila, registro, "Falta nombre"
                If nombresFinales.Exists(nombre) Then
                    If nombresFinales(nombre) <> id Then AgregarError errorFila, registro, "Nombre de grupo duplicado: " & nombre
                End If
                If Not HoraValidaGrupo(Campo(fila, columnas, "horaSalida")) Then AgregarError errorFila, registro, "horaSalida invalida, usa HH:mm"
                valor = CampoOpcionalGrupo(fila, columnas, "horaEntrada")
                If Not HoraValidaGrupo(valor) Then AgregarError errorFila, registro, "horaEntrada invalida, usa HH:mm"
                valor = LCase$(Campo(fila, columnas, "activo"))
                If valor <> "true" And valor <> "false" Then AgregarError errorFila, registro, "activo debe ser true o false"
                valor = Campo(fila, columnas, "fechaCreacion")
                If Len(valor) > 0 Then
                    If Not FechaValida(valor) Then AgregarError errorFila, registro, "fechaCreacion invalida"
                End If
                hayHorario = False
                tipoHorario = UCase$(CampoOpcionalGrupo(fila, columnas, "tipoHorario"))
                If Len(tipoHorario) = 0 Then tipoHorario = "SALIDA"
                If tipoHorario <> "ENTRADA" And tipoHorario <> "SALIDA" Then AgregarError errorFila, registro, "tipoHorario debe ser ENTRADA o SALIDA"
                For j = 0 To 4
                    valor = CampoOpcionalGrupo(fila, columnas, "horario." & dias(j))
                    If Len(valor) > 0 Then hayHorario = True
                    If Not HoraValidaGrupo(valor) Then AgregarError errorFila, registro, "Hora invalida en horario." & dias(j)
                Next j
                valor = LCase$(CampoOpcionalGrupo(fila, columnas, "horario.activo"))
                If Len(valor) > 0 Then
                    hayHorario = True
                    If valor <> "true" And valor <> "false" Then AgregarError errorFila, registro, "horario.activo debe ser true o false"
                End If
                valor = CampoOpcionalGrupo(fila, columnas, "horario.fechaRegistro")
                If Len(valor) > 0 Then
                    hayHorario = True
                    If Not FechaValida(valor) Then AgregarError errorFila, registro, "horario.fechaRegistro invalida"
                End If
                If Len(errorFila) = 0 Then
                    If Not idsCSV.Exists(id) Then
                        idsCSV.Add id, nombre: nombresFinales(nombre) = id
                        cg = cg + 1
                        salidaG(cg, 1) = id: salidaG(cg, 2) = nombre
                        salidaG(cg, 3) = HoraExcelGrupo(Campo(fila, columnas, "horaEntrada"))
                        If Len(Campo(fila, columnas, "horaEntrada")) = 0 Then salidaG(cg, 3) = CDbl(TimeSerial(7, 0, 0))
                        salidaG(cg, 4) = HoraExcelGrupo(Campo(fila, columnas, "horaSalida"))
                        salidaG(cg, 5) = (LCase$(Campo(fila, columnas, "activo")) = "true")
                        salidaG(cg, 6) = FechaExcelGrupo(Campo(fila, columnas, "fechaCreacion"))
                    End If
                    If hayHorario Then
                        claveHorario = id & "|" & tipoHorario
                        If clavesTipo.Exists(claveHorario) Then AgregarError errores, registro, "Horario " & tipoHorario & " duplicado para grupo " & id
                        If Not clavesTipo.Exists(claveHorario) Then
                        clavesTipo.Add claveHorario, True
                        ch = ch + 1: salidaH(ch, 1) = nombre
                        For j = 0 To 4
                            salidaH(ch, j + 3) = HoraExcelGrupo(CampoOpcionalGrupo(fila, columnas, "horario." & dias(j)))
                        Next j
                        salidaH(ch, 2) = tipoHorario
                        salidaH(ch, 8) = (LCase$(CampoOpcionalGrupo(fila, columnas, "horario.activo")) <> "false")
                        salidaH(ch, 9) = FechaExcelGrupo(CampoOpcionalGrupo(fila, columnas, "horario.fechaRegistro"))
                        End If
                    End If
                End If
            End If
            errores = errores & errorFila
        End If
    Next registro
    If Len(errores) > 0 Then Rechazar ruta, errores
    If cg = 0 Then Err.Raise vbObjectError + 117, , "El CSV no contiene grupos."
    ' Workbook schema is validated before import; do not shift or rewrite headers.
    importadosG = cg: importadosH = ch
    On Error Resume Next
    Set listaGrupos = ThisWorkbook.Names("ListaNombresGrupos")
    Err.Clear
    On Error GoTo Fallo
    If Not listaGrupos Is Nothing Then referenciaLista = listaGrupos.RefersTo

    ' Conservar al final los grupos exclusivos de Excel, incluso los que no tienen ID.
    For i = 1 To viejasG
        id = Trim$(CStr(g.Cells(i + 4, 1).Value2))
        nombre = Trim$(CStr(g.Cells(i + 4, 2).Value2))
        If Len(id) > 0 Then id = CStr(CLng(id))
        If (Len(id) > 0 Or Len(nombre) > 0) And Not idsCSV.Exists(id) Then
            If Len(nombre) > 0 Then
                If nombresFinales.Exists(nombre) Then Err.Raise vbObjectError + 117, , "Un grupo local distinto usa el nombre del CSV: " & nombre & ". Revisa antes de importar."
                nombresFinales.Add nombre, id
            End If
            cg = cg + 1: localesG = localesG + 1: origenG(cg) = i
            For j = 1 To 6: salidaG(cg, j) = g.Cells(i + 4, j).Value2: Next j
        End If
    Next i
    ' Horarios de grupos incluidos en CSV se sustituyen por su configuracion CSV.
    ' Si el CSV no contiene configuracion para ese grupo, no se deja un horario viejo.
    For i = 1 To viejasH
        nombre = Trim$(CStr(h.Cells(i + 4, 1).Value2))
        If Len(nombre) > 0 Then
            id = ""
            If nombresAntes.Exists(nombre) Then id = nombresAntes(nombre)
            If Len(id) = 0 And nombresFinales.Exists(nombre) Then id = nombresFinales(nombre)
            claveHorario = id & "|" & UCase$(Trim$(CStr(h.Cells(i + 4, 2).Value2)))
            If Right$(claveHorario, 1) = "|" Then claveHorario = id & "|SALIDA"
            If Not clavesTipo.Exists(claveHorario) Then
                If nombresHorarios.Exists(claveHorario) Then Err.Raise vbObjectError + 117, , "Horario local duplicado: " & nombre
                nombresHorarios.Add claveHorario, True
                ch = ch + 1: localesH = localesH + 1: origenH(ch) = i
                For j = 1 To 9: salidaH(ch, j) = h.Cells(i + 4, j).Value2: Next j
            End If
        End If
    Next i

    Set fs = CreateObject("Scripting.FileSystemObject")
    copia = ThisWorkbook.Path & Application.PathSeparator & "Plantilla_Respaldo_Grupos_" & Format$(Now, "yyyymmdd_hhnnss")
    contador = 0
    Do While fs.FileExists(copia & IIf(contador = 0, "", "_" & contador) & ".xlsm")
        contador = contador + 1
    Loop
    copia = copia & IIf(contador = 0, "", "_" & contador) & ".xlsm"
    ThisWorkbook.SaveCopyAs copia
    Application.EnableEvents = False: Application.ScreenUpdating = False: aplicado = True
    If cg > viejasG Then tg.Resize g.Range("A4:F" & cg + 4)
    If ch > viejasH Then th.Resize h.Range("A4:I" & ch + 4)
    g.Range("A5:F" & Application.Max(viejasG, cg) + 4).ClearContents
    h.Range("A5:I" & Application.Max(viejasH, ch) + 4).ClearContents
    For i = 1 To cg
        For j = 1 To 6
            If origenG(i) > 0 Then
                g.Cells(i + 4, j).NumberFormat = formatoG(origenG(i), j)
                If formulaG(origenG(i), j) Then
                    g.Cells(i + 4, j).Formula = originalG(origenG(i), j)
                Else
                    g.Cells(i + 4, j).Value2 = salidaG(i, j)
                End If
            Else
                If j <= 2 Then g.Cells(i + 4, j).NumberFormat = "@"
                If j = 3 Or j = 4 Then g.Cells(i + 4, j).NumberFormat = "hh:mm"
                If j = 6 Then g.Cells(i + 4, j).NumberFormat = "dd/mm/yyyy hh:mm:ss"
                g.Cells(i + 4, j).Value2 = salidaG(i, j)
            End If
        Next j
    Next i
    For i = 1 To ch
        For j = 1 To 9
            If origenH(i) > 0 Then
                h.Cells(i + 4, j).NumberFormat = formatoH(origenH(i), j)
                If formulaH(origenH(i), j) Then
                    h.Cells(i + 4, j).Formula = originalH(origenH(i), j)
                Else
                    h.Cells(i + 4, j).Value2 = salidaH(i, j)
                End If
            Else
                If j <= 2 Then h.Cells(i + 4, j).NumberFormat = "@"
                If j >= 3 And j <= 7 Then h.Cells(i + 4, j).NumberFormat = "hh:mm"
                If j = 9 Then h.Cells(i + 4, j).NumberFormat = "dd/mm/yyyy hh:mm:ss"
                h.Cells(i + 4, j).Value2 = salidaH(i, j)
            End If
        Next j
    Next i
    If Not listaGrupos Is Nothing Then listaGrupos.RefersTo = "='Grupos'!$B$5:$B$" & Application.Max(viejasG, cg) + 4
    Application.EnableEvents = eventos: Application.ScreenUpdating = pantalla
    ActualizarGruposDesdeCSV = "Importados: " & importadosG & " grupos y " & importadosH & " horarios." & vbCrLf & _
        "Conservados al final: " & localesG & " grupos y " & localesH & " horarios locales." & vbCrLf & _
        "Respaldo: " & copia & vbCrLf & "Revisa y guarda el XLSM."
    Exit Function
Fallo:
    descripcion = Err.Description
    On Error Resume Next
    If aplicado Then
        If Not listaGrupos Is Nothing Then listaGrupos.RefersTo = referenciaLista
        g.Range("A5:F" & capacidadG + 4).Formula = originalG
        h.Range("A5:I" & capacidadH + 4).Formula = originalH
        tg.Resize g.Range("A4:F" & viejasG + 4): th.Resize h.Range("A4:I" & viejasH + 4)
        For i = 1 To capacidadG
            For j = 1 To 6: g.Cells(i + 4, j).NumberFormat = formatoG(i, j): Next j
        Next i
        For i = 1 To capacidadH
            For j = 1 To 9: h.Cells(i + 4, j).NumberFormat = formatoH(i, j): Next j
        Next i
    End If
    Application.EnableEvents = eventos: Application.ScreenUpdating = pantalla
    On Error GoTo 0
    Err.Raise vbObjectError + 117, "ImportarGruposCSV", descripcion
End Function

Private Function DiccionarioGrupos() As Object
    Set DiccionarioGrupos = CreateObject("Scripting.Dictionary")
    DiccionarioGrupos.CompareMode = vbTextCompare
End Function

Private Function CampoOpcionalGrupo(ByVal fila As Collection, ByVal columnas As Object, ByVal nombre As String) As String
    If columnas.Exists(nombre) Then CampoOpcionalGrupo = Trim$(CStr(fila(columnas(nombre))))
End Function

Private Function HoraValidaGrupo(ByVal texto As String) As Boolean
    If Len(texto) = 0 Then HoraValidaGrupo = True: Exit Function
    If Not texto Like "##:##" Then Exit Function
    HoraValidaGrupo = CInt(Left$(texto, 2)) <= 23 And CInt(Right$(texto, 2)) <= 59
End Function

Private Function HoraExcelGrupo(ByVal texto As String) As Variant
    HoraExcelGrupo = ""
    If Len(texto) > 0 Then HoraExcelGrupo = CDbl(TimeSerial(CInt(Left$(texto, 2)), CInt(Right$(texto, 2)), 0))
End Function

Private Function FechaExcelGrupo(ByVal texto As String) As Variant
    FechaExcelGrupo = ""
    If Len(texto) > 0 Then FechaExcelGrupo = CDbl(FechaCSV(texto))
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
