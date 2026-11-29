package mx.edu.cetis117.asistencia.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import mx.edu.cetis117.asistencia.dto.CrearSuspensionRequest;
import mx.edu.cetis117.asistencia.dto.SuspensionResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class SuspensionService {

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private static final String COLECCION = "suspensiones";

    private final Firestore firestore;
    private final UsuarioSistemaService usuarioSistemaService;
    private final AlumnoService alumnoService;

    public SuspensionService(
            Firestore firestore,
            UsuarioSistemaService usuarioSistemaService,
            AlumnoService alumnoService
    ) {
        this.firestore = firestore;
        this.usuarioSistemaService = usuarioSistemaService;
        this.alumnoService = alumnoService;
    }

    public List<SuspensionResponse> listar(
            String codigo,
            String idGrupo,
            String nombre,
            String iniciales,
            String estado
    ) throws Exception {
        autorizar(codigo);

        Map<String, DocumentSnapshot> alumnos = indexar(
                firestore.collection("alumnos").get().get().getDocuments(), "idAlumno");
        Map<String, String> grupos = indexarNombres(
                firestore.collection("grupo").get().get().getDocuments(), "idGrupo", "nombre");
        Map<String, String> usuarios = indexarNombres(
                firestore.collection("usuariosSistema").get().get().getDocuments(), "idUsuario", "nombre");

        QuerySnapshot documentos = firestore.collection(COLECCION).get().get();
        List<SuspensionResponse> resultado = new ArrayList<>();
        for (DocumentSnapshot documento : documentos.getDocuments()) {
            SuspensionResponse item = mapear(documento, alumnos, grupos, usuarios);
            if (!vacio(idGrupo) && !idGrupo.trim().equals(item.idGrupo())) continue;
            if (!vacio(nombre) && !contiene(item.nombreAlumno(), nombre)) continue;
            if (!vacio(iniciales)
                    && !normalizar(item.iniciales()).contains(normalizar(iniciales))) continue;
            if (!vacio(estado) && !estado.equalsIgnoreCase(item.estado())) continue;
            resultado.add(item);
        }

        resultado.sort((a, b) -> {
            LocalDate fechaA = parsearFecha(a.fechaInicioSuspencion());
            LocalDate fechaB = parsearFecha(b.fechaInicioSuspencion());
            if (fechaA == null && fechaB == null) return b.idSuspension().compareTo(a.idSuspension());
            if (fechaA == null) return 1;
            if (fechaB == null) return -1;
            int fecha = fechaB.compareTo(fechaA);
            return fecha != 0 ? fecha : b.idSuspension().compareTo(a.idSuspension());
        });
        return resultado;
    }

    public SuspensionResponse crear(CrearSuspensionRequest request, String codigo) throws Exception {
        DocumentSnapshot usuario = autorizar(codigo);
        String severidad = normalizarSeveridad(request.severidad());
        LocalDate inicio = validarFecha(request.fechaInicioSuspencion(), "fechaInicioSuspencion");
        LocalDate fin = validarFecha(request.fechaFinSuspencion(), "fechaFinSuspencion");
        if (fin.isBefore(inicio)) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la fecha de inicio");
        }

        String idAlumno = request.idAlumno().trim();
        DocumentSnapshot alumno = buscarAlumno(idAlumno);
        if (alumno == null) throw new IllegalArgumentException("Alumno no encontrado o inactivo");

        String usuarioId = Objects.toString(usuario.get("idUsuario"), usuario.getId());
        List<DocumentSnapshot> anteriores = buscarSuspensionesAlumno(idAlumno);
        LocalDate hoy = LocalDate.now(ZONA);
        List<DocumentSnapshot> vigentes = new ArrayList<>();
        for (DocumentSnapshot anterior : anteriores) {
            if (!Boolean.TRUE.equals(anterior.getBoolean("activo"))) continue;
            LocalDate finAnterior = parsearFecha(anterior.get("fechaFinSuspencion"));
            if (finAnterior != null && finAnterior.isBefore(hoy)) {
                firestore.collection(COLECCION).document(anterior.getId()).update(Map.of(
                        "activo", false,
                        "fechaInactivacion", Timestamp.now(),
                        "inactivadoPor", usuarioId
                )).get();
            } else {
                vigentes.add(anterior);
            }
        }
        if (!vigentes.isEmpty()) {
            throw new IllegalArgumentException(
                    "El alumno todavía tiene una suspensión activa. Debe finalizar antes de registrar otra."
            );
        }

        DocumentSnapshot ultima = anteriores.stream()
                // Las cancelaciones lógicas no deben imponer una fecha mínima al siguiente periodo.
                .filter(anterior -> !estaCancelada(anterior))
                .max((a, b) -> ComparatorFecha.comparar(
                        parsearFecha(a.get("fechaInicioSuspencion")),
                        parsearFecha(b.get("fechaInicioSuspencion"))))
                .orElse(null);
        if (ultima != null) {
            LocalDate finUltima = parsearFecha(ultima.get("fechaFinSuspencion"));
            if (finUltima == null) {
                throw new IllegalArgumentException(
                        "No se puede registrar otra suspensión porque la última no tiene fecha de fin."
                );
            }
            if (!inicio.isAfter(finUltima)) {
                throw new IllegalArgumentException(
                        "La nueva fecha de inicio debe ser posterior a la fecha fin de la última suspensión ("
                                + finUltima + ")."
                );
            }
        }

        String idSuspension = firestore.collection(COLECCION).document().getId();
        Map<String, Object> datos = new HashMap<>();
        datos.put("idSuspension", idSuspension);
        datos.put("idAlumno", alumno.get("idAlumno") == null ? idAlumno : alumno.get("idAlumno"));
        datos.put("fechaInicioSuspencion", timestamp(inicio));
        datos.put("fechaFinSuspencion", fin == null ? null : timestamp(fin));
        datos.put("motivoSuspencion", request.motivoSuspencion().trim());
        datos.put("severidad", severidad);
        datos.put("suspendidoPor", usuarioId);
        datos.put("activo", true);
        datos.put("fechaCreacion", Timestamp.now());

        firestore.collection(COLECCION).document(idSuspension).set(datos).get();
        DocumentSnapshot creado = firestore.collection(COLECCION).document(idSuspension).get().get();
        return mapear(creado,
                Map.of(idAlumno, alumno),
                cargarGrupos(),
                cargarUsuarios());
    }

    public Map<String, Object> cancelar(String idSuspension, String codigo) throws Exception {
        DocumentSnapshot usuario = autorizar(codigo);
        DocumentReference referencia = firestore.collection(COLECCION).document(idSuspension);
        DocumentSnapshot documento = referencia.get().get();
        if (!documento.exists()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Suspensión no encontrada");
        }
        if (!Boolean.FALSE.equals(documento.getBoolean("activo"))) {
            referencia.update(Map.of(
                    "activo", false,
                    "fechaCancelacion", Timestamp.now(),
                    "canceladoPor", Objects.toString(usuario.get("idUsuario"), usuario.getId())
            )).get();
        }
        return Map.of("idSuspension", idSuspension, "activo", false,
                "mensaje", "Suspensión cancelada lógicamente");
    }

    private DocumentSnapshot autorizar(String codigo) throws Exception {
        DocumentSnapshot usuario = usuarioSistemaService.buscarPorCodigo(codigo);
        if (usuario == null) throw new IllegalArgumentException("Código de usuario de sistema inválido");
        return usuario;
    }

    private DocumentSnapshot buscarAlumno(String idAlumno) throws Exception {
        DocumentSnapshot directo = firestore.collection("alumnos").document(idAlumno).get().get();
        if (directo.exists()) return directo;
        QuerySnapshot consulta = firestore.collection("alumnos").whereEqualTo("idAlumno", idAlumno).limit(1).get().get();
        return consulta.isEmpty() ? null : consulta.getDocuments().get(0);
    }

    private List<DocumentSnapshot> buscarSuspensionesAlumno(String idAlumno) throws Exception {
        Map<String, DocumentSnapshot> resultado = new HashMap<>();
        QuerySnapshot porTexto = firestore.collection(COLECCION)
                .whereEqualTo("idAlumno", idAlumno).get().get();
        porTexto.getDocuments().forEach(documento -> resultado.put(documento.getId(), documento));
        try {
            Long idNumerico = Long.parseLong(idAlumno);
            QuerySnapshot porNumero = firestore.collection(COLECCION)
                    .whereEqualTo("idAlumno", idNumerico).get().get();
            porNumero.getDocuments().forEach(documento -> resultado.put(documento.getId(), documento));
        } catch (NumberFormatException ignored) {
            // El identificador del alumno no es numérico.
        }
        return new ArrayList<>(resultado.values());
    }

    private boolean estaCancelada(DocumentSnapshot documento) {
        return documento.get("fechaCancelacion") != null
                || documento.get("canceladoPor") != null
                || "CANCELADA".equalsIgnoreCase(Objects.toString(documento.get("estado"), ""));
    }

    private SuspensionResponse mapear(
            DocumentSnapshot documento,
            Map<String, DocumentSnapshot> alumnos,
            Map<String, String> grupos,
            Map<String, String> usuarios
    ) {
        String idAlumno = Objects.toString(documento.get("idAlumno"), "");
        DocumentSnapshot alumno = alumnos.get(idAlumno);
        String grupoId = alumno == null ? "" : Objects.toString(alumno.get("idGrupo"), "");
        String estado = estado(documento);
        String idUsuario = Objects.toString(documento.get("suspendidoPor"), "");
        @SuppressWarnings("unchecked")
        Map<String, Object> tutor = alumno == null ? null : (Map<String, Object>) alumno.get("tutor");
        String nombreTutor = tutor == null ? null : Objects.toString(tutor.get("nombre"), null);
        String telefonoTutor = tutor == null ? null : Objects.toString(tutor.get("telefono"), null);

        return new SuspensionResponse(
                documento.getString("idSuspension") == null ? documento.getId() : documento.getString("idSuspension"),
                formatoFecha(documento.get("fechaInicioSuspencion")),
                formatoFecha(documento.get("fechaFinSuspencion")),
                idAlumno,
                alumno == null ? "Alumno no encontrado" : alumnoService.obtenerNombreCompleto(alumno),
                alumno == null ? "" : alumnoService.obtenerIniciales(alumno),
                grupoId,
                grupos.getOrDefault(grupoId, grupoId),
                estado,
                documento.getString("motivoSuspencion"),
                documento.getString("severidad"),
                idUsuario,
                usuarios.getOrDefault(idUsuario, idUsuario),
                nombreTutor,
                telefonoTutor
        );
    }

    private String estado(DocumentSnapshot documento) {
        LocalDate hoy = LocalDate.now(ZONA);
        LocalDate inicio = parsearFecha(documento.get("fechaInicioSuspencion"));
        LocalDate fin = parsearFecha(documento.get("fechaFinSuspencion"));
        if (!Boolean.TRUE.equals(documento.getBoolean("activo"))) {
            if (fin != null && fin.isBefore(hoy)
                    && documento.get("fechaCancelacion") == null) return "FINALIZADA";
            return "CANCELADA";
        }
        if (inicio != null && inicio.isAfter(hoy)) return "PROGRAMADA";
        if (fin != null && fin.isBefore(hoy)) return "FINALIZADA";
        return "ACTIVA";
    }

    private String normalizarSeveridad(String severidad) {
        String normalizada = normalizar(severidad);
        return switch (normalizada) {
            case "DISCIPLINARIA" -> "DISCIPLINARIA";
            case "ACUMULADA" -> "ACUMULADA";
            case "CRITICA" -> "CRÍTICA";
            default -> throw new IllegalArgumentException("Severidad debe ser Disciplinaria, Acumulada o Crítica");
        };
    }

    private LocalDate validarFecha(String fecha, String campo) {
        try {
            return LocalDate.parse(fecha.trim());
        } catch (Exception exception) {
            throw new IllegalArgumentException(campo + " debe tener formato YYYY-MM-DD");
        }
    }

    private Timestamp timestamp(LocalDate fecha) {
        return Timestamp.of(Date.from(fecha.atStartOfDay(ZONA).toInstant()));
    }

    private String formatoFecha(Object valor) {
        LocalDate fecha = parsearFecha(valor);
        return fecha == null ? null : fecha.toString();
    }

    private LocalDate parsearFecha(Object valor) {
        if (valor == null) return null;
        if (valor instanceof Timestamp timestamp) {
            return timestamp.toDate().toInstant().atZone(ZONA).toLocalDate();
        }
        if (valor instanceof Date fecha) return fecha.toInstant().atZone(ZONA).toLocalDate();
        if (valor instanceof String texto) {
            try { return LocalDate.parse(texto.trim()); } catch (Exception ignored) { }
            try { return Instant.parse(texto.trim()).atZone(ZONA).toLocalDate(); } catch (Exception ignored) { }
        }
        return null;
    }

    private Map<String, DocumentSnapshot> indexar(List<? extends DocumentSnapshot> documentos, String campoId) {
        Map<String, DocumentSnapshot> resultado = new HashMap<>();
        for (DocumentSnapshot documento : documentos) {
            resultado.put(Objects.toString(documento.get(campoId), documento.getId()), documento);
        }
        return resultado;
    }

    private Map<String, String> indexarNombres(
            List<? extends DocumentSnapshot> documentos,
            String campoId,
            String campoNombre
    ) {
        Map<String, String> resultado = new HashMap<>();
        for (DocumentSnapshot documento : documentos) {
            resultado.put(Objects.toString(documento.get(campoId), documento.getId()),
                    Objects.toString(documento.get(campoNombre), ""));
        }
        return resultado;
    }

    private Map<String, String> cargarGrupos() throws Exception {
        return indexarNombres(firestore.collection("grupo").get().get().getDocuments(), "idGrupo", "nombre");
    }

    private Map<String, String> cargarUsuarios() throws Exception {
        return indexarNombres(firestore.collection("usuariosSistema").get().get().getDocuments(), "idUsuario", "nombre");
    }

    private boolean contiene(String texto, String filtro) {
        return normalizar(texto).contains(normalizar(filtro));
    }

    private String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase()
                .trim();
    }

    private boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static final class ComparatorFecha {
        private static int comparar(LocalDate a, LocalDate b) {
            if (a == null && b == null) return 0;
            if (a == null) return -1;
            if (b == null) return 1;
            return a.compareTo(b);
        }
    }
}
