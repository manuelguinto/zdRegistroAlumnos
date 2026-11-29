package mx.edu.cetis117.asistencia.dto;

public record SuspensionResponse(
        String idSuspension,
        String fechaInicioSuspencion,
        String fechaFinSuspencion,
        String idAlumno,
        String nombreAlumno,
        String iniciales,
        String idGrupo,
        String nombreGrupo,
        String estado,
        String motivoSuspencion,
        String severidad,
        String suspendidoPor,
        String nombreSuspendio,
        String nombreTutor,
        String telefonoTutor
) {
}
