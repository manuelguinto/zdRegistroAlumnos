package mx.edu.cetis117.asistencia.controller;

import jakarta.validation.Valid;
import mx.edu.cetis117.asistencia.dto.AsistenciaResponse;
import mx.edu.cetis117.asistencia.dto.RegistroHuellaRequest;
import mx.edu.cetis117.asistencia.service.AsistenciaService;
import mx.edu.cetis117.asistencia.service.RetardoService;
import mx.edu.cetis117.asistencia.service.ImportacionService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/asistencia")
@CrossOrigin(origins = "*")
public class AsistenciaController {

    private final AsistenciaService asistenciaService;
    private final RetardoService retardoService;
    private final ImportacionService acceso;

    public AsistenciaController(
            AsistenciaService asistenciaService, RetardoService retardoService, ImportacionService acceso
    ) {
        this.asistenciaService = asistenciaService;
        this.retardoService = retardoService;
        this.acceso = acceso;
    }

    @PostMapping("/registrar")
    public AsistenciaResponse registrar(
            @Valid @RequestBody RegistroHuellaRequest request
    ) throws Exception {

        return asistenciaService.registrar(
                request.fingerprintId()
        );
    }

    @GetMapping("/retardos")
    public Map<String, Object> retardos(@RequestParam LocalDate fecha,
            @RequestHeader("X-Codigo-Sistema") String codigo) throws Exception {
        acceso.autorizar(codigo);
        return retardoService.consultar(fecha);
    }
}
