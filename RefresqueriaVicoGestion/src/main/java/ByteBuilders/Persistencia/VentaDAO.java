package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.*;
import java.sql.*;
import java.util.*;

public class VentaDAO {

    public boolean registrarVenta(Venta venta) {
        String sqlVenta = "INSERT INTO Ventas (IDCliente, IDEmpleado, TipoVenta, Estado, MontoTotal, MontoEntregado, Cambio, Moneda, TipoCambio, MetodoPago) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String sqlDetalle = "INSERT INTO DetallesVenta (VentaID, ProductoID, Cantidad, PrecioVenta) VALUES (?, ?, ?, ?)";
        String sqlActualizarStock = "UPDATE Productos SET Inventario = Inventario - ? WHERE ProductoID = ? AND Inventario >= ?";

        Connection conn = null;
        PreparedStatement stmtVenta = null;
        PreparedStatement stmtDetalle = null;
        PreparedStatement stmtStock = null;

        try {
            conn = ConexionBD.obtenerConexion();
            if (conn == null) {
                return false;
            }
            conn.setAutoCommit(false);

            stmtVenta = conn.prepareStatement(sqlVenta, Statement.RETURN_GENERATED_KEYS);
            stmtVenta.setObject(1, venta.getCliente() != null ? venta.getCliente().getUsuarioID() : null);
            stmtVenta.setObject(2, venta.getEmpleado() != null ? venta.getEmpleado().getUsuarioID() : null);
            stmtVenta.setString(3, valorPorDefecto(venta.getTipoVenta(), "PuntoDeVenta"));
            stmtVenta.setString(4, valorPorDefecto(venta.getEstado(), "Completada"));
            stmtVenta.setDouble(5, venta.getMontoTotal());
            stmtVenta.setDouble(6, venta.getMontoEntregado());
            stmtVenta.setDouble(7, venta.getCambio());
            stmtVenta.setString(8, valorPorDefecto(venta.getMoneda(), "MXN"));
            stmtVenta.setDouble(9, venta.getTipoCambio() > 0 ? venta.getTipoCambio() : 1.0);
            stmtVenta.setString(10, valorPorDefecto(venta.getMetodoPago(), "Efectivo"));
            stmtVenta.executeUpdate();

            int ventaID = 0;
            try (ResultSet generatedKeys = stmtVenta.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    ventaID = generatedKeys.getInt(1);
                    venta.setVentaID(ventaID);
                }
            }
            if (ventaID <= 0) {
                conn.rollback();
                return false;
            }

            stmtDetalle = conn.prepareStatement(sqlDetalle);
            stmtStock = conn.prepareStatement(sqlActualizarStock);

            for (DetalleVenta d : venta.getDetalles()) {
                stmtDetalle.setInt(1, ventaID);
                stmtDetalle.setInt(2, d.getProducto().getProductoID());
                stmtDetalle.setInt(3, d.getCantidad());
                stmtDetalle.setDouble(4, d.getPrecioVenta());
                stmtDetalle.executeUpdate();

                stmtStock.setInt(1, d.getCantidad());
                stmtStock.setInt(2, d.getProducto().getProductoID());
                stmtStock.setInt(3, d.getCantidad());

                if (stmtStock.executeUpdate() == 0) {
                    conn.rollback();
                    System.out.println("Stock insuficiente para el producto ID: " + d.getProducto().getProductoID());
                    return false;
                }
            }

            conn.commit();
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            return false;
        } finally {
            try {
                if (conn != null) conn.setAutoCommit(true);
                if (stmtVenta != null) stmtVenta.close();
                if (stmtDetalle != null) stmtDetalle.close();
                if (stmtStock != null) stmtStock.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public List<Venta> obtenerTodas() {
        List<Venta> lista = new ArrayList<>();
        String sql = "SELECT * FROM Ventas ORDER BY FechaCreacion DESC";

        try (Connection conn = conexionRequerida();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            UsuarioDAO usuarioDAO = new UsuarioDAO();
            DetalleVentaDAO detalleDAO = new DetalleVentaDAO();
            while (rs.next()) {
                lista.add(mapearVenta(rs, usuarioDAO, detalleDAO));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            throw new IllegalStateException("Error al consultar ventas en la base de datos", e);
        }
        return lista;
    }

    /**
     * Abre una conexion o falla con un mensaje claro (sin detalles internos) si MySQL no responde.
     */
    private Connection conexionRequerida() {
        Connection conn = ConexionBD.obtenerConexion();
        if (conn == null) {
            throw new IllegalStateException("No hay conexion con la base de datos");
        }
        return conn;
    }

    public Venta obtenerPorID(int id) {
        String sql = "SELECT * FROM Ventas WHERE VentaID = ?";
        try (Connection conn = conexionRequerida();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapearVenta(rs, new UsuarioDAO(), new DetalleVentaDAO());
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            throw new IllegalStateException("Error al consultar la venta en la base de datos", e);
        }
        return null;
    }

    private Venta mapearVenta(ResultSet rs, UsuarioDAO usuarioDAO, DetalleVentaDAO detalleDAO) throws SQLException {
        int clienteId = rs.getInt("IDCliente");
        Usuario cliente = rs.wasNull() ? null : usuarioDAO.obtenerPorID(clienteId);

        int empleadoId = rs.getInt("IDEmpleado");
        Usuario empleado = rs.wasNull() ? null : usuarioDAO.obtenerPorID(empleadoId);

        Venta venta = new Venta(
                rs.getInt("VentaID"),
                cliente,
                empleado,
                rs.getString("TipoVenta"),
                rs.getString("Estado"),
                rs.getDouble("MontoTotal"),
                rs.getTimestamp("FechaCreacion")
        );
        venta.setMontoEntregado(rs.getDouble("MontoEntregado"));
        venta.setCambio(rs.getDouble("Cambio"));
        venta.setMoneda(rs.getString("Moneda"));
        venta.setTipoCambio(rs.getDouble("TipoCambio"));
        venta.setMetodoPago(rs.getString("MetodoPago"));
        venta.setDetalles(detalleDAO.obtenerPorVenta(venta.getVentaID()));
        return venta;
    }

    private String valorPorDefecto(String valor, String porDefecto) {
        return (valor == null || valor.trim().isEmpty()) ? porDefecto : valor.trim();
    }
}

