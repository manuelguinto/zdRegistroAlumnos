package mx.edu.cetis117.asistencia.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import mx.edu.cetis117.asistencia.dto.ConsultaAlumnoResponse;
import mx.edu.cetis117.asistencia.dto.ConsultaRegistroDto;
import mx.edu.cetis117.asistencia.util.FirestoreUtil;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ConsultaService {

    private static final ZoneId ZONE_ID =
            ZoneId.of("America/Mexico_City");

    private final Firestore firestore;
    private final AlumnoService alumnoService;
    private final UsuarioSistemaService usuarioSistemaService;
    private final HorarioGrupoService horarioGrupoService;

    public ConsultaService(
            Firestore firestore,
            AlumnoService alumnoService,
            UsuarioSistemaService usuarioSistemaService,
            HorarioGrupoService horarioGrupoService
    ) {
        this.firestore = firestore;
        this.alumnoService = alumnoService;
        this.usuarioSistemaService = usuarioSistemaService;
        this.horarioGrupoService = horarioGrupoService;
    }

    public List<ConsultaAlumnoResponse> consultar(
            String codigo,
            String nombre,
            String idGrupo,
            String iniciales
    ) throws Exception {

        DocumentSnapshot superUsuario =
                usuarioSistemaService.buscarPorCodigo(
                        codigo
                );

        List<DocumentSnapshot> alumnos =
                new ArrayList<>();

        if (superUsuario != null) {

            QuerySnapshot query = firestore
                    .collection("alumnos")
                    .whereEqualTo("activo", true)
                    .get()
                    .get();

            for (QueryDocumentSnapshot documento
                    : query.getDocuments()) {

                if (!cumpleFiltros(
                        documento,
                        nombre,
                        idGrupo,
                        iniciales
                )) {
                    continue;
                }

                alumnos.add(documento);
            }

        } else {

            DocumentSnapshot alumno =
                    alumnoService.buscarPorCodigoTutor(
                            codigo
                    );

            if (alumno == null) {
                return List.of();
            }

            alumnos.add(alumno);
        }

        List<DocumentSnapshot> autorizacionesActivas =
                obtenerAutorizacionesActivas();
        List<DocumentSnapshot> suspensionesActivas = obtenerSuspensionesActivas();
        Map<String, String> nombresUsuariosSistema = obtenerNombresUsuariosSuspensiones(suspensionesActivas);
        Map<String, DocumentSnapshot> salidasGenerales =
                obtenerSalidasGeneralesPorFecha(autorizacionesActivas);

        List<ConsultaAlumnoResponse> salida =
                new ArrayList<>();
        Map<String, Map<String, Object>> horariosPorGrupo = new HashMap<>();

        for (DocumentSnapshot alumno
                : alumnos) {
            String grupoId = String.valueOf(alumno.get("idGrupo"));
            if (!horariosPorGrupo.containsKey(grupoId))
                horariosPorGrupo.put(grupoId, horarioGrupoService.resumenSemanal(grupoId));

            salida.add(
                    mapAlumno(
                            alumno,
                            salidasGenerales,
                            autorizacionesActivas,
                            suspensionesActivas,
                            nombresUsuariosSistema,
                            superUsuario != null,
                            horariosPorGrupo.get(grupoId)
                    )
            );
        }

        salida.sort(
                Comparator.comparing(
                        ConsultaAlumnoResponse::nombreCompleto,
                        Comparator.nullsLast(
                                String.CASE_INSENSITIVE_ORDER
                        )
                )
        );

        return salida;
    }

    private boolean cumpleFiltros(
            DocumentSnapshot alumno,
            String nombre,
            String idGrupo,
            String iniciales
    ) {

        if (nombre != null
                && !nombre.isBlank()) {

            String nombreCompleto =
                    alumnoService.obtenerNombreCompleto(
                            alumno
                    );

            if (!nombreCompleto
                    .toLowerCase()
                    .contains(
                            nombre.trim().toLowerCase()
                    )) {

                return false;
            }
        }

        if (idGrupo != null
                && !idGrupo.isBlank()) {

            String grupoAlumno =
                    String.valueOf(
                            alumno.get("idGrupo")
                    );

            if (!grupoAlumno.equals(
                    idGrupo.trim()
            )) {
                return false;
            }
        }

        if (iniciales != null
                && !iniciales.isBlank()) {

            String inicialesAlumno =
                    alumnoService.obtenerIniciales(
                            alumno
                    );

            String filtroIniciales =
                    alumnoService.normalizarClaveIniciales(
                            iniciales
                    );

            if (!inicialesAlumno.equals(
                    filtroIniciales
            )) {
                return false;
            }
        }

        return true;
    }

    private ConsultaAlumnoResponse mapAlumno(
            DocumentSnapshot alumno,
            Map<String, DocumentSnapshot> salidasGenerales,
            List<DocumentSnapshot> autorizacionesActivas,
            List<DocumentSnapshot> suspensionesActivas,
            Map<String, String> nombresUsuariosSistema,
            boolean esUsuarioSistema,
            Map<String, Object> horariosGrupo
    ) throws Exception {

        Long fingerprintId =
                alumno.getLong("fingerprintId");

        QuerySnapshot registros = firestore
                .collection("registro")
                .whereEqualTo(
                        "fingerprintId",
                        fingerprintId
                )
                .get()
                .get();

        List<ConsultaRegistroDto> filas =
                new ArrayList<>();

        for (DocumentSnapshot registro
                : registros.getDocuments()) {

            String fecha =
                    FirestoreUtil.fecha(
                            registro.get(
                                    "fechaHoraEntrada"
                            ),
                            ZONE_ID
                    );

            String horaEntrada =
                    FirestoreUtil.hora(
                            registro.get(
                                    "fechaHoraEntrada"
                            ),
                            ZONE_ID
                    );

            String horaSalida =
                    FirestoreUtil.hora(
                            registro.get(
                                    "fechaHoraSalida"
                            ),
                            ZONE_ID
                    );

            String estado =
                    registro.getString("estado");
            boolean retardo = Boolean.TRUE.equals(registro.get("retardo"));

            String idAutorizacion =
                    registro.getString(
                            "idAutorizacion"
                    );

            /*
             * Prioridad 1:
             * Si existe salida real, nunca se sustituye por
             * una salida general.
             */
            if (horaSalida != null) {

                if (idAutorizacion != null
                        && !idAutorizacion.isBlank()) {

                    DatosAutorizacion datos =
                            obtenerDatosAutorizacion(
                                    idAutorizacion
                            );

                    if ("ALUMNO".equals(datos.tipo())
                            || "GRUPO".equals(datos.tipo())) {

                        estado = "SalidaAnticipada";
                    }
                }

            } else {

                /*
                 * Prioridad 2:
                 * Si el registro ya tiene una autorización individual
                 * o de grupo asociada, se conserva esa referencia.
                 */
                if (idAutorizacion != null
                        && !idAutorizacion.isBlank()) {

                    DatosAutorizacion datos =
                            obtenerDatosAutorizacion(
                                    idAutorizacion
                            );

                } else {

                    /*
                     * Prioridad 3:
                     * Salida GENERAL virtual.
                     *
                     * No modifica el documento "registro".
                     * Solo se aplica si hubo entrada y no existe
                     * una salida real.
                     */
                    DocumentSnapshot salidaGeneral =
                            salidasGenerales.get(
                                    fecha
                            );

                    if (salidaGeneral != null
                            && horaEntrada != null) {

                        horaSalida =
                                salidaGeneral.getString(
                                        "horaSalidaGeneral"
                                );

                        estado = "SalidaGeneral";

                    }
                }
            }

            filas.add(
                    new ConsultaRegistroDto(
                            fecha,
                            horaEntrada,
                            horaSalida,
                            estado,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            retardo
                    )
            );
        }

        String inicialesAlumno = alumnoService.obtenerIniciales(alumno);
        String idGrupoAlumno = String.valueOf(alumno.get("idGrupo"));
        Map<String, List<AutorizacionConHorario>> autorizacionesPorFecha = new HashMap<>();
        for (DocumentSnapshot autorizacion : autorizacionesActivas) {
            String fechaAutorizacion = autorizacion.getString("fecha");
            String tipoHorario = AutorizacionService
                    .obtenerTipoHorarioAutorizacion(autorizacion);
            if (fechaAutorizacion == null || fechaAutorizacion.isBlank()
                    || (!"ENTRADA".equals(tipoHorario) && !"SALIDA".equals(tipoHorario))) {
                continue;
            }

            String tipoAutorizacion = autorizacion.getString("tipo");
            boolean aplica = switch (tipoAutorizacion == null ? "" : tipoAutorizacion) {
                case "ALUMNO" -> inicialesAlumno.equals(autorizacion.getString("iniciales"));
                case "GRUPO" -> idGrupoAlumno.equals(String.valueOf(autorizacion.get("idGrupo")));
                case "GENERAL" -> "SALIDA".equals(tipoHorario);
                default -> false;
            };
            if (!aplica) {
                continue;
            }

            DatosAutorizacion datos = obtenerDatosAutorizacion(autorizacion);
            autorizacionesPorFecha
                    .computeIfAbsent(fechaAutorizacion, fecha -> new ArrayList<>())
                    .add(new AutorizacionConHorario(tipoHorario, datos));
        }

        for (Map.Entry<String, List<AutorizacionConHorario>> entrada : autorizacionesPorFecha.entrySet()) {
            List<AutorizacionConHorario> delDia = entrada.getValue();
            boolean tieneEntrada = delDia.stream().anyMatch(item -> "ENTRADA".equals(item.tipoHorario()));
            boolean tieneSalida = delDia.stream().anyMatch(item -> "SALIDA".equals(item.tipoHorario()));
            String tiposHorario = (tieneEntrada ? "ENTRADA" : "")
                    + (tieneEntrada && tieneSalida ? "," : "")
                    + (tieneSalida ? "SALIDA" : "");
            String estadoAutorizacion = tieneEntrada && tieneSalida
                    ? "AutorizacionesEntradaSalida"
                    : tieneEntrada ? "AutorizacionEntrada" : "AutorizacionSalida";
            String nombres = resumirAutorizaciones(delDia, DatosAutorizacion::nombreAutoriza);
            String motivos = resumirAutorizaciones(delDia, DatosAutorizacion::motivo);
            String horaEntradaLimite = delDia.stream()
                    .filter(item -> "ENTRADA".equals(item.tipoHorario()))
                    .filter(item -> item.datos().horaEntradaLimite() != null
                            && !item.datos().horaEntradaLimite().isBlank())
                    .sorted(Comparator.comparingInt(item ->
                            "ALUMNO".equals(item.datos().tipo()) ? 0 : 1))
                    .map(item -> item.datos().horaEntradaLimite())
                    .findFirst()
                    .orElse(null);

            int indiceDia = -1;
            for (int i = 0; i < filas.size(); i++) {
                if (entrada.getKey().equals(filas.get(i).fecha())) {
                    indiceDia = i;
                    break;
                }
            }

            if (indiceDia >= 0) {
                ConsultaRegistroDto asistencia = filas.get(indiceDia);
                filas.set(indiceDia, new ConsultaRegistroDto(
                        asistencia.fecha(),
                        asistencia.horaEntrada(),
                        asistencia.horaSalida(),
                        asistencia.estado(),
                        nombres,
                        motivos,
                        tiposHorario,
                        null,
                        null,
                        null,
                        horaEntradaLimite,
                        asistencia.retardo()
                ));
            } else {
                filas.add(new ConsultaRegistroDto(
                        entrada.getKey(), null, null, estadoAutorizacion,
                        nombres, motivos, tiposHorario, null, null, null,
                        horaEntradaLimite, false
                ));
            }
        }

        DocumentSnapshot suspensionVigente = buscarSuspensionVigente(alumno, suspensionesActivas);
        if (suspensionVigente != null) {
            LocalDate inicio = parsearFecha(suspensionVigente.get("fechaInicioSuspencion"));
            LocalDate fin = parsearFecha(suspensionVigente.get("fechaFinSuspencion"));
            String idUsuarioSuspende = suspensionVigente.getString("suspendidoPor");
            String nombreSuspendio = idUsuarioSuspende == null
                    ? null
                    : nombresUsuariosSistema.getOrDefault(idUsuarioSuspende, idUsuarioSuspende);
            filas.add(new ConsultaRegistroDto(
                    inicio == null ? LocalDate.now(ZONE_ID).toString() : inicio.toString(),
                    null,
                    null,
                    "Suspendido",
                    nombreSuspendio,
                    suspensionVigente.getString("motivoSuspencion"),
                    null,
                    suspensionVigente.getString("severidad"),
                    inicio == null ? null : inicio.toString(),
                    fin == null ? null : fin.toString(),
                    null,
                    false
            ));
        }

        filas.sort(
                Comparator.comparingInt((ConsultaRegistroDto fila) ->
                                "Suspendido".equals(fila.estado()) ? 0 : 1)
                        .thenComparing(ConsultaRegistroDto::fecha,
                                Comparator.nullsLast(Comparator.reverseOrder()))
        );

        @SuppressWarnings("unchecked")
        Map<String, Object> tutor =
                (Map<String, Object>)
                        alumno.get("tutor");

        return new ConsultaAlumnoResponse(
                alumno.getString("idAlumno"),
                alumnoService.obtenerNombreCompleto(
                        alumno
                ),
                String.valueOf(
                        alumno.get("idGrupo")
                ),
                alumnoService.obtenerIniciales(
                        alumno
                ),
                alumno.getBoolean("activo"),
                tutor,
                esUsuarioSistema ? alumno.getString("codigoTutorHash") : null,
                horariosGrupo,
                filas
        );
    }

    private List<DocumentSnapshot> obtenerAutorizacionesActivas()
            throws Exception {

        QuerySnapshot autorizaciones = firestore
                .collection("autorizacionesSalida")
                .get()
                .get();

        List<DocumentSnapshot> documentos = new ArrayList<>(autorizaciones.getDocuments());
        return documentos.stream()
                .filter(autorizacion -> Boolean.TRUE.equals(autorizacion.getBoolean("activa")))
                .toList();
    }

    private List<DocumentSnapshot> obtenerSuspensionesActivas() throws Exception {
        QuerySnapshot consulta = firestore.collection("suspensiones")
                .whereEqualTo("activo", true)
                .get()
                .get();
        return new ArrayList<>(consulta.getDocuments());
    }

    private Map<String, String> obtenerNombresUsuariosSuspensiones(
            List<DocumentSnapshot> suspensiones
    ) throws Exception {
        if (suspensiones.isEmpty()) return Map.of();
        QuerySnapshot consulta = firestore.collection("usuariosSistema").get().get();
        Map<String, String> nombres = new HashMap<>();
        for (DocumentSnapshot usuario : consulta.getDocuments()) {
            String id = usuario.getString("idUsuario");
            String nombre = usuario.getString("nombre");
            if (id != null && nombre != null) nombres.put(id, nombre);
        }
        return nombres;
    }

    private DocumentSnapshot buscarSuspensionVigente(
            DocumentSnapshot alumno,
            List<DocumentSnapshot> suspensiones
    ) {
        String idAlumno = String.valueOf(alumno.get("idAlumno"));
        LocalDate hoy = LocalDate.now(ZONE_ID);
        return suspensiones.stream()
                .filter(suspension -> idAlumno.equals(String.valueOf(suspension.get("idAlumno"))))
                .filter(suspension -> {
                    LocalDate inicio = parsearFecha(suspension.get("fechaInicioSuspencion"));
                    LocalDate fin = parsearFecha(suspension.get("fechaFinSuspencion"));
                    return (inicio == null || !hoy.isBefore(inicio))
                            && (fin == null || !hoy.isAfter(fin));
                })
                .max(Comparator.comparing(
                        suspension -> parsearFecha(suspension.get("fechaInicioSuspencion")),
                        Comparator.nullsFirst(Comparator.naturalOrder())
                ))
                .orElse(null);
    }

    private LocalDate parsearFecha(Object valor) {
        if (valor == null) return null;
        if (valor instanceof Timestamp timestamp) {
            return timestamp.toDate().toInstant().atZone(ZONE_ID).toLocalDate();
        }
        if (valor instanceof Date fecha) {
            return fecha.toInstant().atZone(ZONE_ID).toLocalDate();
        }
        if (valor instanceof String texto) {
            try { return LocalDate.parse(texto.trim()); } catch (Exception ignored) { }
            try { return Instant.parse(texto.trim()).atZone(ZONE_ID).toLocalDate(); } catch (Exception ignored) { }
        }
        return null;
    }

    private Map<String, DocumentSnapshot> obtenerSalidasGeneralesPorFecha(
            List<DocumentSnapshot> autorizaciones
    ) {
        Map<String, DocumentSnapshot> resultado = new HashMap<>();
        for (DocumentSnapshot autorizacion : autorizaciones) {
            if (!"SALIDA".equals(AutorizacionService
                    .obtenerTipoHorarioAutorizacion(autorizacion))
                    || !"GENERAL".equals(autorizacion.getString("tipo"))) {
                continue;
            }
            String fecha =
                    autorizacion.getString("fecha");

            String hora =
                    autorizacion.getString(
                            "horaSalidaGeneral"
                    );

            if (fecha == null
                    || fecha.isBlank()
                    || hora == null
                    || hora.isBlank()) {

                continue;
            }

            resultado.put(
                    fecha,
                    autorizacion
            );
        }

        return resultado;
    }

    private DatosAutorizacion obtenerDatosAutorizacion(
            String idAutorizacion
    ) throws Exception {

        if (idAutorizacion == null
                || idAutorizacion.isBlank()) {

            return new DatosAutorizacion(
                    null,
                    null,
                    null,
                    null
            );
        }

        DocumentSnapshot autorizacion = firestore
                .collection("autorizacionesSalida")
                .document(idAutorizacion)
                .get()
                .get();

        if (!autorizacion.exists()) {
            return new DatosAutorizacion(
                    null,
                    null,
                    null,
                    null
            );
        }

        return obtenerDatosAutorizacion(autorizacion);
    }

    private DatosAutorizacion obtenerDatosAutorizacion(
            DocumentSnapshot autorizacion
    ) throws Exception {

        String motivo =
                autorizacion.getString("motivo");

        String nombreAutoriza = null;

        String idUsuario =
                autorizacion.getString(
                        "idUsuarioAutoriza"
                );

        if (idUsuario != null
                && !idUsuario.isBlank()) {

            QuerySnapshot usuarioQuery = firestore
                    .collection("usuariosSistema")
                    .whereEqualTo(
                            "idUsuario",
                            idUsuario
                    )
                    .limit(1)
                    .get()
                    .get();

            if (!usuarioQuery.isEmpty()) {
                DocumentSnapshot usuario = usuarioQuery
                        .getDocuments()
                        .get(0);
                String nombre = usuario.getString("nombre");
                String titulo = usuario.getString("tituloPuesto");
                if (titulo != null && !titulo.isBlank()
                        && nombre != null && !nombre.isBlank()) {
                    nombreAutoriza = titulo.trim().replaceAll("\\.+$", "")
                            + ". " + nombre;
                } else {
                    nombreAutoriza = nombre;
                }
            }
        }

        return new DatosAutorizacion(
                nombreAutoriza,
                motivo,
                autorizacion.getString("tipo"),
                autorizacion.getString("horaEntradaLimite")
        );
    }

    private String resumirAutorizaciones(
            List<AutorizacionConHorario> autorizaciones,
            Function<DatosAutorizacion, String> selector
    ) {
        String entrada = autorizaciones.stream()
                .filter(item -> "ENTRADA".equals(item.tipoHorario()))
                .map(AutorizacionConHorario::datos)
                .map(selector)
                .filter(valor -> valor != null && !valor.isBlank())
                .distinct()
                .collect(Collectors.joining("; "));
        String salida = autorizaciones.stream()
                .filter(item -> "SALIDA".equals(item.tipoHorario()))
                .map(AutorizacionConHorario::datos)
                .map(selector)
                .filter(valor -> valor != null && !valor.isBlank())
                .distinct()
                .collect(Collectors.joining("; "));

        List<String> partes = new ArrayList<>();
        if (!entrada.isBlank()) partes.add("Entrada: " + entrada);
        if (!salida.isBlank()) partes.add("Salida: " + salida);
        return String.join("\n", partes);
    }

    private record AutorizacionConHorario(
            String tipoHorario,
            DatosAutorizacion datos
    ) {
    }

    private record DatosAutorizacion(
            String nombreAutoriza,
            String motivo,
            String tipo,
            String horaEntradaLimite
    ) {
    }
}
