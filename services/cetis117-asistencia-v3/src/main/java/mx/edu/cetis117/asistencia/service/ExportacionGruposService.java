package mx.edu.cetis117.asistencia.service;

import com.google.cloud.firestore.*;
import mx.edu.cetis117.asistencia.util.FirestoreUtil;
import org.apache.commons.csv.*;
import org.springframework.stereotype.Service;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ExportacionGruposService {
    static final String[] COLUMNAS = {"idGrupo", "nombre", "horaEntrada", "horaSalida", "activo", "fechaCreacion", "tipoHorario",
            "horario.lunes", "horario.martes", "horario.miercoles", "horario.jueves", "horario.viernes", "horario.activo", "horario.fechaRegistro"};
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Firestore firestore;
    private final ImportacionService acceso;
    private final HorarioGrupoService horarios;
    public ExportacionGruposService(Firestore firestore, ImportacionService acceso, HorarioGrupoService horarios) {
        this.firestore = firestore; this.acceso = acceso; this.horarios = horarios;
    }
    public byte[] exportar(String codigo) throws Exception {
        acceso.autorizar(codigo);
        List<DocumentSnapshot> grupos = new ArrayList<>(firestore.collection("grupo").get().get().getDocuments());
        grupos.sort(Comparator.comparingInt(ExportacionGruposService::orden).thenComparing(ExportacionGruposService::id));
        StringWriter texto = new StringWriter(); texto.write('\uFEFF');
        try (CSVPrinter csv = new CSVPrinter(texto, CSVFormat.DEFAULT.builder().setHeader(COLUMNAS).get())) {
            for (DocumentSnapshot grupo : grupos) {
                String id = id(grupo);
                List<QueryDocumentSnapshot> documentos = horarios.documentos(id);
                List<String> tipos = new ArrayList<>();
                for (QueryDocumentSnapshot doc : documentos) {
                    String tipo = doc.getString("tipoHorario");
                    tipo = tipo == null || tipo.isBlank() ? "SALIDA" : tipo.trim().toUpperCase(Locale.ROOT);
                    if (HorarioGrupoService.TIPOS.contains(tipo) && !tipos.contains(tipo)) tipos.add(tipo);
                }
                if (tipos.isEmpty()) tipos.add("");
                for (String tipo : tipos) {
                    Map<String, Object> semanal = tipo.isBlank() ? Map.of() : horarios.obtener(id, tipo);
                    List<Object> fila = new ArrayList<>(List.of(id, Objects.toString(grupo.get("nombre"), ""),
                            Objects.toString(grupo.get("horarioEntrada"), ""), Objects.toString(grupo.get("horaSalida"), ""),
                            Objects.toString(grupo.get("activo"), ""), fecha(grupo.get("fechaCreacion")), tipo));
                    boolean configurado = Boolean.TRUE.equals(semanal.get("configurado"));
                    for (String dia : HorarioGrupoService.DIAS) fila.add(configurado ? Objects.toString(semanal.get(dia), "") : "");
                    fila.add(configurado ? Objects.toString(semanal.get("activo"), "") : "");
                    fila.add(configurado ? fecha(semanal.get("fechaRegistro")) : "");
                    csv.printRecord(fila);
                }
            }
        }
        return texto.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static String id(DocumentSnapshot doc) { String valor = Objects.toString(doc.get("idGrupo"), ""); return valor.isBlank() ? doc.getId() : valor; }
    private static int orden(DocumentSnapshot doc) { try { return Integer.parseInt(id(doc)); } catch (NumberFormatException ex) { return Integer.MAX_VALUE; } }
    private static String fecha(Object valor) {
        if (valor == null) return "";
        if (valor instanceof String texto) { if (texto.isBlank()) return ""; try { return LocalDateTime.parse(texto, FECHA).format(FECHA); } catch (java.time.format.DateTimeParseException ignorada) { } }
        return FirestoreUtil.toInstant(valor).atZone(ZoneId.of("America/Mexico_City")).format(FECHA);
    }
}
