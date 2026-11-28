package mx.edu.cetis117.asistencia.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.*;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Service
public class HorarioGrupoService {
    public static final List<String> DIAS = List.of("lunes", "martes", "miercoles", "jueves", "viernes");
    private final Firestore firestore;

    public HorarioGrupoService(Firestore firestore) { this.firestore = firestore; }

    public List<QueryDocumentSnapshot> documentos(String idGrupo) throws Exception {
        return firestore.collection("horarioGrupo").whereEqualTo("idGrupo", idGrupo).get().get().getDocuments();
    }

    public Map<String, Object> obtener(String idGrupo) throws Exception {
        var docs = documentos(idGrupo);
        var activos = docs.stream().filter(d -> Boolean.TRUE.equals(d.getBoolean("activo"))).toList();
        if (activos.size() > 1) throw new IllegalArgumentException("Hay varios horarios activos para el grupo " + idGrupo + ". Corrige los duplicados.");
        DocumentSnapshot doc = !activos.isEmpty() ? activos.getFirst()
                : docs.stream().sorted(Comparator.comparing(DocumentSnapshot::getId)).findFirst().orElse(null);
        Map<String, Object> salida = new LinkedHashMap<>();
        salida.put("idGrupo", idGrupo);
        salida.put("configurado", doc != null);
        salida.put("fechaRegistro", doc == null ? null : doc.get("fechaRegistro"));
        salida.put("activo", doc != null && Boolean.TRUE.equals(doc.getBoolean("activo")));
        for (String dia : DIAS) salida.put(dia, doc == null ? "" : Objects.toString(doc.get(dia), ""));
        return salida;
    }

    public String horaSalida(String idGrupo, String predeterminada, LocalDate fecha) throws Exception {
        // Fallos de Firestore se propagan; no adelantar una salida por una lectura fallida.
        return resolver(predeterminada, obtener(idGrupo), fecha);
    }

    public Map<String, Object> resumenSemanal(String idGrupo) throws Exception {
        DocumentSnapshot grupo = firestore.collection("grupo").document(idGrupo).get().get();
        if (!grupo.exists()) {
            var docs = firestore.collection("grupo").whereEqualTo("idGrupo", idGrupo).limit(1).get().get().getDocuments();
            if (docs.isEmpty() && idGrupo.matches("[0-9]+"))
                docs = firestore.collection("grupo").whereEqualTo("idGrupo", Long.parseLong(idGrupo)).limit(1).get().get().getDocuments();
            grupo = docs.isEmpty() ? null : docs.getFirst();
        }
        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("idGrupo", idGrupo);
        resumen.put("nombreGrupo", grupo == null ? "Grupo no disponible" : Objects.toString(grupo.get("nombre"), ""));
        String predeterminada = grupo == null ? "" : Objects.toString(grupo.get("horaSalida"), "");
        resumen.put("horaSalidaDefault", predeterminada);
        Map<String, Object> horario = grupo == null ? Map.of() : obtener(idGrupo);
        for (String dia : DIAS) resumen.put(dia, resolverDia(predeterminada, horario, dia));
        return resumen;
    }

    static String resolver(String predeterminada, Map<String, Object> horario, LocalDate fecha) {
        return resolverDia(predeterminada, horario, fecha.getDayOfWeek().getValue() <= 5
                ? DIAS.get(fecha.getDayOfWeek().getValue() - 1) : null);
    }

    private static String resolverDia(String predeterminada, Map<String, Object> horario, String dia) {
        if (Boolean.TRUE.equals(horario.get("activo")) && dia != null) {
            String hora = Objects.toString(horario.get(dia), "").trim();
            if (!hora.isBlank()) return validarHora(hora);
        }
        return predeterminada;
    }

    public static String validarHora(String valor) {
        if (valor.isBlank()) return "";
        if (!valor.matches("[0-9]{2}:[0-9]{2}")) throw new IllegalArgumentException("Horario semanal invalido: usa HH:mm");
        try { return LocalTime.parse(valor).toString(); }
        catch (RuntimeException ex) { throw new IllegalArgumentException("Horario semanal invalido: " + valor); }
    }

    public record Escritura(DocumentReference referencia, Map<String, Object> datos) {}

    public Escritura preparar(String idGrupo, Map<String, Object> campos) throws Exception {
        var docs = documentos(idGrupo);
        var activos = docs.stream().filter(d -> Boolean.TRUE.equals(d.getBoolean("activo"))).toList();
        if (activos.size() > 1) throw new IllegalArgumentException("Hay varios horarios activos para el grupo " + idGrupo);
        DocumentSnapshot anterior = !activos.isEmpty() ? activos.getFirst()
                : docs.stream().sorted(Comparator.comparing(DocumentSnapshot::getId)).findFirst().orElse(null);
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("idGrupo", idGrupo);
        for (String dia : DIAS) datos.put(dia, validarHora(Objects.toString(campos.get(dia), "").trim()));
        datos.put("activo", campos.getOrDefault("activo", true));
        datos.put("fechaRegistro", anterior != null && anterior.get("fechaRegistro") != null ? anterior.get("fechaRegistro") : Timestamp.now());
        return new Escritura(anterior == null ? firestore.collection("horarioGrupo").document(idGrupo) : anterior.getReference(), datos);
    }
}
