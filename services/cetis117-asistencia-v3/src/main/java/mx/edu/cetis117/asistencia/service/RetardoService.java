package mx.edu.cetis117.asistencia.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class RetardoService {
    private static final Logger LOG = LoggerFactory.getLogger(RetardoService.class);
    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private final Firestore firestore;
    private final HorarioGrupoService horarios;
    private final AutorizacionService autorizaciones;

    public RetardoService(Firestore firestore, HorarioGrupoService horarios, AutorizacionService autorizaciones) {
        this.firestore = firestore;
        this.horarios = horarios;
        this.autorizaciones = autorizaciones;
    }

    /** Calcula el retardo al crear la entrada. La hora límite de autorización sustituye al horario regular. */
    public boolean calcularRetardo(LocalDate fecha, LocalTime horaRegistro, String iniciales,
                                   String idGrupo, String horarioEntradaPredeterminado) {
        try {
            DocumentSnapshot autorizacion = autorizaciones.buscarAutorizacionEntrada(iniciales, idGrupo);
            String horaLimite = autorizacion == null ? null : horaValida(autorizacion.get("horaEntradaLimite"));
            if ((horarioEntradaPredeterminado == null || horarioEntradaPredeterminado.isBlank())
                    && (horaLimite == null || horaLimite.isBlank())) {
                DocumentSnapshot grupo = buscarGrupo(idGrupo);
                horarioEntradaPredeterminado = grupo == null ? "" : Objects.toString(grupo.get("horarioEntrada"), "");
            }
            if (horaLimite == null) horaLimite = horarios.horaEntrada(idGrupo, horarioEntradaPredeterminado, fecha);
            if (horaLimite == null || horaLimite.isBlank()) return false;
            return horaRegistro.isAfter(LocalTime.parse(horaLimite));
        } catch (Exception exception) {
            // Un problema al leer el horario no debe impedir la captura de huella.
            LOG.warn("No se pudo evaluar el retardo del grupo {} para {}: {}", idGrupo, fecha, exception.getMessage());
            return false;
        }
    }

    public Map<String, Object> consultar(LocalDate fecha) throws Exception {
        Instant inicio = fecha.atStartOfDay(ZONA).toInstant();
        Instant fin = fecha.plusDays(1).atStartOfDay(ZONA).toInstant();
        QuerySnapshot registros = firestore.collection("registro")
                .whereGreaterThanOrEqualTo("fechaHoraEntrada", Timestamp.ofTimeSecondsAndNanos(inicio.getEpochSecond(), inicio.getNano()))
                .whereLessThan("fechaHoraEntrada", Timestamp.ofTimeSecondsAndNanos(fin.getEpochSecond(), fin.getNano())).get().get();

        Map<String, DocumentSnapshot> alumnos = new HashMap<>();
        for (DocumentSnapshot alumno : firestore.collection("alumnos").whereEqualTo("activo", true).get().get().getDocuments())
            alumnos.put(clave(alumno.get("fingerprintId")), alumno);
        Map<String, String> horarioGrupo = new HashMap<>(), nombreGrupo = new HashMap<>();
        Map<String, String> horaLimiteAlumno = new HashMap<>(), horaLimiteGrupo = new HashMap<>();
        cargarAutorizacionesEntrada(fecha, horaLimiteAlumno, horaLimiteGrupo);

        List<Map<String, Object>> retardos = new ArrayList<>();
        for (DocumentSnapshot registro : registros.getDocuments()) {
            Object marca = registro.get("fechaHoraEntrada");
            if (!(marca instanceof Timestamp timestamp)) continue;
            DocumentSnapshot alumno = alumnos.get(clave(registro.get("fingerprintId")));
            if (alumno == null) continue;

            String huella = clave(registro.get("fingerprintId"));
            String idGrupo = clave(alumno.get("idGrupo"));
            String iniciales = Objects.toString(alumno.get("iniciales"), "");
            if (!horarioGrupo.containsKey(idGrupo)) {
                DocumentSnapshot grupo = buscarGrupo(idGrupo);
                String predeterminada = grupo == null ? "" : Objects.toString(grupo.get("horarioEntrada"), "");
                horarioGrupo.put(idGrupo, horarios.horaEntrada(idGrupo, predeterminada, fecha));
                nombreGrupo.put(idGrupo, grupo == null ? "" : Objects.toString(grupo.get("nombre"), ""));
            }

            String programada = horaLimiteAlumno.get(normalizar(iniciales));
            if (programada == null) programada = horaLimiteGrupo.get(normalizar(idGrupo));
            if (programada == null) programada = horarioGrupo.get(idGrupo);
            LocalTime horaReal = timestamp.toDate().toInstant().atZone(ZONA).toLocalTime();
            long minutos = programada == null || programada.isBlank()
                    ? 0 : ChronoUnit.MINUTES.between(LocalTime.parse(programada), horaReal);

            Object marcado = registro.get("retardo");
            boolean esRetardo = marcado instanceof Boolean ? Boolean.TRUE.equals(marcado) : minutos > 0;
            if (!esRetardo) continue;

            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("fecha", fecha.toString());
            fila.put("idAlumno", Objects.toString(alumno.get("idAlumno"), huella));
            fila.put("iniciales", iniciales);
            fila.put("nombre", Objects.toString(alumno.get("nombreCompleto"), nombreCompleto(alumno)));
            fila.put("idGrupo", idGrupo);
            fila.put("nombreGrupo", nombreGrupo.get(idGrupo));
            fila.put("horaProgramada", programada == null ? "" : programada);
            fila.put("horaEntrada", horaReal.toString().substring(0, 5));
            fila.put("minutosRetardo", Math.max(0, minutos));
            fila.put("retardo", true);
            retardos.add(fila);
        }
        retardos.sort(Comparator.comparing(x -> Objects.toString(x.get("nombre"), ""), String.CASE_INSENSITIVE_ORDER));
        return Map.of("fecha", fecha.toString(), "criterio", "Se aplica al registrar la entrada; una autorización de entrada establece la hora límite", "retardos", retardos);
    }

    private void cargarAutorizacionesEntrada(LocalDate fecha, Map<String, String> alumnos, Map<String, String> grupos) throws Exception {
        for (DocumentSnapshot autorizacion : firestore.collection("autorizacionesSalida").get().get().getDocuments()) {
            if (!Boolean.TRUE.equals(autorizacion.getBoolean("activa"))) continue;
            if (!fecha.toString().equals(Objects.toString(autorizacion.get("fecha"), ""))) continue;
            if (!"ENTRADA".equals(AutorizacionService.obtenerTipoHorarioAutorizacion(autorizacion))) continue;
            String horaLimite = horaValida(autorizacion.get("horaEntradaLimite"));
            if (horaLimite == null) continue;
            if ("ALUMNO".equalsIgnoreCase(Objects.toString(autorizacion.get("tipo"), ""))) {
                alumnos.put(normalizar(Objects.toString(autorizacion.get("iniciales"), "")), horaLimite);
            } else if ("GRUPO".equalsIgnoreCase(Objects.toString(autorizacion.get("tipo"), ""))) {
                grupos.put(normalizar(clave(autorizacion.get("idGrupo"))), horaLimite);
            }
        }
    }

    private DocumentSnapshot buscarGrupo(String idGrupo) throws Exception {
        DocumentSnapshot directo = firestore.collection("grupo").document(idGrupo).get().get();
        if (directo.exists()) return directo;
        QuerySnapshot texto = firestore.collection("grupo").whereEqualTo("idGrupo", idGrupo).limit(1).get().get();
        if (!texto.isEmpty()) return texto.getDocuments().get(0);
        try {
            QuerySnapshot numero = firestore.collection("grupo").whereEqualTo("idGrupo", Long.parseLong(idGrupo)).limit(1).get().get();
            return numero.isEmpty() ? null : numero.getDocuments().get(0);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String nombreCompleto(DocumentSnapshot alumno) {
        String nombre = alumno.getString("nombreCompleto");
        if (nombre != null && !nombre.isBlank()) return nombre;
        return String.join(" ", Objects.toString(alumno.get("nombre"), ""),
                Objects.toString(alumno.get("apellidoPaterno"), ""),
                Objects.toString(alumno.get("apellidoMaterno"), "")).trim();
    }

    private String horaValida(Object valor) {
        if (valor == null) return null;
        try { return LocalTime.parse(valor.toString().trim()).toString(); }
        catch (RuntimeException ignored) { return null; }
    }

    private String clave(Object valor) { return valor == null ? "" : valor.toString().trim(); }

    private String normalizar(String texto) {
        return Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^A-Za-z0-9]", "").trim().toUpperCase(Locale.ROOT);
    }
}
