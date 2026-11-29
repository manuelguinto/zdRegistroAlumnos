package mx.edu.cetis117.asistencia.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import mx.edu.cetis117.asistencia.util.FirestoreUtil;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.text.Normalizer;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class MonitoreoService {
    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private final Firestore firestore;
    private final UsuarioSistemaService usuarios;
    private final AlumnoService alumnos;
    private final RetardoService retardos;
    private final SuspensionService suspensionService;

    public MonitoreoService(Firestore firestore, UsuarioSistemaService usuarios,
                            AlumnoService alumnos, RetardoService retardos, SuspensionService suspensionService) {
        this.firestore = firestore;
        this.usuarios = usuarios;
        this.alumnos = alumnos;
        this.retardos = retardos;
        this.suspensionService = suspensionService;
    }

    public Map<String, Object> resumen(String codigo, LocalDate fecha) throws Exception {
        autorizar(codigo);
        Contexto ctx = contexto(fecha);
        List<Map<String, Object>> ausentes = alumnosAusentes(ctx, Map.of());
        List<Map<String, Object>> retardados = retardos(fecha, Map.of());
        List<Map<String, Object>> grupos = resumenGrupos(ctx);
        List<Map<String, Object>> criticos = suspensionesCriticas(ctx);
        List<Map<String, Object>> elegibles = grupos.stream()
                .filter(g -> numero(g.get("elegibles")) > 0)
                .toList();
        Map<String, Object> salida = new LinkedHashMap<>();
        salida.put("fecha", fecha.toString());
        salida.put("alumnosRegistrados", ctx.registrados.size());
        salida.put("alumnosFaltaron", ausentes.size());
        salida.put("alumnosSuspendidos", ctx.suspendidos.size());
        salida.put("suspendidosCriticos", criticos);
        salida.put("alumnosConRetardo", retardados.size());
        salida.put("grupoMayorAsistencia", elegibles.stream().max(Comparator.comparingDouble(g -> decimal(g.get("porcentajeAsistencia")))).map(this::sinIdentificadores).orElse(null));
        salida.put("grupoMenorAsistencia", elegibles.stream().min(Comparator.comparingDouble(g -> decimal(g.get("porcentajeAsistencia")))).map(this::sinIdentificadores).orElse(null));
        salida.put("grupos", grupos.stream().map(this::sinIdentificadores).toList());
        return salida;
    }

    public List<Map<String, Object>> faltas(String codigo, LocalDate fecha, String idGrupo,
                                             String nombre, String iniciales) throws Exception {
        autorizar(codigo);
        return alumnosAusentes(contexto(fecha), filtros(idGrupo, nombre, iniciales));
    }

    public List<Map<String, Object>> retardos(String codigo, LocalDate fecha, String idGrupo,
                                               String nombre, String iniciales) throws Exception {
        autorizar(codigo);
        return retardos(fecha, filtros(idGrupo, nombre, iniciales));
    }

    public List<Map<String, Object>> faltasPorGrupo(String codigo, LocalDate fecha, String idGrupo) throws Exception {
        autorizar(codigo);
        return resumenGrupos(contexto(fecha)).stream()
                .filter(g -> vacio(idGrupo) || igual(g.get("idGrupo"), idGrupo))
                .map(this::sinIdentificadores)
                .toList();
    }

    public List<Map<String, Object>> suspensionesActivas(String codigo, String idGrupo, String nombre,
                                                          String iniciales) throws Exception {
        autorizar(codigo);
        return suspensionService.listar(codigo, idGrupo, nombre, iniciales, "ACTIVA").stream()
                .map(s -> fila("fechaInicioSuspencion", s.fechaInicioSuspencion(),
                        "fechaInicio", s.fechaInicioSuspencion(),
                        "periodo", periodo(s.fechaInicioSuspencion(), s.fechaFinSuspencion()),
                        "fechaFinSuspencion", s.fechaFinSuspencion(),
                        "fechaFin", s.fechaFinSuspencion(),
                        "nombreGrupo", s.nombreGrupo(), "grupo", s.nombreGrupo(),
                        "nombreAlumno", s.nombreAlumno(), "nombre", s.nombreAlumno(),
                        "iniciales", s.iniciales(), "estado", s.estado(),
                        "severidad", s.severidad(), "motivoSuspension", s.motivoSuspencion(), "motivo", s.motivoSuspencion(),
                        "nombreSuspendio", s.nombreSuspendio(), "nombreTutor", s.nombreTutor(),
                        "telefonoTutor", s.telefonoTutor()))
                .toList();
    }

    public byte[] exportar(String codigo, String tipo, LocalDate fecha, String idGrupo,
                           String nombre, String iniciales) throws Exception {
        autorizar(codigo);
        String formato = normalizar(tipo);
        try (Workbook libro = new HSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            if (formato.equals("RESUMEN")) {
                Map<String, Object> datos = resumenSinAutorizar(fecha);
                List<Map<String, Object>> indicadores = new ArrayList<>();
                indicadores.add(fila("indicador", "Alumnos registrados", "valor", datos.get("alumnosRegistrados"), "grupo", ""));
                indicadores.add(fila("indicador", "Alumnos que faltaron", "valor", datos.get("alumnosFaltaron"), "grupo", ""));
                indicadores.add(fila("indicador", "Suspendidos hoy", "valor", datos.get("alumnosSuspendidos"), "grupo", ""));
                indicadores.add(fila("indicador", "Alumnos con retardo", "valor", datos.get("alumnosConRetardo"), "grupo", ""));
                agregarGrupoIndicador(indicadores, "Mayor asistencia", datos.get("grupoMayorAsistencia"));
                agregarGrupoIndicador(indicadores, "Menor asistencia", datos.get("grupoMenorAsistencia"));
                escribirHoja(libro, "Resumen", List.of("Indicador", "Valor", "Grupo", "Registrados", "Alumnos considerados"), indicadores);
                escribirHoja(libro, "Suspendidos críticos", List.of("Alumno", "Iniciales", "Grupo", "Severidad", "Periodo", "Motivo"),
                        mapas(datos.get("suspendidosCriticos")));
            } else if (formato.equals("FALTAS")) {
                escribirHoja(libro, "Alumnos ausentes", List.of("Grupo", "Alumno", "Iniciales", "Estado"),
                        faltasSinAutorizar(fecha, idGrupo, nombre, iniciales));
            } else if (formato.equals("RETARDOS")) {
                escribirHoja(libro, "Alumnos con retardo", List.of("Grupo", "Alumno", "Iniciales", "Hora programada", "Entrada", "Minutos de retardo"),
                        retardos(fecha, filtros(idGrupo, nombre, iniciales)));
            } else if (formato.equals("FALTAS_GRUPO")) {
                escribirHoja(libro, "Faltas por grupo", List.of("Grupo", "Inscritos", "Suspendidos", "Alumnos considerados", "Registrados", "Faltas", "Asistencia (%)"),
                        resumenGrupos(contexto(fecha)).stream().filter(g -> vacio(idGrupo) || igual(g.get("idGrupo"), idGrupo)).toList());
            } else if (formato.equals("SUSPENSIONES_ACTIVAS")) {
                List<Map<String, Object>> activas = suspensionesActivas(codigo, idGrupo, nombre, iniciales);
                escribirHoja(libro, "Suspensiones activas", List.of("Periodo", "Grupo", "Alumno", "Iniciales", "Estado", "Severidad", "Motivo de suspensión", "Suspendió", "Tutor", "Teléfono del tutor"), activas);
            } else {
                throw new IllegalArgumentException("Tipo de exportación no válido");
            }
            libro.write(salida);
            return salida.toByteArray();
        }
    }

    private Map<String, Object> resumenSinAutorizar(LocalDate fecha) throws Exception {
        Contexto ctx = contexto(fecha);
        List<Map<String, Object>> ausentes = alumnosAusentes(ctx, Map.of());
        List<Map<String, Object>> retardados = retardos(fecha, Map.of());
        List<Map<String, Object>> grupos = resumenGrupos(ctx);
        List<Map<String, Object>> elegibles = grupos.stream().filter(g -> numero(g.get("elegibles")) > 0).toList();
        return Map.of(
                "alumnosRegistrados", ctx.registrados.size(),
                "alumnosFaltaron", ausentes.size(),
                "alumnosSuspendidos", ctx.suspendidos.size(),
                "suspendidosCriticos", suspensionesCriticas(ctx),
                "alumnosConRetardo", retardados.size(),
                "grupoMayorAsistencia", elegibles.stream().max(Comparator.comparingDouble(g -> decimal(g.get("porcentajeAsistencia")))).orElse(Map.of()),
                "grupoMenorAsistencia", elegibles.stream().min(Comparator.comparingDouble(g -> decimal(g.get("porcentajeAsistencia")))).orElse(Map.of())
        );
    }

    private List<Map<String, Object>> faltasSinAutorizar(LocalDate fecha, String idGrupo, String nombre, String iniciales) throws Exception {
        return alumnosAusentes(contexto(fecha), filtros(idGrupo, nombre, iniciales));
    }

    private Contexto contexto(LocalDate fecha) throws Exception {
        LocalDate dia = fecha == null ? LocalDate.now(ZONA) : fecha;
        List<? extends DocumentSnapshot> alumnosActivos = firestore.collection("alumnos").whereEqualTo("activo", true).get().get().getDocuments();
        Map<String, DocumentSnapshot> porHuella = new HashMap<>();
        Map<String, DocumentSnapshot> porId = new HashMap<>();
        for (DocumentSnapshot alumno : alumnosActivos) {
            String huella = clave(alumno.get("fingerprintId"));
            if (!huella.isBlank()) porHuella.put(huella, alumno);
            porId.put(clave(alumno.get("idAlumno")), alumno);
        }

        List<? extends DocumentSnapshot> gruposDocs = firestore.collection("grupo").get().get().getDocuments();
        Map<String, String> grupos = new HashMap<>();
        for (DocumentSnapshot grupo : gruposDocs) {
            String id = clave(grupo.get("idGrupo"));
            if (id.isBlank()) id = grupo.getId();
            grupos.put(id, Objects.toString(grupo.get("nombre"), "Grupo sin nombre"));
        }

        Instant inicio = dia.atStartOfDay(ZONA).toInstant();
        Instant fin = dia.plusDays(1).atStartOfDay(ZONA).toInstant();
        QuerySnapshot registros = firestore.collection("registro")
                .whereGreaterThanOrEqualTo("fechaHoraEntrada", Timestamp.ofTimeSecondsAndNanos(inicio.getEpochSecond(), inicio.getNano()))
                .whereLessThan("fechaHoraEntrada", Timestamp.ofTimeSecondsAndNanos(fin.getEpochSecond(), fin.getNano())).get().get();
        Set<String> registrados = new HashSet<>();
        for (DocumentSnapshot registro : registros.getDocuments()) {
            DocumentSnapshot alumno = porHuella.get(clave(registro.get("fingerprintId")));
            if (alumno != null) registrados.add(clave(alumno.get("idAlumno")));
        }

        Map<String, DocumentSnapshot> suspendidos = new HashMap<>();
        for (DocumentSnapshot suspension : firestore.collection("suspensiones").get().get().getDocuments()) {
            if (!Boolean.TRUE.equals(suspension.getBoolean("activo")) || suspension.get("fechaCancelacion") != null) continue;
            LocalDate desde = fecha(suspension.get("fechaInicioSuspencion"));
            LocalDate hasta = fecha(suspension.get("fechaFinSuspencion"));
            if (desde == null || desde.isAfter(dia) || (hasta != null && hasta.isBefore(dia))) continue;
            String idAlumno = clave(suspension.get("idAlumno"));
            if (porId.containsKey(idAlumno)) suspendidos.put(idAlumno, suspension);
        }
        return new Contexto(dia, alumnosActivos, porHuella, porId, grupos, registrados, suspendidos);
    }

    private List<Map<String, Object>> alumnosAusentes(Contexto ctx, Map<String, String> filtro) {
        return ctx.alumnos.stream()
                .filter(a -> !ctx.suspendidos.containsKey(clave(a.get("idAlumno"))))
                .filter(a -> !ctx.registrados.contains(clave(a.get("idAlumno"))))
                .map(a -> filaAlumno(a, ctx))
                .filter(f -> coincide(f, filtro))
                .sorted(Comparator.comparing(f -> Objects.toString(f.get("nombre"), ""), String.CASE_INSENSITIVE_ORDER))
                .map(this::sinIdentificadores)
                .toList();
    }

    private List<Map<String, Object>> retardos(LocalDate fecha, Map<String, String> filtro) throws Exception {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> filas = (List<Map<String, Object>>) retardos.consultar(fecha).get("retardos");
        return filas.stream().map(f -> {
                    Map<String, Object> salida = new LinkedHashMap<>(f);
                    salida.put("grupo", Objects.toString(f.get("nombreGrupo"), Objects.toString(f.get("idGrupo"), "")));
                    return salida;
                })
                .filter(f -> coincide(f, filtro))
                .map(this::sinIdentificadores)
                .toList();
    }

    private List<Map<String, Object>> resumenGrupos(Contexto ctx) {
        Map<String, Integer> inscritos = new HashMap<>(), presentes = new HashMap<>(), suspendidos = new HashMap<>();
        for (DocumentSnapshot alumno : ctx.alumnos) {
            String grupo = clave(alumno.get("idGrupo"));
            inscritos.merge(grupo, 1, Integer::sum);
            String id = clave(alumno.get("idAlumno"));
            if (ctx.suspendidos.containsKey(id)) suspendidos.merge(grupo, 1, Integer::sum);
            else if (ctx.registrados.contains(id)) presentes.merge(grupo, 1, Integer::sum);
            ctx.grupos.putIfAbsent(grupo, "Grupo sin nombre");
        }
        List<Map<String, Object>> salida = new ArrayList<>();
        for (Map.Entry<String, String> grupo : ctx.grupos.entrySet()) {
            int total = inscritos.getOrDefault(grupo.getKey(), 0);
            int suspendidosGrupo = suspendidos.getOrDefault(grupo.getKey(), 0);
            int elegibles = Math.max(0, total - suspendidosGrupo);
            int presentesGrupo = presentes.getOrDefault(grupo.getKey(), 0);
            int ausentes = Math.max(0, elegibles - presentesGrupo);
            double porcentaje = elegibles == 0 ? 0.0 : Math.round(presentesGrupo * 10000.0 / elegibles) / 100.0;
            Map<String, Object> fila = fila("idGrupo", grupo.getKey(), "grupo", grupo.getValue(), "inscritos", total,
                    "suspendidos", suspendidosGrupo, "elegibles", elegibles, "registrados", presentesGrupo,
                    "faltas", ausentes, "porcentajeAsistencia", porcentaje);
            salida.add(fila);
        }
        salida.sort(Comparator.comparing(f -> Objects.toString(f.get("grupo"), ""), String.CASE_INSENSITIVE_ORDER));
        return salida;
    }

    private List<Map<String, Object>> suspensionesCriticas(Contexto ctx) {
        List<Map<String, Object>> salida = new ArrayList<>();
        for (Map.Entry<String, DocumentSnapshot> item : ctx.suspendidos.entrySet()) {
            DocumentSnapshot suspension = item.getValue();
            if (!normalizar(Objects.toString(suspension.get("severidad"), "")).equals("CRITICA")) continue;
            DocumentSnapshot alumno = ctx.alumnosPorId.get(item.getKey());
            if (alumno == null) continue;
            Map<String, Object> fila = fila("nombre", alumnos.obtenerNombreCompleto(alumno),
                    "iniciales", alumnos.obtenerIniciales(alumno),
                    "grupo", ctx.grupos.getOrDefault(clave(alumno.get("idGrupo")), "Grupo sin nombre"),
                    "severidad", Objects.toString(suspension.get("severidad"), "CRÍTICA"),
                    "fechaInicio", textoFecha(fecha(suspension.get("fechaInicioSuspencion"))),
                    "fechaFin", textoFecha(fecha(suspension.get("fechaFinSuspencion"))),
                    "periodo", periodo(suspension.get("fechaInicioSuspencion"), suspension.get("fechaFinSuspencion")),
                    "motivo", Objects.toString(suspension.get("motivoSuspencion"), ""));
            salida.add(fila);
        }
        salida.sort(Comparator.comparing((Map<String, Object> f) -> Objects.toString(f.get("grupo"), ""), String.CASE_INSENSITIVE_ORDER)
                .thenComparing((Map<String, Object> f) -> Objects.toString(f.get("nombre"), ""), String.CASE_INSENSITIVE_ORDER));
        return salida;
    }

    private Map<String, Object> filaAlumno(DocumentSnapshot alumno, Contexto ctx) {
        String idGrupo = clave(alumno.get("idGrupo"));
        return fila("idAlumno", clave(alumno.get("idAlumno")), "nombre", alumnos.obtenerNombreCompleto(alumno),
                "iniciales", alumnos.obtenerIniciales(alumno), "idGrupo", idGrupo,
                "grupo", ctx.grupos.getOrDefault(idGrupo, "Grupo sin nombre"), "estado", "Falta");
    }

    private boolean coincide(Map<String, Object> fila, Map<String, String> filtro) {
        return (vacio(filtro.get("idGrupo")) || igual(fila.get("idGrupo"), filtro.get("idGrupo")))
                && (vacio(filtro.get("nombre")) || normalizar(Objects.toString(fila.get("nombre"), "")).contains(normalizar(filtro.get("nombre"))))
                && (vacio(filtro.get("iniciales")) || normalizar(Objects.toString(fila.get("iniciales"), "")).contains(normalizar(filtro.get("iniciales"))));
    }

    private Map<String, String> filtros(String idGrupo, String nombre, String iniciales) {
        Map<String, String> filtros = new HashMap<>();
        filtros.put("idGrupo", idGrupo); filtros.put("nombre", nombre); filtros.put("iniciales", iniciales);
        return filtros;
    }

    private void autorizar(String codigo) throws Exception {
        if (usuarios.buscarPorCodigo(codigo) == null) throw new IllegalArgumentException("Se requiere un usuario de sistema autorizado");
    }

    private void escribirHoja(Workbook libro, String nombre, List<String> columnas, List<Map<String, Object>> filas) {
        Sheet hoja = libro.createSheet(nombre);
        Font fuente = libro.createFont(); fuente.setBold(true); fuente.setColor(IndexedColors.WHITE.getIndex());
        CellStyle estilo = libro.createCellStyle(); estilo.setFont(fuente); estilo.setFillForegroundColor(IndexedColors.DARK_RED.getIndex()); estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Row encabezado = hoja.createRow(0);
        for (int c = 0; c < columnas.size(); c++) { Cell celda = encabezado.createCell(c); celda.setCellValue(columnas.get(c)); celda.setCellStyle(estilo); }
        int indice = 1;
        for (Map<String, Object> datos : filas) {
            Row fila = hoja.createRow(indice++);
            for (int c = 0; c < columnas.size(); c++) {
                String clave = claveColumna(columnas.get(c));
                Object valor = datos.get(clave);
                Cell celda = fila.createCell(c);
                if (valor instanceof Number numero) celda.setCellValue(numero.doubleValue());
                else {
                    String texto = Objects.toString(valor, "");
                    celda.setCellValue(texto);
                    if (texto.contains("\n")) {
                        CellStyle estiloPeriodo = libro.createCellStyle(); estiloPeriodo.setWrapText(true);
                        celda.setCellStyle(estiloPeriodo);
                        fila.setHeightInPoints(32);
                    }
                }
            }
        }
        if (!filas.isEmpty() && !columnas.isEmpty()) hoja.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0, filas.size(), 0, columnas.size() - 1));
        hoja.createFreezePane(0, 1);
        for (int c = 0; c < columnas.size(); c++) hoja.setColumnWidth(c, Math.min(12000, Math.max(3000, columnas.get(c).length() * 420)));
    }

    private String claveColumna(String encabezado) {
        return switch (encabezado) {
            case "Indicador" -> "indicador"; case "Valor" -> "valor"; case "Grupo" -> "grupo"; case "ID de grupo" -> "idGrupo";
            case "ID de alumno" -> "idAlumno"; case "Alumno" -> "nombre"; case "Estado" -> "estado";
            case "Iniciales" -> "iniciales"; case "Severidad" -> "severidad"; case "Inicio" -> "fechaInicio";
            case "Fin" -> "fechaFin"; case "Periodo" -> "periodo"; case "Motivo", "Motivo de suspensión" -> "motivo"; case "Inscritos" -> "inscritos";
            case "Suspendidos" -> "suspendidos"; case "Elegibles", "Alumnos considerados" -> "elegibles"; case "Registrados" -> "registrados";
            case "Faltas" -> "faltas"; case "Asistencia (%)" -> "porcentajeAsistencia"; case "Hora programada" -> "horaProgramada";
            case "Entrada" -> "horaEntrada"; case "Minutos de retardo" -> "minutosRetardo";
            case "Suspendió" -> "nombreSuspendio"; case "Tutor" -> "nombreTutor";
            case "Teléfono del tutor" -> "telefonoTutor"; default -> encabezado;
        };
    }

    private void agregarGrupoIndicador(List<Map<String, Object>> filas, String titulo, Object grupo) {
        Map<String, Object> datos = grupo instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
        filas.add(fila("indicador", titulo, "valor", datos.getOrDefault("porcentajeAsistencia", ""),
                "grupo", datos.getOrDefault("grupo", "Sin datos"), "registrados", datos.getOrDefault("registrados", ""),
                "elegibles", datos.getOrDefault("elegibles", "")));
    }

    private Map<String, Object> sinIdentificadores(Map<String, Object> original) {
        Map<String, Object> limpio = new LinkedHashMap<>(original);
        limpio.remove("idAlumno"); limpio.remove("idGrupo"); limpio.remove("fingerprintId");
        return limpio;
    }

    @SafeVarargs private final Map<String, Object> fila(Object... pares) {
        Map<String, Object> fila = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pares.length; i += 2) fila.put(Objects.toString(pares[i]), pares[i + 1]);
        return fila;
    }

    private List<Map<String, Object>> mapas(Object valor) {
        if (!(valor instanceof List<?> lista)) return List.of();
        return lista.stream().filter(Map.class::isInstance).map(m -> (Map<String, Object>) m).collect(Collectors.toList());
    }

    private String normalizar(String texto) { return Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim().toUpperCase(Locale.ROOT); }
    private boolean vacio(String texto) { return texto == null || texto.isBlank(); }
    private boolean igual(Object a, String b) { return normalizar(Objects.toString(a, "")).equals(normalizar(b)); }
    private int numero(Object valor) { return valor instanceof Number n ? n.intValue() : 0; }
    private double decimal(Object valor) { return valor instanceof Number n ? n.doubleValue() : 0.0; }
    private String clave(Object valor) { return valor == null ? "" : Objects.toString(valor).trim(); }
    private String textoFecha(LocalDate valor) { return valor == null ? "" : valor.toString(); }

    private String periodo(Object inicio, Object fin) {
        LocalDate fechaInicio = fecha(inicio);
        LocalDate fechaFin = fecha(fin);
        String texto = fechaInicio == null ? "" : fechaInicio.toString();
        if (fechaFin != null) texto += (texto.isBlank() ? "" : "\n") + "Fin: " + fechaFin;
        return texto;
    }

    private LocalDate fecha(Object valor) {
        if (valor == null) return null;
        if (valor instanceof Timestamp ts) return ts.toDate().toInstant().atZone(ZONA).toLocalDate();
        if (valor instanceof Date date) return date.toInstant().atZone(ZONA).toLocalDate();
        if (valor instanceof String texto) {
            try { return LocalDate.parse(texto.trim()); } catch (RuntimeException ignored) { }
            try { return FirestoreUtil.toInstant(texto).atZone(ZONA).toLocalDate(); } catch (RuntimeException ignored) { }
        }
        return null;
    }

    private static class Contexto {
        final LocalDate fecha;
        final List<? extends DocumentSnapshot> alumnos;
        final Map<String, DocumentSnapshot> alumnosPorHuella;
        final Map<String, DocumentSnapshot> alumnosPorId;
        final Map<String, String> grupos;
        final Set<String> registrados;
        final Map<String, DocumentSnapshot> suspendidos;
        Contexto(LocalDate fecha, List<? extends DocumentSnapshot> alumnos, Map<String, DocumentSnapshot> alumnosPorHuella,
                 Map<String, DocumentSnapshot> alumnosPorId, Map<String, String> grupos, Set<String> registrados,
                 Map<String, DocumentSnapshot> suspendidos) {
            this.fecha = fecha; this.alumnos = alumnos; this.alumnosPorHuella = alumnosPorHuella;
            this.alumnosPorId = alumnosPorId; this.grupos = grupos; this.registrados = registrados; this.suspendidos = suspendidos;
        }
    }
}
