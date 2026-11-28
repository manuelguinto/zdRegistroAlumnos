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
    Dim horas As Variant, valores(0 To 11) As String, resultado As String, registro As String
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
            If nombres.Exists(nombre) Then Err.Raise vbObjectError + 117, , "Nombre de grupo duplicado: " & nombre
            id = Trim$(CStr(grupos.Cells(fila, 1).Value2))
            If Len(id) = 0 Then Err.Raise vbObjectError + 117, , "Falta ID en Grupos, fila " & fila & ". Ejecuta COMPLETAR DATOS antes de exportar."
            If Not IDGrupoValido(id) Then Err.Raise vbObjectError + 117, , "ID invalido en Grupos, fila " & fila
            id = CStr(CLng(id))
            If ids.Exists(id) Then Err.Raise vbObjectError + 117, , "ID de grupo duplicado: " & id
            nombres.Add nombre, id: ids.Add id, True
            registro = HoraGrupoCSV(grupos.Cells(fila, 3).Value2, "Grupos fila " & fila)
            registro = BooleanoGrupoCSV(grupos.Cells(fila, 4).Value2, True)
        End If
    Next fila
    If nombres.Count = 0 Then Err.Raise vbObjectError + 117, , "No hay grupos para exportar."
    ' Cada nombre de Grupos-Horarios corresponde exactamente a un grupo.
    If Not horarios Is Nothing Then
        For fila = 5 To horarios.Cells(horarios.Rows.Count, "A").End(xlUp).Row
            nombre = Trim$(CStr(horarios.Cells(fila, 1).Value2))
            If Len(nombre) > 0 Then
                If Not nombres.Exists(nombre) Then Err.Raise vbObjectError + 117, , "El grupo de Grupos-Horarios no existe en Grupos: " & nombre
                If semanas.Exists(nombre) Then Err.Raise vbObjectError + 117, , "Horario duplicado para el grupo: " & nombre
                ReDim horas(0 To 6)
                For j = 0 To 4
                    horas(j) = HoraGrupoCSV(horarios.Cells(fila, j + 2).Value2, "Grupos-Horarios fila " & fila)
                Next j
                horas(5) = BooleanoGrupoCSV(horarios.Cells(fila, 7).Value2, False)
                horas(6) = FechaGrupoCSV(horarios.Cells(fila, 8).Value)
                semanas.Add nombre, horas
            End If
        Next fila
    End If
    resultado = "idGrupo,nombre,horaSalida,activo,fechaCreacion,horario.lunes,horario.martes,horario.miercoles,horario.jueves,horario.viernes,horario.activo,horario.fechaRegistro" & vbCrLf
    For fila = 5 To ultima
        nombre = Trim$(CStr(grupos.Cells(fila, 2).Value2))
        If Len(nombre) > 0 Then
            valores(0) = nombres(nombre): valores(1) = nombre
            valores(2) = HoraGrupoCSV(grupos.Cells(fila, 3).Value2, "Grupos fila " & fila)
            If Len(valores(2)) = 0 Then valores(2) = "14:00"
            valores(3) = BooleanoGrupoCSV(grupos.Cells(fila, 4).Value2, True)
            valores(4) = FechaGrupoCSV(grupos.Cells(fila, 5).Value)
            For j = 5 To 11: valores(j) = "": Next j
            If semanas.Exists(nombre) Then
                horas = semanas(nombre)
                For j = 0 To 6: valores(j + 5) = CStr(horas(j)): Next j
            End If
            For j = 0 To 11
                If j > 0 Then resultado = resultado & ","
                resultado = resultado & CampoGrupoCSV(valores(j))
            Next j
            resultado = resultado & vbCrLf
        End If
    Next fila
    CrearCSVGruposConHorarios = resultado
End Function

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
