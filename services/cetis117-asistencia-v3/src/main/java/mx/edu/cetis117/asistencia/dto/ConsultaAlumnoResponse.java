package mx.edu.cetis117.asistencia.dto;

import java.util.List;
import java.util.Map;

public record ConsultaAlumnoResponse(
        String idAlumno,
        String nombreCompleto,
        String idGrupo,
        String iniciales,
        Boolean activo,
        Map<String, Object> tutor,
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        String codigoTutorHash,
        Map<String, Object> horariosGrupo,
        List<ConsultaRegistroDto> registros
) {
}
