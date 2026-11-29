package mx.edu.cetis117.asistencia.dto;

import jakarta.validation.constraints.NotBlank;

public record ActualizarUsuarioSistemaRequest(
        @NotBlank String nombre,
        @NotBlank String rol,
        String tituloPuesto,
        String codigoSeguridad,
        Boolean activo
) {
}
