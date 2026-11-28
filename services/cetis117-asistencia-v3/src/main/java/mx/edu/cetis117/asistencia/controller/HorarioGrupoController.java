package mx.edu.cetis117.asistencia.controller;

import mx.edu.cetis117.asistencia.service.HorarioGrupoService;
import mx.edu.cetis117.asistencia.service.ImportacionService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class HorarioGrupoController {
    private final HorarioGrupoService horarios;
    private final ImportacionService acceso;
    public HorarioGrupoController(HorarioGrupoService horarios, ImportacionService acceso) {
        this.horarios = horarios; this.acceso = acceso;
    }
    @GetMapping("/api/grupos/{idGrupo}/horarios")
    public Map<String, Object> obtener(@PathVariable String idGrupo,
            @RequestHeader("X-Codigo-Sistema") String codigo) throws Exception {
        acceso.autorizar(codigo);
        if (!idGrupo.matches("[0-9]{1,4}") || Integer.parseInt(idGrupo) < 1 || Integer.parseInt(idGrupo) > 1000)
            throw new IllegalArgumentException("idGrupo invalido");
        return horarios.obtener(Integer.toString(Integer.parseInt(idGrupo)));
    }
}
