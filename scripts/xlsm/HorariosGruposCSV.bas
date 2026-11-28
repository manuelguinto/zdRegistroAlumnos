Attribute VB_Name = "HorariosGruposCSV"
Option Explicit

Public Sub ExportarCSVGruposConHorarios()
    Dim contenido As String, ruta As Variant, stream As Object
    On Error GoTo Fallo
    contenido = CrearCSVGruposConHorarios()
    ruta = Application.GetSaveAsFilename(InitialFileName:="grupos_CETis117.csv", _
        FileFilter:="Archivo CSV (*.csv), *.csv", Title:="Guardar grupos y horarios")
    If VarType(ruta) = vbBoolean Then Exit Sub
    Set stream = CreateObject("ADODB.Stream")
    stream.Type = 2: stream.Charset = "utf-8": stream.Open
    stream.WriteText contenido
    stream.SaveToFile CStr(ruta), 2
    stream.Close
    MsgBox "CSV de grupos y horarios generado correctamente.", vbInformation, "CETis 117"
    Exit Sub
Fallo:
    MsgBox Err.Description & vbCrLf & "No se genero el archivo.", vbExclamation, "CETis 117"
End Sub

Public Function CrearCSVGruposConHorarios() As String
    Dim grupos As Worksheet, horarios As Worksheet, fila As Long, j As Long, ultima As Long
    Dim nombres As Object, ids As Object, semanas As Object, maximo As Long, id As String, nombre As String
    Dim horas As Variant, valores(0 To 13) As String, resultado As String, registro As String, tipo As Variant, clave As String
    Dim encontroHorario As Boolean
    Set grupos = ThisWorkbook.Worksheets("Grupos")
    On Error Resume Next
    Set horarios = ThisWorkbook.Worksheets("Grupos-Horarios")
    On Error GoTo 0
    Set nombres = CreateObject("Scripting.Dictionary"): nombres.CompareMode = vbTextCompare
    Set ids = CreateObject("Scripting.Dictionary")
    Set semanas = CreateObject("Scripting.Dictionary"): semanas.CompareMode = vbTextCompare
    ultima = grupos.Cells(grupos.Rows.Count, "B").End(xlUp).Row
    If ultima < 5 Then Err.Raise vbObjectError + 117, , "No hay grupos para exportar."
    ' Primero validar todos los grupos, sin cambiar el libro.
    For fila = 5 To ultima
        nombre = Trim$(CStr(grupos.Cells(fila, 2).Value2))
        If Len(nombre) > 0 Then
            encontroHorario = False
            If nombres.Exists(nombre) Then Err.Raise vbObjectError + 117, , "Nombre de grupo duplicado: " & nombre
            id = Trim$(CStr(grupos.Cells(fila, 1).Value2))
            If Len(id) = 0 Then Err.Raise vbObjectError + 117, , "Falta ID en Grupos, fila " & fila & ". Ejecuta COMPLETAR DATOS antes de exportar."
            If Not IDGrupoValido(id) Then Err.Raise vbObjectError + 117, , "ID invalido en Grupos, fila " & fila
            id = CStr(CLng(id))
            If ids.Exists(id) Then Err.Raise vbObjectError + 117, , "ID de grupo duplicado: " & id
            nombres.Add nombre, id: ids.Add id, True
            registro = HoraGrupoCSV(grupos.Cells(fila, 3).Value2, "Hora de entrada, Grupos fila " & fila)
            registro = HoraGrupoCSV(grupos.Cells(fila, 4).Value2, "Hora de salida, Grupos fila " & fila)
            registro = BooleanoGrupoCSV(grupos.Cells(fila, 5).Value2, True)
        End If
    Next fila
    If nombres.Count = 0 Then Err.Raise vbObjectError + 117, , "No hay grupos para exportar."
    ' Cada nombre de Grupos-Horarios corresponde exactamente a un grupo.
    If Not horarios Is Nothing Then
        For fila = 5 To horarios.Cells(horarios.Rows.Count, "A").End(xlUp).Row
            nombre = Trim$(CStr(horarios.Cells(fila, 1).Value2))
            If Len(nombre) > 0 Then
                If Not nombres.Exists(nombre) Then Err.Raise vbObjectError + 117, , "El grupo de Grupos-Horarios no existe en Grupos: " & nombre
                tipo = UCase$(Trim$(CStr(horarios.Cells(fila, 2).Value2)))
                If Len(tipo) = 0 Then tipo = "SALIDA" ' Horarios anteriores sin tipoHorario son salida.
                If tipo <> "ENTRADA" And tipo <> "SALIDA" Then Err.Raise vbObjectError + 117, , "Tipo Horario debe ser ENTRADA o SALIDA, fila " & fila
                clave = nombre & "|" & tipo
                If semanas.Exists(clave) Then Err.Raise vbObjectError + 117, , "Horario " & tipo & " duplicado para el grupo: " & nombre
                ReDim horas(0 To 7)
                For j = 0 To 4
                    horas(j) = HoraGrupoCSV(horarios.Cells(fila, j + 3).Value2, "Grupos-Horarios fila " & fila)
                Next j
                horas(5) = BooleanoGrupoCSV(horarios.Cells(fila, 8).Value2, False)
                horas(6) = FechaGrupoCSV(horarios.Cells(fila, 9).Value)
                horas(7) = tipo
                semanas.Add clave, horas
            End If
        Next fila
    End If
    AsegurarColumnasTipoHorario grupos, horarios
    resultado = "idGrupo,nombre,horaEntrada,horaSalida,activo,fechaCreacion,tipoHorario,horario.lunes,horario.martes,horario.miercoles,horario.jueves,horario.viernes,horario.activo,horario.fechaRegistro" & vbCrLf
    For fila = 5 To ultima
        nombre = Trim$(CStr(grupos.Cells(fila, 2).Value2))
        If Len(nombre) > 0 Then
            valores(0) = nombres(nombre): valores(1) = nombre
    valores(2) = HoraGrupoCSV(grupos.Cells(fila, 3).Value2, "Hora de entrada predeterminada, Grupos fila " & fila)
            If Len(valores(2)) = 0 Then valores(2) = "07:00"
            valores(3) = HoraGrupoCSV(grupos.Cells(fila, 4).Value2, "Hora de salida, Grupos fila " & fila)
            If Len(valores(3)) = 0 Then valores(3) = "14:00"
            valores(4) = BooleanoGrupoCSV(grupos.Cells(fila, 5).Value2, True)
            valores(5) = FechaGrupoCSV(grupos.Cells(fila, 6).Value)
            For Each tipo In Array("ENTRADA", "SALIDA")
                clave = nombre & "|" & CStr(tipo)
                If semanas.Exists(clave) Then
                    encontroHorario = True: horas = semanas(clave)
                    valores(6) = CStr(tipo)
                    For j = 0 To 4: valores(j + 7) = CStr(horas(j)): Next j
                    valores(12) = CStr(horas(5)): valores(13) = CStr(horas(6))
                    For j = 0 To 13
                        If j > 0 Then resultado = resultado & ","
                        resultado = resultado & CampoGrupoCSV(valores(j))
                    Next j
                    resultado = resultado & vbCrLf
                End If
            Next tipo
            If Not encontroHorario Then
                For j = 6 To 13: valores(j) = "": Next j
                For j = 0 To 13
                    If j > 0 Then resultado = resultado & ","
                    resultado = resultado & CampoGrupoCSV(valores(j))
                Next j
                resultado = resultado & vbCrLf
            End If
        End If
    Next fila
    CrearCSVGruposConHorarios = resultado
End Function

Private Sub AsegurarColumnasTipoHorario(ByVal grupos As Worksheet, ByVal horarios As Worksheet)
    Dim tabla As ListObject
    On Error Resume Next
    Set tabla = grupos.ListObjects(1)
    On Error GoTo 0
    If Not tabla Is Nothing Then
        If tabla.ListColumns.Count <> 6 Then Err.Raise vbObjectError + 117, , "La tabla Grupos debe tener 6 columnas: Clave Grupo, Nombre, Hora Entrada, Hora Salida, Activo y Fecha de Registro."
        If UCase$(Trim$(CStr(grupos.Cells(4, 3).Value2))) <> "HORA ENTRADA" Or UCase$(Trim$(CStr(grupos.Cells(4, 4).Value2))) <> "HORA SALIDA" Then Err.Raise vbObjectError + 117, , "Revisa los encabezados de las columnas C y D de Grupos."
    End If
    If horarios Is Nothing Then Exit Sub
    Set tabla = Nothing
    On Error Resume Next
    Set tabla = horarios.ListObjects(1)
    On Error GoTo 0
    If Not tabla Is Nothing Then
        If tabla.ListColumns.Count <> 9 Then Err.Raise vbObjectError + 117, , "La tabla Grupos-Horarios debe tener 9 columnas desde A hasta I."
        If UCase$(Trim$(CStr(horarios.Cells(4, 2).Value2))) <> "TIPO HORARIO" Then Err.Raise vbObjectError + 117, , "Falta el encabezado Tipo Horario en la columna B de Grupos-Horarios."
    End If
End Sub

Private Function HoraGrupoCSV(ByVal valor As Variant, ByVal origen As String) As String
    Dim texto As String, minutos As Long, h As Long, m As Long
    texto = Trim$(CStr(valor))
    If Len(texto) = 0 Then Exit Function
    If VarType(valor) <> vbString And IsNumeric(valor) Then
        If CDbl(valor) < 0 Or CDbl(valor) >= 1 Then Err.Raise vbObjectError + 117, , "Hora fuera de rango: " & origen
        minutos = CLng(CDbl(valor) * 1440)
        If minutos > 1439 Then Err.Raise vbObjectError + 117, , "Hora fuera de rango: " & origen
        HoraGrupoCSV = Format$(TimeSerial(minutos \ 60, minutos Mod 60, 0), "hh:nn")
        Exit Function
    End If
    If Not texto Like "##:##" Then Err.Raise vbObjectError + 117, , "Hora invalida: " & origen & ". Usa HH:mm"
    h = CInt(Left$(texto, 2)): m = CInt(Right$(texto, 2))
    If h > 23 Or m > 59 Then Err.Raise vbObjectError + 117, , "Hora invalida: " & origen
    HoraGrupoCSV = texto
End Function

Private Function BooleanoGrupoCSV(ByVal valor As Variant, ByVal predeterminado As Boolean) As String
    Dim texto As String
    texto = LCase$(Trim$(CStr(valor)))
    If Len(texto) = 0 Then
        If predeterminado Then BooleanoGrupoCSV = "true" Else BooleanoGrupoCSV = "false"
    ElseIf texto = "true" Or texto = "verdadero" Or texto = "1" Or texto = "-1" Then
        BooleanoGrupoCSV = "true"
    ElseIf texto = "false" Or texto = "falso" Or texto = "0" Then
        BooleanoGrupoCSV = "false"
    Else
        Err.Raise vbObjectError + 117, , "Activo debe ser verdadero o falso."
    End If
End Function

Private Function IDGrupoValido(ByVal texto As String) As Boolean
    Dim i As Long
    If Len(texto) = 0 Or Len(texto) > 4 Then Exit Function
    For i = 1 To Len(texto)
        If Mid$(texto, i, 1) < "0" Or Mid$(texto, i, 1) > "9" Then Exit Function
    Next i
    IDGrupoValido = CLng(texto) >= 1 And CLng(texto) <= 1000
End Function

Private Function FechaGrupoCSV(ByVal valor As Variant) As String
    If Len(Trim$(CStr(valor))) = 0 Then Exit Function
    If Not IsDate(valor) Then Err.Raise vbObjectError + 117, , "Fecha de registro invalida."
    FechaGrupoCSV = Format$(CDate(valor), "yyyy-mm-dd hh:nn:ss")
End Function

Private Function CampoGrupoCSV(ByVal valor As String) As String
    CampoGrupoCSV = """" & Replace(valor, """", """""") & """"
End Function
