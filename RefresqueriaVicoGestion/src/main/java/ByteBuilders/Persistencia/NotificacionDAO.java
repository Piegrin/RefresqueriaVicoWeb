package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.Notificacion;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;


public class NotificacionDAO {
    public List<Notificacion> obtenerBajoStock() throws SQLException {
        String insertarAlertas = "INSERT INTO Notificaciones (ProductoID, Tipo, Mensaje) " +
                "SELECT p.ProductoID, 'StockBajo', " +
                "CONCAT('El producto ', p.Nombre, ' tiene ', p.Inventario, ' unidades en inventario') " +
                "FROM Productos p " +
                "WHERE p.EstaActivo = TRUE AND p.Inventario <= 5 " +
                "AND NOT EXISTS (SELECT 1 FROM Notificaciones n " +
                "WHERE n.ProductoID = p.ProductoID AND n.Tipo = 'StockBajo')";
        String consultarAlertas = "SELECT n.NotificacionID, n.ProductoID, p.Nombre, p.Inventario, " +
                "n.Tipo, n.Mensaje, n.Leida, n.FechaCreacion " +
                "FROM Notificaciones n " +
                "JOIN Productos p ON p.ProductoID = n.ProductoID " +
                "WHERE n.Tipo = 'StockBajo' AND p.EstaActivo = TRUE AND p.Inventario <= 5 " +
                "ORDER BY n.FechaCreacion DESC, n.NotificacionID DESC";

        try (Connection conn = obtenerConexion()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement stmt = conn.prepareStatement(insertarAlertas)) {
                    stmt.executeUpdate();
                }
                List<Notificacion> notificaciones = new ArrayList<>();
                try (PreparedStatement stmt = conn.prepareStatement(consultarAlertas);
                     ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        Notificacion notificacion = new Notificacion();
                        notificacion.setNotificacionID(rs.getInt("NotificacionID"));
                        notificacion.setProductoID(rs.getInt("ProductoID"));
                        notificacion.setNombreProducto(rs.getString("Nombre"));
                        notificacion.setInventario(rs.getInt("Inventario"));
                        notificacion.setTipo(rs.getString("Tipo"));
                        notificacion.setMensaje(rs.getString("Mensaje"));
                        notificacion.setLeida(rs.getBoolean("Leida"));
                        notificacion.setFechaCreacion(rs.getTimestamp("FechaCreacion"));
                        notificaciones.add(notificacion);
                    }
                }
                conn.commit();
                return notificaciones;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public boolean actualizarEstadoLectura(int notificacionID, boolean leida) throws SQLException {
        String sql = "UPDATE Notificaciones SET Leida = ? WHERE NotificacionID = ? AND Tipo = 'StockBajo'";

        try (Connection conn = obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setBoolean(1, leida);
            stmt.setInt(2, notificacionID);
            return stmt.executeUpdate() > 0;
        }
    }

    private Connection obtenerConexion() throws SQLException {
        Connection conn = ConexionBD.obtenerConexion();
        if (conn == null) {
            throw new SQLException("No se pudo establecer conexion con la base de datos");
        }
        return conn;
    }



}
