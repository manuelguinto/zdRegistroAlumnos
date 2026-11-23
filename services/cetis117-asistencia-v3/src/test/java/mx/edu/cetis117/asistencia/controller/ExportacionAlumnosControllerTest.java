package mx.edu.cetis117.asistencia.controller;

import mx.edu.cetis117.asistencia.service.ExportacionAlumnosService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.nio.charset.StandardCharsets;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExportacionAlumnosControllerTest {
    @Test void descargaCsvConNombreYCabecerasSinCache() throws Exception {
        var service = mock(ExportacionAlumnosService.class);
        byte[] csv = "\uFEFFidAlumno,nombre\r\n1,Ana\r\n".getBytes(StandardCharsets.UTF_8);
        when(service.exportar("admin")).thenReturn(csv);
        var mvc = MockMvcBuilders.standaloneSetup(new ExportacionAlumnosController(service))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        mvc.perform(get("/api/alumnos/exportar").header("X-Codigo-Sistema", "admin"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"alumnos_CETis117.csv\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().bytes(csv));
    }

    @Test void exigeEncabezadoYRechazaTutor() throws Exception {
        var service = mock(ExportacionAlumnosService.class);
        when(service.exportar("tutor")).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Codigo invalido"));
        var mvc = MockMvcBuilders.standaloneSetup(new ExportacionAlumnosController(service))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        mvc.perform(get("/api/alumnos/exportar")).andExpect(status().isBadRequest());
        verify(service, never()).exportar(null);
        mvc.perform(get("/api/alumnos/exportar").header("X-Codigo-Sistema", "tutor"))
                .andExpect(status().isForbidden());
    }
}
