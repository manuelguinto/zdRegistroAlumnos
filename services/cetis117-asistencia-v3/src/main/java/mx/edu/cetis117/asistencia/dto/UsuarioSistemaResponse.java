package mx.edu.cetis117.asistencia.dto;

public record UsuarioSistemaResponse(
        String idUsuario,
        String nombre,
        String rol,
        String tituloPuesto,
        boolean activo
) {
}
