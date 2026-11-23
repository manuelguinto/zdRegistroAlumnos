package mx.edu.cetis117.asistencia.controller;

import mx.edu.cetis117.asistencia.service.ExportacionAlumnosService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@CrossOrigin(origins = "*", exposedHeaders = HttpHeaders.CONTENT_DISPOSITION)
public class ExportacionAlumnosController {
    private final ExportacionAlumnosService service;

    public ExportacionAlumnosController(ExportacionAlumnosService service) {
        this.service = service;
    }

    @GetMapping(value = "/api/alumnos/exportar", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> exportar(@RequestHeader("X-Codigo-Sistema") String codigo) throws Exception {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"alumnos_CETis117.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.exportar(codigo));
    }
}
