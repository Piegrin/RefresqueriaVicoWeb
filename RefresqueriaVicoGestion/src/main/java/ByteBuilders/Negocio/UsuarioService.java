package ByteBuilders.Negocio;

import ByteBuilders.Entidad.Usuario;
import ByteBuilders.Persistencia.UsuarioDAO;
import java.util.List;
import java.util.regex.Pattern;

public class UsuarioService {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    private static final Pattern CARACTERES_PROHIBIDOS = Pattern.compile("[@#$%^&*]");
    private static final Pattern PROHIBIDOS_CORREO = Pattern.compile("[#$%^&*]");

    private boolean contieneCaracteresProhibidos(String texto) {
        return texto != null && CARACTERES_PROHIBIDOS.matcher(texto).find();
    }

    private void validarDatosUsuario(Usuario usuario) {
        if (usuario.getNombre() == null || usuario.getNombre().trim().isEmpty()) {
            throw new IllegalArgumentException("El nombre del usuario es obligatorio.");
        }
        if (contieneCaracteresProhibidos(usuario.getNombre())) {
            throw new IllegalArgumentException("El nombre no puede contener los caracteres @#$%^&*.");
        }

        if (usuario.getCorreo() == null || usuario.getCorreo().trim().isEmpty()) {
            throw new IllegalArgumentException("El correo del usuario es obligatorio.");
        }
        if (PROHIBIDOS_CORREO.matcher(usuario.getCorreo()).find()) {
            throw new IllegalArgumentException("El correo contiene caracteres no permitidos (#$%^&*).");
        }

        if (usuario.getTelefono() != null && contieneCaracteresProhibidos(usuario.getTelefono())) {
            throw new IllegalArgumentException("El teléfono no puede contener los caracteres @#$%^&*.");
        }
    }

    /**
     * Obtiene todos los usuarios del sistema.
     */
    public List<Usuario> obtenerTodos() {
        return usuarioDAO.obtenerTodos();
    }

    /**
     * Obtiene un usuario por su ID.
     */
    public Usuario obtenerPorID(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("El ID de usuario debe ser mayor a cero.");
        }
        return usuarioDAO.obtenerPorID(id);
    }

    /**
     * Crea un nuevo usuario validando sus datos básicos.
     */
    public boolean crearUsuario(Usuario usuario) {
        if (usuario == null) {
            throw new IllegalArgumentException("Los datos del usuario son obligatorios.");
        }
        validarDatosUsuario(usuario);

        // Si agregas una validación de correo duplicado en UsuarioDAO, lánzala aquí como 409:
        // if (usuarioDAO.existePorCorreo(usuario.getCorreo())) {
        //     throw new IllegalStateException("Ya existe un usuario registrado con ese correo.");
        // }

        return usuarioDAO.insertar(usuario);
    }

    /**
     * Actualiza los datos de un usuario existente.
     */
    public boolean actualizarUsuario(Usuario usuario) {
        if (usuario == null || usuario.getIdUsuario() <= 0) {
            throw new IllegalArgumentException("ID de usuario inválido o datos nulos.");
        }
        validarDatosUsuario(usuario);

        Usuario existente = usuarioDAO.obtenerPorID(usuario.getIdUsuario());
        if (existente == null) {
            throw new IllegalStateException("No se puede actualizar: usuario no encontrado con ID " + usuario.getIdUsuario());
        }

        return usuarioDAO.actualizar(usuario);
    }

    /**
     * Elimina un usuario por su ID.
     */
    public boolean eliminarUsuario(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("ID inválido para eliminar usuario.");
        }

        Usuario usuario = usuarioDAO.obtenerPorID(id);
        if (usuario == null) {
            throw new IllegalStateException("No se puede eliminar: usuario no encontrado con ID " + id);
        }

        return usuarioDAO.eliminar(id);
    }

    public Usuario iniciarSesion(String correo, String contrasena) {
        if (correo == null || correo.trim().isEmpty() || contrasena == null || contrasena.trim().isEmpty()) {
            return null;
        }
        return usuarioDAO.obtenerPorCredenciales(correo, contrasena);
    }
}
