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
    public static final List<String> TIPOS = List.of("ENTRADA", "SALIDA");
    private final Firestore firestore;

    public HorarioGrupoService(Firestore firestore) { this.firestore = firestore; }

    public List<QueryDocumentSnapshot> documentos(String idGrupo) throws Exception {
        return firestore.collection("horarioGrupo").whereEqualTo("idGrupo", idGrupo).get().get().getDocuments();
    }

    private static String tipo(DocumentSnapshot doc) {
        String tipo = doc.getString("tipoHorario");
        return tipo == null || tipo.isBlank() ? "SALIDA" : tipo.trim().toUpperCase(Locale.ROOT);
    }

    public Map<String, Object> obtener(String idGrupo) throws Exception { return obtener(idGrupo, "SALIDA"); }

    public Map<String, Object> obtener(String idGrupo, String tipoHorario) throws Exception {
        String tipoBuscado = normalizarTipo(tipoHorario);
        List<QueryDocumentSnapshot> docs = documentos(idGrupo).stream().filter(d -> tipo(d).equals(tipoBuscado)).toList();
        if (docs.size() > 1) throw new IllegalArgumentException("Solo puede existir un horario " + tipoBuscado + " para el grupo " + idGrupo + ". Corrige los duplicados.");
        var activos = docs.stream().filter(d -> Boolean.TRUE.equals(d.getBoolean("activo"))).toList();
        if (activos.size() > 1) throw new IllegalArgumentException("Hay varios horarios activos de tipo " + tipoBuscado + " para el grupo " + idGrupo + ". Corrige los duplicados.");
        DocumentSnapshot doc = !activos.isEmpty() ? activos.getFirst() : docs.stream().sorted(Comparator.comparing(DocumentSnapshot::getId)).findFirst().orElse(null);
        Map<String, Object> salida = new LinkedHashMap<>();
        salida.put("idGrupo", idGrupo);
        salida.put("tipoHorario", tipoBuscado);
        salida.put("configurado", doc != null);
        salida.put("fechaRegistro", doc == null ? null : doc.get("fechaRegistro"));
        salida.put("activo", doc != null && Boolean.TRUE.equals(doc.getBoolean("activo")));
        for (String dia : DIAS) salida.put(dia, doc == null ? "" : Objects.toString(doc.get(dia), ""));
        return salida;
    }

    public String horaSalida(String idGrupo, String predeterminada, LocalDate fecha) throws Exception {
        return resolver(predeterminada, obtener(idGrupo, "SALIDA"), fecha);
    }

    public String horaEntrada(String idGrupo, String predeterminada, LocalDate fecha) throws Exception {
        return resolver(predeterminada, obtener(idGrupo, "ENTRADA"), fecha);
    }

    public Map<String, Object> resumenSemanal(String idGrupo) throws Exception {
        DocumentSnapshot grupo = firestore.collection("grupo").document(idGrupo).get().get();
        if (!grupo.exists()) {
            var docs = firestore.collection("grupo").whereEqualTo("idGrupo", idGrupo).limit(1).get().get().getDocuments();
            if (docs.isEmpty() && idGrupo.matches("[0-9]+")) docs = firestore.collection("grupo").whereEqualTo("idGrupo", Long.parseLong(idGrupo)).limit(1).get().get().getDocuments();
            grupo = docs.isEmpty() ? null : docs.getFirst();
        }
        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("idGrupo", idGrupo);
        resumen.put("nombreGrupo", grupo == null ? "Grupo no disponible" : Objects.toString(grupo.get("nombre"), ""));
        String defaultSalida = grupo == null ? "" : Objects.toString(grupo.get("horaSalida"), "");
        String defaultEntrada = grupo == null ? "" : Objects.toString(grupo.get("horarioEntrada"), "");
        resumen.put("horaSalidaDefault", defaultSalida);
        resumen.put("horaEntradaDefault", defaultEntrada);
        Map<String, Object> salida = grupo == null ? Map.of() : obtener(idGrupo, "SALIDA");
        Map<String, Object> entrada = grupo == null ? Map.of() : obtener(idGrupo, "ENTRADA");
        for (String dia : DIAS) {
            resumen.put(dia, resolverDia(defaultSalida, salida, dia)); // compatibilidad React existente
            resumen.put("horaSalida." + dia, resolverDia(defaultSalida, salida, dia));
            resumen.put("horaEntrada." + dia, resolverDia(defaultEntrada, entrada, dia));
        }
        resumen.put("horarios", Map.of("ENTRADA", entrada, "SALIDA", salida));
        return resumen;
    }

    static String resolver(String predeterminada, Map<String, Object> horario, LocalDate fecha) {
        return resolverDia(predeterminada, horario, fecha.getDayOfWeek().getValue() <= 5 ? DIAS.get(fecha.getDayOfWeek().getValue() - 1) : null);
    }

    private static String resolverDia(String predeterminada, Map<String, Object> horario, String dia) {
        if (Boolean.TRUE.equals(horario.get("activo")) && dia != null) {
            String hora = Objects.toString(horario.get(dia), "").trim();
            if (!hora.isBlank()) return validarHora(hora);
        }
        return predeterminada;
    }

    public static String normalizarTipo(String valor) {
        String tipo = Objects.toString(valor, "SALIDA").trim().toUpperCase(Locale.ROOT);
        if (tipo.isBlank()) tipo = "SALIDA";
        if (!TIPOS.contains(tipo)) throw new IllegalArgumentException("tipoHorario debe ser ENTRADA o SALIDA");
        return tipo;
    }

    public static String validarHora(String valor) {
        if (valor.isBlank()) return "";
        if (!valor.matches("[0-9]{2}:[0-9]{2}")) throw new IllegalArgumentException("Horario semanal invalido: usa HH:mm");
        try { return LocalTime.parse(valor).toString(); }
        catch (RuntimeException ex) { throw new IllegalArgumentException("Horario semanal invalido: " + valor); }
    }

    public record Escritura(DocumentReference referencia, Map<String, Object> datos) {}

    public Escritura preparar(String idGrupo, Map<String, Object> campos) throws Exception {
        String tipoHorario = normalizarTipo(Objects.toString(campos.get("tipoHorario"), "SALIDA"));
        var docs = documentos(idGrupo).stream().filter(d -> tipo(d).equals(tipoHorario)).toList();
        if (docs.size() > 1) throw new IllegalArgumentException("Solo puede existir un horario " + tipoHorario + " para el grupo " + idGrupo);
        var activos = docs.stream().filter(d -> Boolean.TRUE.equals(d.getBoolean("activo"))).toList();
        if (activos.size() > 1) throw new IllegalArgumentException("Hay varios horarios activos de tipo " + tipoHorario + " para el grupo " + idGrupo);
        DocumentSnapshot anterior = !activos.isEmpty() ? activos.getFirst() : docs.stream().sorted(Comparator.comparing(DocumentSnapshot::getId)).findFirst().orElse(null);
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("idGrupo", idGrupo);
        datos.put("tipoHorario", tipoHorario);
        for (String dia : DIAS) datos.put(dia, validarHora(Objects.toString(campos.get(dia), "").trim()));
        datos.put("activo", campos.getOrDefault("activo", true));
        datos.put("fechaRegistro", anterior != null && anterior.get("fechaRegistro") != null ? anterior.get("fechaRegistro") : Timestamp.now());
        String docId = tipoHorario.equals("SALIDA") ? idGrupo : idGrupo + "_ENTRADA";
        return new Escritura(anterior == null ? firestore.collection("horarioGrupo").document(docId) : anterior.getReference(), datos);
    }

    public Map<String, Object> guardar(String idGrupo, Map<String, Object> campos) throws Exception {
        Escritura escritura = preparar(idGrupo, campos);
        escritura.referencia().set(escritura.datos(), SetOptions.merge()).get();
        return obtener(idGrupo, Objects.toString(campos.get("tipoHorario"), "SALIDA"));
    }

    public Map<String, Object> guardarAmbos(String idGrupo, List<?> configuraciones) throws Exception {
        if (configuraciones == null || configuraciones.size() != TIPOS.size())
            throw new IllegalArgumentException("Se requieren exactamente dos horarios: ENTRADA y SALIDA");
        Map<String, Escritura> escrituras = new LinkedHashMap<>();
        for (Object valor : configuraciones) {
            if (!(valor instanceof Map<?, ?> mapa))
                throw new IllegalArgumentException("Cada horario debe ser un objeto con tipoHorario y dias");
            Map<String, Object> campos = new LinkedHashMap<>();
            mapa.forEach((k, v) -> campos.put(Objects.toString(k), v));
            String tipoCapturado = Objects.toString(campos.get("tipoHorario"), "").trim();
            if (tipoCapturado.isBlank()) throw new IllegalArgumentException("Cada horario requiere tipoHorario");
            String tipoHorario = normalizarTipo(tipoCapturado);
            if (escrituras.containsKey(tipoHorario))
                throw new IllegalArgumentException("Solo se permite un horario " + tipoHorario + " por grupo");
            escrituras.put(tipoHorario, preparar(idGrupo, campos));
        }
        if (!escrituras.keySet().containsAll(TIPOS))
            throw new IllegalArgumentException("Se requiere un horario ENTRADA y uno SALIDA");
        WriteBatch batch = firestore.batch();
        for (Escritura escritura : escrituras.values())
            batch.set(escritura.referencia(), escritura.datos(), SetOptions.merge());
        batch.commit().get();
        return Map.of("idGrupo", idGrupo,
                "horarios", Map.of("ENTRADA", obtener(idGrupo, "ENTRADA"), "SALIDA", obtener(idGrupo, "SALIDA")));
    }
}
