package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.Notificacion;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static ByteBuilders.Persistencia.ConexionBD.obtenerConexion;


public class NotificacionDAO {
    public int generarAlertasStockBajo(int umbral) throws SQLException {
        String sql = "INSERT INTO Notificaciones (ProductoID, Tipo, Mensaje) " +
                "SELECT p.ProductoID, 'StockBajo', " +
                "CONCAT('El producto ', p.Nombre, ' tiene ', p.Inventario, ' unidades en inventario') " +
                "FROM Productos p " +
                "WHERE p.EstaActivo = TRUE AND p.Inventario <= ? " +
                "AND NOT EXISTS (SELECT 1 FROM Notificaciones n " +
                "WHERE n.ProductoID = p.ProductoID AND n.Tipo = 'StockBajo')";
        try (Connection conn = obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, umbral);
            return stmt.executeUpdate();
        }
    }

    public List<Notificacion> obtenerNoLeidas() throws SQLException{
        String sql = "SELECT n.NotificacionID, n.ProductoID, p.Nombre, p.Inventario, " +
                "n.Tipo, n.Mensaje, n.Leida, n.FechaCreacion " +
                "FROM Notificaciones n " +
                "JOIN Productos p ON p.ProductoID = n.ProductoID " +
                "WHERE n.Leida = FALSE " +
                "ORDER BY n.FechaCreacion DESC, n.NotificacionID DESC";

        List<Notificacion> notificaciones = new ArrayList<>();
        try (Connection conn = obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql);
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
        return notificaciones;
    }


    public boolean marcarLeida(int notificacionID) throws SQLException {
        String sql = "UPDATE Notificaciones SET Leida = TRUE WHERE NotificacionID = ?";

        try (Connection conn = obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, notificacionID);
            return stmt.executeUpdate() > 0;
        }
    }


    private Connection obtenerConexion() throws SQLException {
        Connection conn = obtenerConexion();
        if (conn == null) {
            throw new SQLException("No se pudo establecer conexion con la base de datos");
        }
        return conn;
    }



}
