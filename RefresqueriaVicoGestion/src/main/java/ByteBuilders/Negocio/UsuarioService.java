package ByteBuilders.Negocio;

import ByteBuilders.Entidad.Usuario;
import ByteBuilders.Persistencia.UsuarioDAO;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class UsuarioService {

    private static final Pattern PATRON_CORREO = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PATRON_TELEFONO = Pattern.compile("^[0-9+\\-\\s]{7,20}$");
    private static final Pattern CARACTERES_PROHIBIDOS = Pattern.compile("[@#$%^&*]");
    private static final Pattern PROHIBIDOS_CORREO = Pattern.compile("[#$%^&*]");

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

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
        if (!PATRON_CORREO.matcher(usuario.getCorreo().trim()).matches()) {
            throw new IllegalArgumentException("El formato del correo electronico no es valido.");
        }

        if (usuario.getTelefono() != null && contieneCaracteresProhibidos(usuario.getTelefono())) {
            throw new IllegalArgumentException("El telefono no puede contener los caracteres @#$%^&*.");
        }

        usuario.setNombre(usuario.getNombre().trim());
        usuario.setCorreo(usuario.getCorreo().trim());
        if (usuario.getTelefono() != null) {
            usuario.setTelefono(usuario.getTelefono().trim());
        }
    }

    public List<Usuario> obtenerTodos() {
        return usuarioDAO.obtenerTodos();
    }

    public Usuario obtenerPorID(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("El ID de usuario debe ser mayor a cero.");
        }
        return usuarioDAO.obtenerPorID(id);
    }

    public boolean crearUsuario(Usuario usuario) {
        if (usuario == null) {
            throw new IllegalArgumentException("Los datos del usuario son obligatorios.");
        }
        validarDatosUsuario(usuario);

        if (usuario.getContrasenaHash() == null || usuario.getContrasenaHash().trim().isEmpty()) {
            throw new IllegalArgumentException("La contrasena del usuario es obligatoria.");
        }

        if (usuarioDAO.existeCorreoOTelefono(usuario.getCorreo(), usuario.getTelefono())) {
            throw new IllegalStateException("Ya existe un usuario registrado con ese correo o telefono.");
        }

        String rawPass = usuario.getContrasenaHash().trim();
        if (!PasswordUtil.esHash(rawPass)) {
            usuario.setContrasenaHash(PasswordUtil.generarHash(rawPass));
        }
        return usuarioDAO.insertar(usuario);
    }

    public boolean actualizarUsuario(Usuario usuario) {
        if (usuario == null || usuario.getIdUsuario() <= 0) {
            throw new IllegalArgumentException("ID de usuario invalido o datos nulos.");
        }
        validarDatosUsuario(usuario);

        Usuario existente = usuarioDAO.obtenerPorID(usuario.getIdUsuario());
        if (existente == null) {
            throw new IllegalStateException("No se puede actualizar: usuario no encontrado con ID " + usuario.getIdUsuario());
        }

        if (usuarioDAO.existeCorreoOTelefonoEnOtroUsuario(usuario.getCorreo(), usuario.getTelefono(), usuario.getIdUsuario())) {
            throw new IllegalStateException("El correo o telefono ya pertenece a otro usuario.");
        }

        if (usuario.getContrasenaHash() != null && !usuario.getContrasenaHash().trim().isEmpty()) {
            String rawPass = usuario.getContrasenaHash().trim();
            if (!PasswordUtil.esHash(rawPass)) {
                usuario.setContrasenaHash(PasswordUtil.generarHash(rawPass));
            }
        }
        return usuarioDAO.actualizar(usuario);
    }

    public boolean eliminarUsuario(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("ID invalido para eliminar usuario.");
        }

        Usuario usuario = usuarioDAO.obtenerPorID(id);
        if (usuario == null) {
            throw new IllegalStateException("No se puede eliminar: usuario no encontrado con ID " + id);
        }

        return usuarioDAO.eliminar(id);
    }

    public String validarCredencialesEntrada(String identificador, String contrasena) {
        if (identificador == null || identificador.trim().isEmpty()) {
            return "Debes ingresar tu correo electronico o numero telefonico.";
        }
        String limpio = identificador.trim();
        boolean esCorreo = PATRON_CORREO.matcher(limpio).matches();
        boolean esTelefono = PATRON_TELEFONO.matcher(limpio).matches();
        if (!esCorreo && !esTelefono) {
            return "Ingresa un correo electronico valido o un numero telefonico de 7 a 20 digitos.";
        }
        if (contrasena == null || contrasena.trim().isEmpty()) {
            return "Debes ingresar tu contrasena.";
        }
        return null;
    }

    public Usuario iniciarSesion(String identificador, String contrasena) {
        String errorValidacion = validarCredencialesEntrada(identificador, contrasena);
        if (errorValidacion != null) {
            return null;
        }
        Usuario usuario = usuarioDAO.obtenerPorIdentificador(identificador.trim());
        if (usuario == null || !PasswordUtil.verificar(contrasena, usuario.getContrasenaHash())) {
            return null;
        }
        if (!PasswordUtil.esHash(usuario.getContrasenaHash())) {
            usuarioDAO.actualizarContrasenaHash(usuario.getUsuarioID(), PasswordUtil.generarHash(contrasena));
        }
        usuario.setContrasenaHash(null);
        return usuario;
    }

    /**
     * Migra todas las contrasenas en texto plano existentes a formato PBKDF2.
     */
    public int migrarContrasenasPendientes() {
        Map<Integer, String> pendientes = usuarioDAO.obtenerContrasenasPendientesMigracion();
        int migradas = 0;
        for (Map.Entry<Integer, String> entry : pendientes.entrySet()) {
            String valor = entry.getValue();
            if (valor != null && !valor.trim().isEmpty() && !PasswordUtil.esHash(valor)) {
                if (usuarioDAO.actualizarContrasenaHash(entry.getKey(), PasswordUtil.generarHash(valor))) {
                    migradas++;
                }
            }
        }
        return migradas;
    }
}
