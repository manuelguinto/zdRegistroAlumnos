package mx.edu.cetis117.asistencia.service;

import com.google.api.core.ApiFutures;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.*;
import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExportacionAlumnosServiceTest {
    private final Firestore db = mock(Firestore.class);
    private final ImportacionService acceso = mock(ImportacionService.class);
    private final ExportacionAlumnosService service = new ExportacionAlumnosService(db, acceso);

    private void preparar(List<QueryDocumentSnapshot> alumnos) {
        CollectionReference coleccion = mock(CollectionReference.class);
        QuerySnapshot snapshot = mock(QuerySnapshot.class);
        when(db.collection("alumnos")).thenReturn(coleccion);
        when(coleccion.get()).thenReturn(ApiFutures.immediateFuture(snapshot));
        when(snapshot.getDocuments()).thenReturn(alumnos);
    }

    @Test void conservaFormatoDePlantillaYValoresConComasAcentosYCeros() throws Exception {
        QueryDocumentSnapshot alumno = mock(QueryDocumentSnapshot.class);
        when(alumno.get("idAlumno")).thenReturn("2");
        when(alumno.get("nombre")).thenReturn("Ana, Maria");
        when(alumno.get("apellidoMaterno")).thenReturn("Méndez");
        when(alumno.get("idGrupo")).thenReturn("3");
        when(alumno.get("fingerprintId")).thenReturn(2L);
        when(alumno.get("codigoTutorHash")).thenReturn("012345");
        when(alumno.get("activo")).thenReturn(false);
        when(alumno.get("tutor")).thenReturn(Map.of("nombre", "Tutor \"A\"", "telefono", "00123"));
        when(alumno.get("fechaRegistro")).thenReturn(Timestamp.parseTimestamp("2026-11-22T15:00:00Z"));
        preparar(List.of(alumno));
        String contenido = new String(service.exportar("admin"), StandardCharsets.UTF_8);
        assertEquals('\uFEFF', contenido.charAt(0));
        try (var parser = CSVFormat.DEFAULT.builder().setHeader().get().parse(new java.io.StringReader(contenido.substring(1)))) {
            assertEquals(List.of(ExportacionAlumnosService.COLUMNAS), parser.getHeaderNames());
            var fila = parser.getRecords().getFirst();
            assertEquals("Ana, Maria", fila.get("nombre"));
            assertEquals("Méndez", fila.get("apellidoMaterno"));
            assertEquals("012345", fila.get("codigoTutorHash"));
            assertEquals("00123", fila.get("tutor.telefono"));
            assertEquals("Tutor \"A\"", fila.get("tutor.nombre"));
            assertEquals("false", fila.get("activo"));
            assertEquals("2026-11-22 09:00:00", fila.get("fechaRegistro"));
            assertEquals("", fila.get("fechaActualizacion"));
        }
        verify(acceso).autorizar("admin");
        verify(db, never()).batch();
    }

    @Test void ordenaNumericamenteYUsaIdDocumentoSiFaltaCampo() throws Exception {
        QueryDocumentSnapshot diez = mock(QueryDocumentSnapshot.class), dos = mock(QueryDocumentSnapshot.class);
        when(diez.get("idAlumno")).thenReturn("10");
        when(dos.getId()).thenReturn("2");
        preparar(List.of(diez, dos));
        String contenido = new String(service.exportar("admin"), StandardCharsets.UTF_8);
        try (var parser = CSVFormat.DEFAULT.builder().setHeader().get().parse(new java.io.StringReader(contenido.substring(1)))) {
            var filas = parser.getRecords();
            assertEquals("2", filas.get(0).get("idAlumno"));
            assertEquals("10", filas.get(1).get("idAlumno"));
        }
    }

    @Test void sinAlumnosDevuelveSoloEncabezados() throws Exception {
        preparar(List.of());
        String contenido = new String(service.exportar("admin"), StandardCharsets.UTF_8);
        assertEquals("\uFEFF" + String.join(",", ExportacionAlumnosService.COLUMNAS) + "\r\n", contenido);
    }

    @Test void codigoNoAutorizadoNoConsultaAlumnos() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(acceso).autorizar("tutor");
        assertThrows(ResponseStatusException.class, () -> service.exportar("tutor"));
        verifyNoInteractions(db);
    }
}
