package mx.edu.cetis117.asistencia.controller;

import mx.edu.cetis117.asistencia.service.MonitoreoService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/monitoreo")
@CrossOrigin(origins = "*")
public class MonitoreoController {
    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private final MonitoreoService monitoreo;

    public MonitoreoController(MonitoreoService monitoreo) { this.monitoreo = monitoreo; }

    @GetMapping("/resumen")
    public Map<String, Object> resumen(@RequestHeader("X-Codigo-Sistema") String codigo,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) throws Exception {
        return monitoreo.resumen(codigo, fecha == null ? LocalDate.now(ZONA) : fecha);
    }

    @GetMapping("/faltas")
    public List<Map<String, Object>> faltas(@RequestHeader("X-Codigo-Sistema") String codigo,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                            @RequestParam(required = false) String idGrupo,
                                            @RequestParam(required = false) String nombre,
                                            @RequestParam(required = false) String iniciales) throws Exception {
        return monitoreo.faltas(codigo, fecha == null ? LocalDate.now(ZONA) : fecha, idGrupo, nombre, iniciales);
    }

    @GetMapping("/retardos")
    public List<Map<String, Object>> retardos(@RequestHeader("X-Codigo-Sistema") String codigo,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                               @RequestParam(required = false) String idGrupo,
                                               @RequestParam(required = false) String nombre,
                                               @RequestParam(required = false) String iniciales) throws Exception {
        return monitoreo.retardos(codigo, fecha == null ? LocalDate.now(ZONA) : fecha, idGrupo, nombre, iniciales);
    }

    @GetMapping("/faltas/grupos")
    public List<Map<String, Object>> faltasPorGrupo(@RequestHeader("X-Codigo-Sistema") String codigo,
                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                                    @RequestParam(required = false) String idGrupo) throws Exception {
        return monitoreo.faltasPorGrupo(codigo, fecha == null ? LocalDate.now(ZONA) : fecha, idGrupo);
    }

    @GetMapping("/suspensiones-activas")
    public List<Map<String, Object>> suspensionesActivas(@RequestHeader("X-Codigo-Sistema") String codigo,
                                                         @RequestParam(required = false) String idGrupo,
                                                         @RequestParam(required = false) String nombre,
                                                         @RequestParam(required = false) String iniciales) throws Exception {
        return monitoreo.suspensionesActivas(codigo, idGrupo, nombre, iniciales);
    }

    @GetMapping(value = "/exportar", produces = "application/vnd.ms-excel")
    public ResponseEntity<byte[]> exportar(@RequestHeader("X-Codigo-Sistema") String codigo,
                                           @RequestParam String tipo,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                           @RequestParam(required = false) String idGrupo,
                                           @RequestParam(required = false) String nombre,
                                           @RequestParam(required = false) String iniciales) throws Exception {
        LocalDate dia = fecha == null ? LocalDate.now(ZONA) : fecha;
        byte[] archivo = monitoreo.exportar(codigo, tipo, dia, idGrupo, nombre, iniciales);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.ms-excel"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=monitoreo-" + tipo.toLowerCase() + "-" + dia + ".xls")
                .body(archivo);
    }
}
