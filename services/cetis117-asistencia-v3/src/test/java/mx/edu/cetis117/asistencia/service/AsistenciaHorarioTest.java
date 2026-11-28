package mx.edu.cetis117.asistencia.service;

import com.google.api.core.ApiFutures;
import com.google.cloud.firestore.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AsistenciaHorarioTest {
    @Test void registroUsaHorarioDelDiaInclusoSinHoraDefault() throws Exception {
        Firestore db = mock(Firestore.class);
        AlumnoService alumnos = mock(AlumnoService.class);
        AutorizacionService autorizaciones = mock(AutorizacionService.class);
        SystemParamsService parametros = mock(SystemParamsService.class);
        HorarioGrupoService horarios = mock(HorarioGrupoService.class);
        DocumentSnapshot alumno = mock(DocumentSnapshot.class), registro = mock(DocumentSnapshot.class);
        when(alumnos.buscarPorFingerprint(1L)).thenReturn(alumno);
        when(alumno.get("idGrupo")).thenReturn("2");
        when(parametros.getRequiereAutorizacionSalida()).thenReturn(true);
        CollectionReference registros = mock(CollectionReference.class), grupos = mock(CollectionReference.class);
        DocumentReference ref = mock(DocumentReference.class);
        when(db.collection("registro")).thenReturn(registros);
        when(registros.document(anyString())).thenReturn(ref);
        when(ref.get()).thenReturn(ApiFutures.immediateFuture(registro));
        when(registro.exists()).thenReturn(true);
        when(ref.update(anyMap())).thenReturn(ApiFutures.immediateFuture(null));
        when(db.collection("grupo")).thenReturn(grupos);
        Query query = mock(Query.class);
        when(grupos.whereEqualTo("idGrupo", "2")).thenReturn(query);
        when(query.whereEqualTo("activo", true)).thenReturn(query);
        when(query.limit(1)).thenReturn(query);
        QuerySnapshot snapshot = mock(QuerySnapshot.class);
        QueryDocumentSnapshot grupo = mock(QueryDocumentSnapshot.class);
        when(snapshot.isEmpty()).thenReturn(false);
        when(snapshot.getDocuments()).thenReturn(List.of(grupo));
        when(query.get()).thenReturn(ApiFutures.immediateFuture(snapshot));
        when(horarios.horaSalida(eq("2"), isNull(), any(LocalDate.class))).thenReturn("00:00");
        var service = new AsistenciaService(db, alumnos, autorizaciones, parametros, horarios);
        assertEquals("SALIDA_REGISTRADA", service.registrar(1L).resultado());
        verify(horarios).horaSalida(eq("2"), isNull(), any(LocalDate.class));
        verify(ref).update(anyMap());
    }

    @Test void estadoDeGrupoYRegistroCompartenHorarioResuelto() throws Exception {
        Firestore db = mock(Firestore.class);
        UsuarioSistemaService usuarios = mock(UsuarioSistemaService.class);
        HorarioGrupoService horarios = mock(HorarioGrupoService.class);
        when(usuarios.buscarPorCodigo("admin")).thenReturn(mock(DocumentSnapshot.class));
        CollectionReference grupos = mock(CollectionReference.class), autorizaciones = mock(CollectionReference.class);
        Query consulta = mock(Query.class);
        QuerySnapshot vacio = mock(QuerySnapshot.class), snapshot = mock(QuerySnapshot.class);
        when(db.collection("autorizacionesSalida")).thenReturn(autorizaciones);
        when(autorizaciones.whereEqualTo(eq("fecha"), anyString())).thenReturn(consulta);
        when(consulta.get()).thenReturn(ApiFutures.immediateFuture(vacio));
        when(vacio.getDocuments()).thenReturn(List.of());
        when(db.collection("grupo")).thenReturn(grupos);
        when(grupos.get()).thenReturn(ApiFutures.immediateFuture(snapshot));
        QueryDocumentSnapshot grupo = mock(QueryDocumentSnapshot.class);
        when(grupo.getBoolean("activo")).thenReturn(true);
        when(grupo.get("idGrupo")).thenReturn("2");
        when(grupo.getString("horaSalida")).thenReturn("14:00");
        when(snapshot.getDocuments()).thenReturn(List.of(grupo));
        when(horarios.horaSalida(eq("2"), eq("14:00"), any(LocalDate.class))).thenReturn("00:00");
        var salida = new GrupoService(db, usuarios, horarios).listar("admin").getFirst();
        assertEquals("00:00", salida.horaSalida());
        assertEquals("SALIDA_POR_HORARIO", salida.estadoSalida());
        assertTrue(salida.salidaHabilitada());
    }
}
