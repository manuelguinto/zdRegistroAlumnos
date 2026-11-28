package mx.edu.cetis117.asistencia.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.*;
import org.springframework.stereotype.Service;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class RetardoService {
    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private final Firestore firestore;
    private final HorarioGrupoService horarios;
    public RetardoService(Firestore firestore, HorarioGrupoService horarios) { this.firestore = firestore; this.horarios = horarios; }

    public Map<String, Object> consultar(LocalDate fecha) throws Exception {
        Instant inicio = fecha.atStartOfDay(ZONA).toInstant(), fin = fecha.plusDays(1).atStartOfDay(ZONA).toInstant();
        QuerySnapshot registros = firestore.collection("registro")
                .whereGreaterThanOrEqualTo("fechaHoraEntrada", Timestamp.ofTimeSecondsAndNanos(inicio.getEpochSecond(), inicio.getNano()))
                .whereLessThan("fechaHoraEntrada", Timestamp.ofTimeSecondsAndNanos(fin.getEpochSecond(), fin.getNano())).get().get();
        Map<String, DocumentSnapshot> alumnos = new HashMap<>();
        for (DocumentSnapshot alumno : firestore.collection("alumnos").whereEqualTo("activo", true).get().get().getDocuments())
            alumnos.put(String.valueOf(alumno.get("fingerprintId")), alumno);
        Map<String, String> horaGrupo = new HashMap<>(), nombreGrupo = new HashMap<>();
        List<Map<String, Object>> retardos = new ArrayList<>();
        for (DocumentSnapshot registro : registros.getDocuments()) {
            Object marca = registro.get("fechaHoraEntrada");
            if (!(marca instanceof Timestamp timestamp)) continue;
            String huella = String.valueOf(registro.get("fingerprintId"));
            DocumentSnapshot alumno = alumnos.get(huella);
            if (alumno == null) continue;
            String idGrupo = String.valueOf(alumno.get("idGrupo"));
            if (!horaGrupo.containsKey(idGrupo)) {
                DocumentSnapshot grupo = firestore.collection("grupo").document(idGrupo).get().get();
                String base = grupo.exists() ? Objects.toString(grupo.get("horarioEntrada"), "") : "";
                horaGrupo.put(idGrupo, horarios.horaEntrada(idGrupo, base, fecha));
                nombreGrupo.put(idGrupo, grupo.exists() ? Objects.toString(grupo.get("nombre"), "") : "");
            }
            String programada = horaGrupo.get(idGrupo);
            if (programada == null || programada.isBlank()) continue;
            LocalTime horaReal = timestamp.toDate().toInstant().atZone(ZONA).toLocalTime();
            LocalTime horaProgramada = LocalTime.parse(programada);
            long minutos = ChronoUnit.MINUTES.between(horaProgramada, horaReal);
            if (minutos <= 0) continue;
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("fecha", fecha.toString());
            fila.put("idAlumno", Objects.toString(alumno.get("idAlumno"), huella));
            fila.put("nombre", Objects.toString(alumno.get("nombreCompleto"), String.join(" ", Objects.toString(alumno.get("nombre"), ""), Objects.toString(alumno.get("apellidoPaterno"), ""), Objects.toString(alumno.get("apellidoMaterno"), "")).trim()));
            fila.put("idGrupo", idGrupo); fila.put("nombreGrupo", nombreGrupo.get(idGrupo));
            fila.put("horaProgramada", programada); fila.put("horaEntrada", horaReal.toString().substring(0, 5)); fila.put("minutosRetardo", minutos);
            retardos.add(fila);
        }
        retardos.sort(Comparator.comparing(x -> Objects.toString(x.get("nombre"), ""), String.CASE_INSENSITIVE_ORDER));
        return Map.of("fecha", fecha.toString(), "criterio", "Entrada posterior a la hora efectiva del grupo; solo informativo", "retardos", retardos);
    }
}
