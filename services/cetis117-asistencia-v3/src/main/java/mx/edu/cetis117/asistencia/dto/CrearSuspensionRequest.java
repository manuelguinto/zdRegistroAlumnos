package mx.edu.cetis117.asistencia.dto;

import jakarta.validation.constraints.NotBlank;

public record CrearSuspensionRequest(
        @NotBlank String idAlumno,
        @NotBlank String fechaInicioSuspencion,
        @NotBlank String fechaFinSuspencion,
        @NotBlank String motivoSuspencion,
        @NotBlank String severidad
) {
}
