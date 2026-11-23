package mx.edu.cetis117.asistencia.service;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import mx.edu.cetis117.asistencia.util.FirestoreUtil;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Service;

import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class ExportacionAlumnosService {
    static final String[] COLUMNAS = {
            "idAlumno", "nombre", "apellidoPaterno", "apellidoMaterno", "idGrupo",
            "fingerprintId", "iniciales", "codigoTutorHash", "tutor.nombre",
            "tutor.parentesco", "tutor.telefono", "tutor.telefonoAlternativo",
            "tutor.correo", "activo", "fechaRegistro", "fechaActualizacion"
    };
    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Firestore firestore;
    private final ImportacionService acceso;

    public ExportacionAlumnosService(Firestore firestore, ImportacionService acceso) {
        this.firestore = firestore;
        this.acceso = acceso;
    }

    public byte[] exportar(String codigo) throws Exception {
        // Solo operadores del sistema; no aceptar codigo de tutor.
        acceso.autorizar(codigo);
        List<DocumentSnapshot> alumnos = new ArrayList<>(firestore.collection("alumnos").get().get().getDocuments());
        alumnos.sort(Comparator.comparingInt(ExportacionAlumnosService::ordenId)
                .thenComparing(ExportacionAlumnosService::idAlumno));
        StringWriter texto = new StringWriter();
        texto.write('\uFEFF'); // BOM: Excel reconoce UTF-8 y conserva acentos.
        try (CSVPrinter csv = new CSVPrinter(texto, CSVFormat.DEFAULT.builder().setHeader(COLUMNAS).get())) {
            for (DocumentSnapshot alumno : alumnos) {
                Object tutor = alumno.get("tutor");
                Map<?, ?> datosTutor = tutor instanceof Map<?, ?> mapa ? mapa : Map.of();
                List<String> fila = new ArrayList<>();
                for (String columna : COLUMNAS) {
                    Object valor;
                    if (columna.equals("idAlumno")) valor = idAlumno(alumno);
                    else if (columna.startsWith("tutor.")) valor = datosTutor.get(columna.substring(6));
                    else valor = alumno.get(columna);
                    fila.add(columna.startsWith("fecha") ? fecha(valor) : Objects.toString(valor, ""));
                }
                csv.printRecord(fila);
            }
        }
        return texto.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String idAlumno(DocumentSnapshot documento) {
        String identificador = Objects.toString(documento.get("idAlumno"), "");
        return identificador.isBlank() ? documento.getId() : identificador;
    }

    private static int ordenId(DocumentSnapshot documento) {
        try { return Integer.parseInt(idAlumno(documento)); }
        catch (NumberFormatException ex) { return Integer.MAX_VALUE; }
    }

    private static String fecha(Object valor) {
        if (valor == null) return "";
        if (valor instanceof String cadena) {
            if (cadena.isBlank()) return "";
            // Compatibilidad con fechas locales provenientes de plantillas anteriores.
            try { return LocalDateTime.parse(cadena, FECHA).format(FECHA); }
            catch (java.time.format.DateTimeParseException ignorada) { /* Intentar ISO con zona. */ }
        }
        return FirestoreUtil.toInstant(valor).atZone(ZONA).format(FECHA);
    }
}
