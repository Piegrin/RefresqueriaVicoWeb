package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.*;

public class VentaDAO {

    public boolean registrarVenta(Venta venta) {
        String sqlVenta = "INSERT INTO Ventas (IDCliente, IDEmpleado, TipoVenta, Estado, MontoTotal, MontoEntregado, Cambio, Moneda, MetodoPago) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String sqlDetalle = "INSERT INTO DetallesVenta (VentaID, ProductoID, Cantidad, PrecioVenta) VALUES (?, ?, ?, ?)";
        String sqlActualizarStock = "UPDATE Productos SET Inventario = Inventario - ? WHERE ProductoID = ? AND Inventario >= ?";

        Connection conn = null;
        PreparedStatement stmtVenta = null;
        PreparedStatement stmtDetalle = null;
        PreparedStatement stmtStock = null;

        try {
            conn = ConexionBD.obtenerConexion();
            conn.setAutoCommit(false); // inicia transacción

            // 1️⃣ Insertar cabecera de venta
            stmtVenta = conn.prepareStatement(sqlVenta, Statement.RETURN_GENERATED_KEYS);
            stmtVenta.setObject(1, venta.getCliente() != null ? venta.getCliente().getUsuarioID() : null);
            stmtVenta.setObject(2, venta.getEmpleado() != null ? venta.getEmpleado().getUsuarioID() : null);
            stmtVenta.setString(3, venta.getTipoVenta());
            stmtVenta.setString(4, venta.getEstado());
            stmtVenta.setDouble(5, venta.getMontoTotal());
            stmtVenta.setDouble(6, venta.getMontoEntregado());
            stmtVenta.setDouble(7, venta.getCambio());
            stmtVenta.setString(8, venta.getMoneda() == null ? "MXN" : venta.getMoneda());
            stmtVenta.setString(9, venta.getMetodoPago() == null ? Venta.METODO_EFECTIVO : venta.getMetodoPago());
            stmtVenta.executeUpdate();

            // Obtener ID generado
            ResultSet generatedKeys = stmtVenta.getGeneratedKeys();
            int ventaID = 0;
            if (generatedKeys.next()) {
                ventaID = generatedKeys.getInt(1);
                venta.setVentaID(ventaID);
            }

            // 2️⃣ Insertar detalles de la venta
            stmtDetalle = conn.prepareStatement(sqlDetalle);
            stmtStock = conn.prepareStatement(sqlActualizarStock);

            for (DetalleVenta d : venta.getDetalles()) {
                // Insertar detalle
                stmtDetalle.setInt(1, ventaID);
                stmtDetalle.setInt(2, d.getProducto().getProductoID());
                stmtDetalle.setInt(3, d.getCantidad());
                stmtDetalle.setDouble(4, d.getPrecioVenta());
                stmtDetalle.executeUpdate();

                // Actualizar stock del producto
                stmtStock.setInt(1, d.getCantidad());
                stmtStock.setInt(2, d.getProducto().getProductoID());
                stmtStock.setInt(3, d.getCantidad());

                int filas = stmtStock.executeUpdate();
                if (filas == 0) {
                    conn.rollback();
                    System.out.println("❌ No hay suficiente inventario para el producto ID: " + d.getProducto().getProductoID());
                    return false;
                }
            }

            conn.commit();
            System.out.println("✅ Venta registrada exitosamente (ID: " + ventaID + ")");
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

        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            UsuarioDAO usuarioDAO = new UsuarioDAO();
            DetalleVentaDAO detalleDAO = new DetalleVentaDAO();

            while (rs.next()) {
                Usuario cliente = usuarioDAO.obtenerPorID(rs.getInt("IDCliente"));
                Usuario empleado = usuarioDAO.obtenerPorID(rs.getInt("IDEmpleado"));

                Venta v = new Venta(
                        rs.getInt("VentaID"),
                        cliente,
                        empleado,
                        rs.getString("TipoVenta"),
                        rs.getString("Estado"),
                        rs.getDouble("MontoTotal"),
                        rs.getTimestamp("FechaCreacion")
                );
                v.setMontoEntregado(rs.getDouble("MontoEntregado"));
                v.setCambio(rs.getDouble("Cambio"));
                v.setMoneda(rs.getString("Moneda"));
                v.setMetodoPago(rs.getString("MetodoPago"));

                // Agregar detalles
                v.setDetalles(detalleDAO.obtenerPorVenta(v.getVentaID()));
                lista.add(v);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return lista;
    }

    public Venta obtenerPorID(int id) {
        String sql = "SELECT * FROM Ventas WHERE VentaID=?";
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                UsuarioDAO usuarioDAO = new UsuarioDAO();
                Usuario cliente = usuarioDAO.obtenerPorID(rs.getInt("IDCliente"));
                Usuario empleado = usuarioDAO.obtenerPorID(rs.getInt("IDEmpleado"));

                Venta v = new Venta(
                        rs.getInt("VentaID"),
                        cliente,
                        empleado,
                        rs.getString("TipoVenta"),
                        rs.getString("Estado"),
                        rs.getDouble("MontoTotal"),
                        rs.getTimestamp("FechaCreacion")
                );
                v.setMontoEntregado(rs.getDouble("MontoEntregado"));
                v.setCambio(rs.getDouble("Cambio"));
                v.setMoneda(rs.getString("Moneda"));
                v.setMetodoPago(rs.getString("MetodoPago"));

                v.setDetalles(new DetalleVentaDAO().obtenerPorVenta(id));
                return v;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    // ===================== Pedido en linea (PBI-PED-US1) =====================

    private static final String SQL_INSERTAR_PEDIDO =
            "INSERT INTO Ventas (IDCliente, IDEmpleado, TipoVenta, Estado, MontoTotal, MontoEntregado, Cambio, Moneda, MetodoPago) "
            + "VALUES (?, NULL, ?, ?, ?, ?, 0.00, 'MXN', ?)";
    private static final String SQL_INSERTAR_DETALLE =
            "INSERT INTO DetallesVenta (VentaID, ProductoID, Cantidad, PrecioVenta) VALUES (?, ?, ?, ?)";
    private static final String SQL_DESCONTAR_STOCK =
            "UPDATE Productos SET Inventario = Inventario - ? WHERE ProductoID = ? AND Inventario >= ?";

    /**
     * Revisa, sin bloquear, si hay piezas para todos los productos del pedido.
     * Se usa antes de cobrar para avisar al cliente que falta.
     *
     * @return lista vacia si hay stock de todo; si no, cada producto faltante con sus piezas disponibles
     */
    public List<FaltanteStock> validarStock(List<DetalleVenta> detalles) throws SQLException {
        Map<Integer, Integer> cantidades = agruparCantidades(detalles);
        try (Connection conn = ConexionBD.obtenerConexion()) {
            return buscarFaltantes(cantidades, leerProductos(conn, cantidades.keySet(), false));
        }
    }

    /**
     * Registra un pedido en linea pagado con tarjeta y descuenta el inventario,
     * todo en una sola transaccion. Si algo falla no se guarda nada.
     *
     * Bloquea las filas de los productos (SELECT ... FOR UPDATE) y vuelve a validar el stock,
     * asi dos pedidos simultaneos no pueden vender la misma pieza.
     * El precio de cada detalle se toma de Productos y el MontoTotal se calcula aqui.
     *
     * @throws StockInsuficienteException si algun producto no tiene piezas suficientes (no se guarda nada)
     */
    public void registrarPedido(Venta pedido) throws StockInsuficienteException, SQLException {
        if (pedido == null) {
            throw new IllegalArgumentException("El pedido es obligatorio.");
        }
        Map<Integer, Integer> cantidades = agruparCantidades(pedido.getDetalles());

        try (Connection conn = ConexionBD.obtenerConexion()) {
            conn.setAutoCommit(false);
            try {
                Map<Integer, Producto> productos = leerProductos(conn, cantidades.keySet(), true);
                List<FaltanteStock> faltantes = buscarFaltantes(cantidades, productos);
                if (!faltantes.isEmpty()) {
                    conn.rollback();
                    throw new StockInsuficienteException(faltantes);
                }

                List<DetalleVenta> detalles = new ArrayList<>();
                BigDecimal total = BigDecimal.ZERO;
                for (Map.Entry<Integer, Integer> e : cantidades.entrySet()) {
                    Producto p = productos.get(e.getKey());
                    DetalleVenta d = new DetalleVenta(0, pedido, p, e.getValue(), p.getPrecio());
                    detalles.add(d);
                    total = total.add(BigDecimal.valueOf(p.getPrecio()).multiply(BigDecimal.valueOf(e.getValue())));
                }
                double montoTotal = total.setScale(2, RoundingMode.HALF_UP).doubleValue();

                int ventaID;
                try (PreparedStatement ps = conn.prepareStatement(SQL_INSERTAR_PEDIDO, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setObject(1, pedido.getCliente() != null ? pedido.getCliente().getUsuarioID() : null);
                    ps.setString(2, Venta.TIPO_EN_LINEA);
                    ps.setString(3, Venta.ESTADO_RECIBIDO);
                    ps.setDouble(4, montoTotal);
                    ps.setDouble(5, montoTotal);
                    ps.setString(6, Venta.METODO_TARJETA);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (!rs.next()) {
                            throw new SQLException("No se obtuvo el ID del pedido.");
                        }
                        ventaID = rs.getInt(1);
                    }
                }

                try (PreparedStatement psDetalle = conn.prepareStatement(SQL_INSERTAR_DETALLE);
                     PreparedStatement psStock = conn.prepareStatement(SQL_DESCONTAR_STOCK)) {
                    for (DetalleVenta d : detalles) {
                        int productoID = d.getProducto().getProductoID();
                        psDetalle.setInt(1, ventaID);
                        psDetalle.setInt(2, productoID);
                        psDetalle.setInt(3, d.getCantidad());
                        psDetalle.setDouble(4, d.getPrecioVenta());
                        psDetalle.executeUpdate();

                        psStock.setInt(1, d.getCantidad());
                        psStock.setInt(2, productoID);
                        psStock.setInt(3, d.getCantidad());
                        if (psStock.executeUpdate() != 1) {
                            // No deberia pasar con las filas bloqueadas; por si acaso, no se guarda nada.
                            throw new SQLException("No se pudo descontar el inventario del producto " + productoID);
                        }
                    }
                }

                conn.commit();

                pedido.setVentaID(ventaID);
                pedido.setTipoVenta(Venta.TIPO_EN_LINEA);
                pedido.setMetodoPago(Venta.METODO_TARJETA);
                pedido.setEstado(Venta.ESTADO_RECIBIDO);
                pedido.setMoneda("MXN");
                pedido.setMontoTotal(montoTotal);
                pedido.setMontoEntregado(montoTotal);
                pedido.setCambio(0);
                pedido.setDetalles(detalles);
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    /** Junta las cantidades por producto (si viene dos veces, se suman), ordenado por ProductoID. */
    private Map<Integer, Integer> agruparCantidades(List<DetalleVenta> detalles) {
        if (detalles == null || detalles.isEmpty()) {
            throw new IllegalArgumentException("El pedido debe tener al menos un producto.");
        }
        Map<Integer, Integer> cantidades = new TreeMap<>();
        for (DetalleVenta d : detalles) {
            if (d == null || d.getProducto() == null) {
                throw new IllegalArgumentException("Cada detalle debe indicar el producto.");
            }
            if (d.getCantidad() <= 0) {
                throw new IllegalArgumentException("La cantidad debe ser mayor a cero.");
            }
            cantidades.merge(d.getProducto().getProductoID(), d.getCantidad(), Integer::sum);
        }
        return cantidades;
    }

    /** Lee los productos indicados. Con bloquear=true usa FOR UPDATE (dentro de una transaccion). */
    private Map<Integer, Producto> leerProductos(Connection conn, Set<Integer> ids, boolean bloquear) throws SQLException {
        String marcas = String.join(",", Collections.nCopies(ids.size(), "?"));
        String sql = "SELECT ProductoID, Nombre, Precio, Inventario, EstaActivo FROM Productos "
                + "WHERE ProductoID IN (" + marcas + ") ORDER BY ProductoID" + (bloquear ? " FOR UPDATE" : "");
        Map<Integer, Producto> productos = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int i = 1;
            for (Integer id : ids) {
                ps.setInt(i++, id);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Producto p = new Producto();
                    p.setProductoID(rs.getInt("ProductoID"));
                    p.setNombre(rs.getString("Nombre"));
                    p.setPrecio(rs.getDouble("Precio"));
                    p.setInventario(rs.getInt("Inventario"));
                    p.setEstaActivo(rs.getBoolean("EstaActivo"));
                    productos.put(p.getProductoID(), p);
                }
            }
        }
        return productos;
    }

    /** Un producto inexistente o inactivo cuenta con 0 piezas disponibles. */
    private List<FaltanteStock> buscarFaltantes(Map<Integer, Integer> cantidades, Map<Integer, Producto> productos) {
        List<FaltanteStock> faltantes = new ArrayList<>();
        for (Map.Entry<Integer, Integer> e : cantidades.entrySet()) {
            Producto p = productos.get(e.getKey());
            int disponibles = (p == null || !p.isEstaActivo()) ? 0 : p.getInventario();
            if (disponibles < e.getValue()) {
                faltantes.add(new FaltanteStock(e.getKey(), p != null ? p.getNombre() : null, e.getValue(), disponibles));
            }
        }
        return faltantes;
    }
}
