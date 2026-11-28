package mx.edu.cetis117.asistencia.controller;

import mx.edu.cetis117.asistencia.service.ExportacionGruposService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@CrossOrigin(origins = "*", exposedHeaders = HttpHeaders.CONTENT_DISPOSITION)
public class ExportacionGruposController {
    private final ExportacionGruposService service;
    public ExportacionGruposController(ExportacionGruposService service) { this.service = service; }
    @GetMapping(value = "/api/grupos/exportar", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> exportar(@RequestHeader("X-Codigo-Sistema") String codigo) throws Exception {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"grupos_horarios_CETis117.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(service.exportar(codigo));
    }
}
