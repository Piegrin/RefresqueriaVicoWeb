package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.*;
import java.sql.*;
import java.util.*;

public class UsuarioDAO {

    private Usuario mapearUsuario(ResultSet rs, RolDAO rolDAO, boolean incluirHash) throws SQLException {
        Rol rol = null;
        int rolID = rs.getInt("RolID");
        if (rolID > 0) {
            rol = rolDAO.obtenerPorID(rolID);
        }
        return new Usuario(
                rs.getInt("UsuarioID"),
                rs.getString("Nombre"),
                rs.getString("Correo"),
                rs.getString("Telefono"),
                incluirHash ? rs.getString("ContrasenaHash") : null,
                rol,
                rs.getTimestamp("FechaCreacion")
        );
    }

    public Usuario obtenerPorID(int id) {
        String sql = "SELECT * FROM Usuarios WHERE UsuarioID = ?";
        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return null;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, id);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return mapearUsuario(rs, new RolDAO(), false);
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public List<Usuario> obtenerTodos() {
        List<Usuario> lista = new ArrayList<>();
        String sql = "SELECT * FROM Usuarios";

        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return lista;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql);
                 ResultSet rs = stmt.executeQuery()) {
                RolDAO rolDAO = new RolDAO();
                while (rs.next()) {
                    lista.add(mapearUsuario(rs, rolDAO, false));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public boolean existeCorreoOTelefono(String correo, String telefono) {
        String correoLimpio = correo == null ? "" : correo.trim();
        String telLimpio = telefono == null ? "" : telefono.trim();
        boolean verificarTel = !telLimpio.isEmpty();

        String sql = verificarTel
                ? "SELECT COUNT(*) FROM Usuarios WHERE LOWER(Correo) = LOWER(?) OR Telefono = ?"
                : "SELECT COUNT(*) FROM Usuarios WHERE LOWER(Correo) = LOWER(?)";

        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return false;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, correoLimpio);
                if (verificarTel) {
                    stmt.setString(2, telLimpio);
                }
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt(1) > 0;
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public boolean existeCorreoOTelefonoEnOtroUsuario(String correo, String telefono, int usuarioIdExcluir) {
        String correoLimpio = correo == null ? "" : correo.trim();
        String telLimpio = telefono == null ? "" : telefono.trim();
        boolean verificarTel = !telLimpio.isEmpty();

        String sql = verificarTel
                ? "SELECT COUNT(*) FROM Usuarios WHERE (LOWER(Correo) = LOWER(?) OR Telefono = ?) AND UsuarioID != ?"
                : "SELECT COUNT(*) FROM Usuarios WHERE LOWER(Correo) = LOWER(?) AND UsuarioID != ?";

        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return false;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, correoLimpio);
                if (verificarTel) {
                    stmt.setString(2, telLimpio);
                    stmt.setInt(3, usuarioIdExcluir);
                } else {
                    stmt.setInt(2, usuarioIdExcluir);
                }
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt(1) > 0;
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public boolean insertar(Usuario usuario) {
        if (existeCorreoOTelefono(usuario.getCorreo(), usuario.getTelefono())) {
            System.out.println("Error: El correo o telefono ya esta registrado.");
            return false;
        }

        String sql = "INSERT INTO Usuarios (Nombre, Correo, Telefono, ContrasenaHash, RolID, FechaCreacion) VALUES (?, ?, ?, ?, ?, NOW())";
        int rolID = (usuario.getRol() != null && usuario.getRol().getRolID() > 0)
                ? usuario.getRol().getRolID()
                : 3;

        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return false;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, usuario.getNombre());
                stmt.setString(2, usuario.getCorreo());
                stmt.setString(3, usuario.getTelefono());
                stmt.setString(4, usuario.getContrasenaHash());
                stmt.setInt(5, rolID);

                return stmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean actualizar(Usuario usuario) {
        if (existeCorreoOTelefonoEnOtroUsuario(usuario.getCorreo(), usuario.getTelefono(), usuario.getIdUsuario())) {
            System.out.println("Error: El correo o telefono ya pertenece a otro usuario.");
            return false;
        }

        boolean actualizarContrasena = usuario.getContrasenaHash() != null
                && !usuario.getContrasenaHash().trim().isEmpty();

        int rolID;
        if (usuario.getRol() != null && usuario.getRol().getRolID() > 0) {
            rolID = usuario.getRol().getRolID();
        } else {
            Usuario actual = obtenerPorID(usuario.getIdUsuario());
            rolID = (actual != null && actual.getRol() != null) ? actual.getRol().getRolID() : 3;
        }

        String sql = actualizarContrasena
                ? "UPDATE Usuarios SET Nombre = ?, Correo = ?, Telefono = ?, ContrasenaHash = ?, RolID = ? WHERE UsuarioID = ?"
                : "UPDATE Usuarios SET Nombre = ?, Correo = ?, Telefono = ?, RolID = ? WHERE UsuarioID = ?";

        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return false;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, usuario.getNombre());
                stmt.setString(2, usuario.getCorreo());
                stmt.setString(3, usuario.getTelefono());
                if (actualizarContrasena) {
                    stmt.setString(4, usuario.getContrasenaHash().trim());
                    stmt.setInt(5, rolID);
                    stmt.setInt(6, usuario.getIdUsuario());
                } else {
                    stmt.setInt(4, rolID);
                    stmt.setInt(5, usuario.getIdUsuario());
                }
                return stmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean eliminar(int id) {
        String sql = "DELETE FROM Usuarios WHERE UsuarioID = ?";
        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return false;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, id);
                return stmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Busca un usuario por correo o telefono incluyendo su hash almacenado para verificar login.
     */
    public Usuario obtenerPorIdentificador(String identificador) {
        if (identificador == null || identificador.trim().isEmpty()) {
            return null;
        }
        String sql = "SELECT * FROM Usuarios WHERE LOWER(Correo) = LOWER(?) OR Telefono = ?";
        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return null;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                String valor = identificador.trim();
                stmt.setString(1, valor);
                stmt.setString(2, valor);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return mapearUsuario(rs, new RolDAO(), true);
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * Actualiza unicamente el hash de contrasena de un usuario existente.
     */
    public boolean actualizarContrasenaHash(int usuarioID, String nuevoHash) {
        if (usuarioID <= 0 || nuevoHash == null || nuevoHash.isEmpty()) {
            return false;
        }
        String sql = "UPDATE Usuarios SET ContrasenaHash = ? WHERE UsuarioID = ?";
        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return false;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, nuevoHash);
                stmt.setInt(2, usuarioID);
                return stmt.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Obtiene usuarios con contrasenas heredadas pendientes de migracion a PBKDF2.
     */
    public Map<Integer, String> obtenerContrasenasPendientesMigracion() {
        Map<Integer, String> pendientes = new HashMap<>();
        String sql = "SELECT UsuarioID, ContrasenaHash FROM Usuarios "
                + "WHERE ContrasenaHash NOT LIKE 'pbkdf2$%' AND ContrasenaHash NOT LIKE 'sha256$%'";
        try (Connection conn = ConexionBD.obtenerConexion()) {
            if (conn == null) {
                return pendientes;
            }
            try (PreparedStatement stmt = conn.prepareStatement(sql);
                 ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    pendientes.put(rs.getInt("UsuarioID"), rs.getString("ContrasenaHash"));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return pendientes;
    }
}
