package mx.edu.cetis117.asistencia.controller;

import mx.edu.cetis117.asistencia.service.ExportacionGruposService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExportacionGruposControllerTest {
    @Test void descargaYExigeCodigoDelSistema() throws Exception {
        var service = mock(ExportacionGruposService.class);
        byte[] csv = "idGrupo,nombre\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        when(service.exportar("admin")).thenReturn(csv);
        when(service.exportar("tutor")).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        var mvc = MockMvcBuilders.standaloneSetup(new ExportacionGruposController(service))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        mvc.perform(get("/api/grupos/exportar")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/grupos/exportar").header("X-Codigo-Sistema", "tutor")).andExpect(status().isForbidden());
        mvc.perform(get("/api/grupos/exportar").header("X-Codigo-Sistema", "admin"))
                .andExpect(status().isOk()).andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"grupos_horarios_CETis117.csv\""))
                .andExpect(header().string("Cache-Control", "no-store")).andExpect(content().bytes(csv));
    }
}
