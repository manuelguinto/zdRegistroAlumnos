package mx.edu.cetis117.asistencia.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.api.core.ApiFutures;
import com.google.cloud.firestore.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConsultaCodigoTutorTest {
    @Test void sistemaRecibeCodigoYTutorNoLoRecibe() throws Exception {
        Firestore db = mock(Firestore.class);
        AlumnoService alumnos = mock(AlumnoService.class);
        UsuarioSistemaService usuarios = mock(UsuarioSistemaService.class);
        QueryDocumentSnapshot alumno = mock(QueryDocumentSnapshot.class);
        when(alumno.getString("idAlumno")).thenReturn("1");
        when(alumno.getString("codigoTutorHash")).thenReturn("012345");
        when(alumno.getLong("fingerprintId")).thenReturn(1L);
        when(alumnos.obtenerNombreCompleto(alumno)).thenReturn("Alumno de prueba");
        when(usuarios.buscarPorCodigo("sistema")).thenReturn(mock(DocumentSnapshot.class));
        when(alumnos.buscarPorCodigoTutor("tutor")).thenReturn(alumno);
        QuerySnapshot vacio = mock(QuerySnapshot.class), listado = mock(QuerySnapshot.class);
        when(vacio.getDocuments()).thenReturn(List.of());
        when(listado.getDocuments()).thenReturn(List.of(alumno));
        CollectionReference alumnosRef = mock(CollectionReference.class), registrosRef = mock(CollectionReference.class), autorizacionesRef = mock(CollectionReference.class);
        Query alumnosQuery = mock(Query.class), registrosQuery = mock(Query.class);
        when(db.collection("alumnos")).thenReturn(alumnosRef);
        when(alumnosRef.whereEqualTo("activo", true)).thenReturn(alumnosQuery);
        when(alumnosQuery.get()).thenReturn(ApiFutures.immediateFuture(listado));
        when(db.collection("registro")).thenReturn(registrosRef);
        when(registrosRef.whereEqualTo("fingerprintId", 1L)).thenReturn(registrosQuery);
        when(registrosQuery.get()).thenReturn(ApiFutures.immediateFuture(vacio));
        when(db.collection("autorizacionesSalida")).thenReturn(autorizacionesRef);
        when(autorizacionesRef.get()).thenReturn(ApiFutures.immediateFuture(vacio));
        var horarios = mock(HorarioGrupoService.class);
        when(horarios.resumenSemanal(anyString())).thenReturn(java.util.Map.of("lunes", "14:00", "martes", "17:00"));
        var service = new ConsultaService(db, alumnos, usuarios, horarios);
        var sistema = service.consultar("sistema", null, null, null).getFirst();
        assertEquals("012345", sistema.codigoTutorHash());
        var tutor = service.consultar("tutor", null, null, null).getFirst();
        assertNull(tutor.codigoTutorHash());
        assertEquals("17:00", tutor.horariosGrupo().get("martes"));
        assertEquals("14:00", sistema.horariosGrupo().get("lunes"));
        ObjectMapper mapper = new ObjectMapper();
        assertTrue(mapper.writeValueAsString(sistema).contains("\"codigoTutorHash\":\"012345\""));
        assertFalse(mapper.writeValueAsString(tutor).contains("codigoTutorHash"));
    }
}
