package mx.edu.cetis117.asistencia.dto;

import jakarta.validation.constraints.NotBlank;

public record CrearUsuarioSistemaRequest(
        @NotBlank String idUsuario,
        @NotBlank String nombre,
        @NotBlank String rol,
        String tituloPuesto,
        @NotBlank String codigoSeguridad
) {
}
