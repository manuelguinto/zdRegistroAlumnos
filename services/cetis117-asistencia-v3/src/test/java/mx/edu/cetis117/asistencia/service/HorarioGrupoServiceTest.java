package mx.edu.cetis117.asistencia.service;

import com.google.api.core.ApiFutures;
import com.google.cloud.firestore.*;
import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HorarioGrupoServiceTest {
    @Test void resumenParaAlumnoCombinaCadaDiaConSuDefault() throws Exception {
        Firestore db = mock(Firestore.class);
        CollectionReference grupos = mock(CollectionReference.class), semanales = mock(CollectionReference.class);
        DocumentReference ref = mock(DocumentReference.class);
        DocumentSnapshot grupo = mock(DocumentSnapshot.class);
        when(db.collection("grupo")).thenReturn(grupos);
        when(grupos.document("1")).thenReturn(ref);
        when(ref.get()).thenReturn(ApiFutures.immediateFuture(grupo));
        when(grupo.exists()).thenReturn(true);
        when(grupo.get("nombre")).thenReturn("1 A");
        when(grupo.get("horaSalida")).thenReturn("14:00");
        when(db.collection("horarioGrupo")).thenReturn(semanales);
        Query query = mock(Query.class);
        QuerySnapshot snapshot = mock(QuerySnapshot.class);
        QueryDocumentSnapshot horario = mock(QueryDocumentSnapshot.class);
        when(semanales.whereEqualTo("idGrupo", "1")).thenReturn(query);
        when(query.get()).thenReturn(ApiFutures.immediateFuture(snapshot));
        when(snapshot.getDocuments()).thenReturn(List.of(horario));
        when(horario.getBoolean("activo")).thenReturn(true);
        when(horario.get("martes")).thenReturn("17:00");
        var service = new HorarioGrupoService(db);
        var resumen = service.resumenSemanal("1");
        assertEquals("1 A", resumen.get("nombreGrupo"));
        for (String dia : HorarioGrupoService.DIAS) assertEquals(dia.equals("martes") ? "17:00" : "14:00", resumen.get(dia));
        when(horario.getBoolean("activo")).thenReturn(false);
        assertEquals("14:00", service.resumenSemanal("1").get("martes"));
    }
    @Test void martesConfiguradoYTodosLosOtrosDiasUsanDefault() {
        Map<String, Object> horario = Map.of("activo", true, "martes", "17:00");
        LocalDate lunes = LocalDate.of(2026, 11, 23);
        for (int i = 0; i < 7; i++) assertEquals(i == 1 ? "17:00" : "14:00",
                HorarioGrupoService.resolver("14:00", horario, lunes.plusDays(i)));
        assertEquals("14:00", HorarioGrupoService.resolver("14:00", Map.of("activo", false, "martes", "17:00"), lunes.plusDays(1)));
        assertEquals("14:00", HorarioGrupoService.resolver("14:00", Map.of("activo", true, "martes", ""), lunes.plusDays(1)));
        assertEquals("17:00", HorarioGrupoService.resolver(null, horario, lunes.plusDays(1)));
    }

    @Test void configuracionInvalidaNoAdelantaLaSalida() {
        assertThrows(IllegalArgumentException.class, () -> HorarioGrupoService.resolver("14:00",
                Map.of("activo", true, "martes", "25:00"), LocalDate.of(2026, 11, 24)));
    }

    @Test void guardaEnElDocumentoExistenteAunqueSuIdNoSeaElDelGrupo() throws Exception {
        Firestore db = mock(Firestore.class);
        CollectionReference col = mock(CollectionReference.class);
        Query query = mock(Query.class);
        QuerySnapshot snapshot = mock(QuerySnapshot.class);
        QueryDocumentSnapshot doc = mock(QueryDocumentSnapshot.class);
        DocumentReference ref = mock(DocumentReference.class);
        when(db.collection("horarioGrupo")).thenReturn(col);
        when(col.whereEqualTo("idGrupo", "1")).thenReturn(query);
        when(query.get()).thenReturn(ApiFutures.immediateFuture(snapshot));
        when(snapshot.getDocuments()).thenReturn(List.of(doc));
        when(doc.getBoolean("activo")).thenReturn(true);
        when(doc.getId()).thenReturn("horarioGrupo");
        when(doc.getReference()).thenReturn(ref);
        var escritura = new HorarioGrupoService(db).preparar("1", Map.of("martes", "17:00"));
        assertSame(ref, escritura.referencia());
        assertEquals("", escritura.datos().get("lunes"));
        assertEquals("17:00", escritura.datos().get("martes"));
        assertEquals("1", escritura.datos().get("idGrupo"));
    }

    @Test void csvAntiguoNoCreaHorariosYCsvNuevoNormalizaHorasExcel() throws Exception {
        try (var parser = CSVFormat.DEFAULT.builder().setHeader().get().parse(new StringReader("idGrupo,nombre\n1,A"))) {
            assertNull(ImportacionService.horarioCsv(parser.getRecords().getFirst()));
        }
        try (var parser = CSVFormat.DEFAULT.builder().setHeader().get().parse(new StringReader(
                "idGrupo,nombre,horario.martes,horario.activo\n1,A,\"0,708333333333333\",true"))) {
            var horario = ImportacionService.horarioCsv(parser.getRecords().getFirst());
            assertEquals("17:00", horario.get("martes"));
            assertEquals("", horario.get("lunes"));
        }
    }

    @Test void importaGrupoYHorarioEnElMismoLoteYNoEscribeSiHoraEsInvalida() throws Exception {
        Firestore db = mock(Firestore.class);
        UsuarioSistemaService usuarios = mock(UsuarioSistemaService.class);
        HorarioGrupoService horarios = mock(HorarioGrupoService.class);
        when(usuarios.buscarPorCodigo("admin")).thenReturn(mock(DocumentSnapshot.class));
        CollectionReference grupo = mock(CollectionReference.class);
        QuerySnapshot vacio = mock(QuerySnapshot.class);
        when(db.collection("grupo")).thenReturn(grupo);
        when(grupo.get()).thenReturn(ApiFutures.immediateFuture(vacio));
        when(vacio.getDocuments()).thenReturn(List.of());
        DocumentReference refGrupo = mock(DocumentReference.class), refHorario = mock(DocumentReference.class);
        when(grupo.document("1")).thenReturn(refGrupo);
        Map<String, Object> datos = Map.of("idGrupo", "1", "martes", "17:00");
        when(horarios.preparar(eq("1"), anyMap())).thenReturn(new HorarioGrupoService.Escritura(refHorario, datos));
        WriteBatch batch = mock(WriteBatch.class);
        when(db.batch()).thenReturn(batch);
        when(batch.commit()).thenReturn(ApiFutures.immediateFuture(List.of()));
        var servicio = new ImportacionService(db, usuarios, horarios);
        String csv = "idGrupo,nombre,horario.martes\n1,Primero,17:00";
        var resultado = servicio.importar(new MockMultipartFile("file", csv.getBytes(StandardCharsets.UTF_8)), "grupo", "admin");
        assertEquals(1, resultado.get("insertados"));
        verify(batch).set(eq(refGrupo), anyMap(), any(SetOptions.class));
        verify(batch).set(eq(refHorario), eq(datos), any(SetOptions.class));
        verify(batch).commit();
        reset(batch);
        assertThrows(ValidacionImportacionException.class, () -> servicio.importar(
                new MockMultipartFile("file", csv.replace("17:00", "25:00").getBytes(StandardCharsets.UTF_8)), "grupo", "admin"));
        verifyNoInteractions(batch);
    }
}
