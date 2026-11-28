package mx.edu.cetis117.asistencia.service;

import com.google.api.core.ApiFutures;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.*;
import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.api.Test;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExportacionGruposServiceTest {
    private final Firestore db = mock(Firestore.class);
    private final ImportacionService acceso = mock(ImportacionService.class);
    private final HorarioGrupoService horarios = mock(HorarioGrupoService.class);
    private final ExportacionGruposService service = new ExportacionGruposService(db, acceso, horarios);
    private void preparar(List<QueryDocumentSnapshot> grupos) {
        CollectionReference coleccion = mock(CollectionReference.class);
        QuerySnapshot snapshot = mock(QuerySnapshot.class);
        when(db.collection("grupo")).thenReturn(coleccion);
        when(coleccion.get()).thenReturn(ApiFutures.immediateFuture(snapshot));
        when(snapshot.getDocuments()).thenReturn(grupos);
    }
    @Test void exportaDoceColumnasOrdenNumericoHorariosYCerosSinMutaciones() throws Exception {
        QueryDocumentSnapshot diez = mock(QueryDocumentSnapshot.class), dos = mock(QueryDocumentSnapshot.class);
        when(diez.get("idGrupo")).thenReturn("10");
        when(diez.get("nombre")).thenReturn("Grupo sin horarios");
        when(dos.get("idGrupo")).thenReturn("2");
        when(dos.get("nombre")).thenReturn("1° A, mañana");
        when(dos.get("horaSalida")).thenReturn("14:00");
        when(dos.get("activo")).thenReturn(false);
        when(dos.get("fechaCreacion")).thenReturn(Timestamp.parseTimestamp("2026-11-25T15:00:00Z"));
        when(horarios.obtener("2")).thenReturn(Map.of("configurado", true, "activo", false,
                "martes", "17:00", "fechaRegistro", Timestamp.parseTimestamp("2026-11-25T15:00:00Z")));
        when(horarios.obtener("10")).thenReturn(Map.of("configurado", false));
        preparar(List.of(diez, dos));
        String texto = new String(service.exportar("admin"), StandardCharsets.UTF_8);
        assertEquals('\uFEFF', texto.charAt(0));
        try (var parser = CSVFormat.DEFAULT.builder().setHeader().get().parse(new StringReader(texto.substring(1)))) {
            assertEquals(List.of(ExportacionGruposService.COLUMNAS), parser.getHeaderNames());
            var filas = parser.getRecords();
            assertEquals("2", filas.getFirst().get("idGrupo"));
            assertEquals("1° A, mañana", filas.getFirst().get("nombre"));
            assertEquals("17:00", filas.getFirst().get("horario.martes"));
            assertEquals("", filas.getFirst().get("horario.lunes"));
            assertEquals("false", filas.getFirst().get("horario.activo"));
            assertEquals("2026-11-25 09:00:00", filas.getFirst().get("horario.fechaRegistro"));
            assertEquals("", filas.get(1).get("horario.activo"));
        }
        verify(db, never()).batch();
    }
    @Test void vacioDevuelveCabecera() throws Exception {
        preparar(List.of());
        assertEquals("\uFEFF" + String.join(",", ExportacionGruposService.COLUMNAS) + "\r\n",
                new String(service.exportar("admin"), StandardCharsets.UTF_8));
        verifyNoInteractions(horarios);
    }
    @Test void tutorNoPuedeExportar() throws Exception {
        doThrow(new IllegalArgumentException("Codigo invalido")).when(acceso).autorizar("tutor");
        assertThrows(IllegalArgumentException.class, () -> service.exportar("tutor"));
        verifyNoInteractions(db, horarios);
    }
}
