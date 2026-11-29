package mx.edu.cetis117.asistencia.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import mx.edu.cetis117.asistencia.dto.ActualizarUsuarioSistemaRequest;
import mx.edu.cetis117.asistencia.dto.CrearUsuarioSistemaRequest;
import mx.edu.cetis117.asistencia.dto.UsuarioSistemaResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AdministracionUsuarioSistemaService {

    private final Firestore firestore;
    private final UsuarioSistemaService autenticacion;

    public AdministracionUsuarioSistemaService(
            Firestore firestore,
            UsuarioSistemaService autenticacion
    ) {
        this.firestore = firestore;
        this.autenticacion = autenticacion;
    }

    public List<UsuarioSistemaResponse> listar(String codigo)
            throws Exception {
        autorizar(codigo);

        QuerySnapshot consulta = coleccion().get().get();
        List<UsuarioSistemaResponse> resultado = new ArrayList<>();
        for (DocumentSnapshot documento : consulta.getDocuments()) {
            resultado.add(respuesta(documento));
        }
        resultado.sort(Comparator.comparing(
                UsuarioSistemaResponse::idUsuario,
                String.CASE_INSENSITIVE_ORDER
        ));
        return resultado;
    }

    public UsuarioSistemaResponse crear(
            CrearUsuarioSistemaRequest request,
            String codigo
    ) throws Exception {
        autorizar(codigo);

        String id = siguienteIdUsuario();
        String codigoSeguridad = normalizarCodigo(request.codigoSeguridad());
        asegurarIdDisponible(id, null);
        asegurarCodigoDisponible(codigoSeguridad, null);

        Map<String, Object> datos = new HashMap<>();
        datos.put("idUsuario", id);
        datos.put("nombre", request.nombre().trim());
        datos.put("rol", request.rol().trim());
        datos.put("tituloPuesto", textoOpcional(request.tituloPuesto()));
        // El acceso actual consulta el campo codigoHash directamente.
        datos.put("codigoHash", codigoSeguridad);
        datos.put("activo", true);
        datos.put("fechaCreacion", Timestamp.now());

        DocumentReference referencia = coleccion().document();
        referencia.set(datos).get();
        return respuesta(datos);
    }

    public UsuarioSistemaResponse actualizar(
            String idUsuario,
            ActualizarUsuarioSistemaRequest request,
            String codigo
    ) throws Exception {
        DocumentSnapshot actor = autorizar(codigo);
        DocumentSnapshot existente = buscarPorId(idUsuario);
        if (existente == null) {
            throw new IllegalArgumentException("Usuario de sistema no encontrado");
        }

        boolean activo = request.activo() == null
                ? Boolean.TRUE.equals(existente.getBoolean("activo"))
                : request.activo();
        if (!activo && normalizarId(idUsuario).equals(
                normalizarId(actor.getString("idUsuario")))) {
            throw new IllegalArgumentException(
                    "No puedes desactivar tu propio usuario mientras tienes la sesión activa"
            );
        }

        Map<String, Object> cambios = new HashMap<>();
        cambios.put("nombre", request.nombre().trim());
        cambios.put("rol", request.rol().trim());
        cambios.put("tituloPuesto", textoOpcional(request.tituloPuesto()));
        cambios.put("activo", activo);
        cambios.put("fechaActualizacion", Timestamp.now());

        if (request.codigoSeguridad() != null
                && !request.codigoSeguridad().isBlank()) {
            String nuevoCodigo = normalizarCodigo(request.codigoSeguridad());
            asegurarCodigoDisponible(nuevoCodigo, existente.getId());
            cambios.put("codigoHash", nuevoCodigo);
        }

        existente.getReference().update(cambios).get();
        Map<String, Object> actualizado = new HashMap<>(existente.getData());
        actualizado.putAll(cambios);
        actualizado.put("idUsuario", existente.getString("idUsuario"));
        return respuesta(actualizado);
    }

    public Map<String, Object> eliminar(
            String idUsuario,
            String codigo
    ) throws Exception {
        DocumentSnapshot actor = autorizar(codigo);
        DocumentSnapshot existente = buscarPorId(idUsuario);
        if (existente == null) {
            throw new IllegalArgumentException("Usuario de sistema no encontrado");
        }
        if (normalizarId(idUsuario).equals(
                normalizarId(actor.getString("idUsuario")))) {
            throw new IllegalArgumentException(
                    "No puedes eliminar tu propio usuario mientras tienes la sesión activa"
            );
        }

        existente.getReference().update(Map.of(
                "activo", false,
                "fechaActualizacion", Timestamp.now()
        )).get();

        return Map.of(
                "idUsuario", existente.getString("idUsuario"),
                "activo", false,
                "mensaje", "Usuario eliminado"
        );
    }

    private DocumentSnapshot autorizar(String codigo) throws Exception {
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("Código de sistema requerido");
        }
        DocumentSnapshot usuario = autenticacion.buscarPorCodigo(codigo.trim());
        if (usuario == null) {
            throw new IllegalArgumentException("Código de usuario de sistema inválido");
        }
        return usuario;
    }

    private DocumentSnapshot buscarPorId(String idUsuario) throws Exception {
        String idNormalizado = normalizarId(idUsuario);
        QuerySnapshot consulta = coleccion().get().get();
        DocumentSnapshot encontrado = null;
        for (DocumentSnapshot documento : consulta.getDocuments()) {
            String idExistente = documento.getString("idUsuario");
            if (idExistente != null
                    && idNormalizado.equals(normalizarId(idExistente))) {
                if (encontrado != null) {
                    throw new IllegalArgumentException(
                            "Hay usuarios con el mismo ID; corrige el catálogo antes de editar"
                    );
                }
                encontrado = documento;
            }
        }
        return encontrado;
    }

    private void asegurarIdDisponible(String id, String documentoIgnorado)
            throws Exception {
        for (DocumentSnapshot documento : coleccion().get().get().getDocuments()) {
            String idExistente = documento.getString("idUsuario");
            if (idExistente != null
                    && id.equals(normalizarId(idExistente))
                    && !documento.getId().equals(documentoIgnorado)) {
                throw new IllegalArgumentException("El ID de usuario ya está registrado");
            }
        }
    }

    private String siguienteIdUsuario() throws Exception {
        long maximo = 0;
        for (DocumentSnapshot documento : coleccion().get().get().getDocuments()) {
            maximo = Math.max(maximo, idNumerico(documento.getId()));
            maximo = Math.max(maximo, idNumerico(documento.getString("idUsuario")));
        }
        if (maximo == Long.MAX_VALUE) {
            throw new IllegalArgumentException("Se alcanzó el límite de IDs de usuarios");
        }
        return Long.toString(maximo + 1);
    }

    private static long idNumerico(String valor) {
        if (valor == null || !valor.matches("[0-9]+")) {
            return 0;
        }
        try {
            return Long.parseLong(valor);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private void asegurarCodigoDisponible(
            String codigo,
            String documentoIgnorado
    ) throws Exception {
        for (DocumentSnapshot documento : coleccion().get().get().getDocuments()) {
            if (codigo.equals(documento.getString("codigoHash"))
                    && !documento.getId().equals(documentoIgnorado)) {
                throw new IllegalArgumentException(
                        "El código de seguridad ya pertenece a otro usuario"
                );
            }
        }
        if (!firestore.collection("alumnos")
                .whereEqualTo("codigoTutorHash", codigo)
                .limit(1)
                .get()
                .get()
                .isEmpty()) {
            throw new IllegalArgumentException(
                    "El código de seguridad ya está asignado a un tutor"
            );
        }
    }

    private CollectionReference coleccion() {
        return firestore.collection("usuariosSistema");
    }

    private static String normalizarId(String valor) {
        if (valor == null || !valor.trim().matches("[A-Za-z0-9._-]{1,30}")) {
            throw new IllegalArgumentException(
                    "El ID de usuario debe tener de 1 a 30 caracteres: letras, números, punto, guion o guion bajo"
            );
        }
        return valor.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizarCodigo(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("El código de seguridad es obligatorio");
        }
        return valor.trim();
    }

    private static String textoOpcional(String valor) {
        return valor == null ? "" : valor.trim();
    }

    private static UsuarioSistemaResponse respuesta(DocumentSnapshot documento) {
        return respuesta(documento.getData());
    }

    private static UsuarioSistemaResponse respuesta(Map<String, Object> datos) {
        Object activo = datos.get("activo");
        return new UsuarioSistemaResponse(
                String.valueOf(datos.getOrDefault("idUsuario", "")),
                String.valueOf(datos.getOrDefault("nombre", "")),
                String.valueOf(datos.getOrDefault("rol", "")),
                String.valueOf(datos.getOrDefault("tituloPuesto", "")),
                Boolean.TRUE.equals(activo)
        );
    }
}
