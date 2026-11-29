package mx.edu.cetis117.asistencia.controller;

import jakarta.validation.Valid;
import mx.edu.cetis117.asistencia.dto.CrearSuspensionRequest;
import mx.edu.cetis117.asistencia.dto.SuspensionResponse;
import mx.edu.cetis117.asistencia.service.SuspensionService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/suspensiones")
@CrossOrigin(origins = "*")
public class SuspensionController {

    private final SuspensionService suspensiones;

    public SuspensionController(SuspensionService suspensiones) {
        this.suspensiones = suspensiones;
    }

    @GetMapping
    public List<SuspensionResponse> listar(
            @RequestHeader("X-Codigo-Sistema") String codigo,
            @RequestParam(required = false) String idGrupo,
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) String iniciales,
            @RequestParam(required = false) String estado
    ) throws Exception {
        return suspensiones.listar(codigo, idGrupo, nombre, iniciales, estado);
    }

    @PostMapping
    public SuspensionResponse crear(
            @RequestHeader("X-Codigo-Sistema") String codigo,
            @Valid @RequestBody CrearSuspensionRequest request
    ) throws Exception {
        return suspensiones.crear(request, codigo);
    }

    @DeleteMapping("/{idSuspension}")
    public Map<String, Object> cancelar(
            @PathVariable String idSuspension,
            @RequestHeader("X-Codigo-Sistema") String codigo
    ) throws Exception {
        return suspensiones.cancelar(idSuspension, codigo);
    }
}
