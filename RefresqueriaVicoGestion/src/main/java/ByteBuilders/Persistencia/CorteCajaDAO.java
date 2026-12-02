package ByteBuilders.Persistencia;

import ByteBuilders.DTO.ResumenCorteDTO;
import ByteBuilders.Entidad.CorteCaja;
import ByteBuilders.Entidad.Usuario;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CorteCajaDAO {

    /** Guarda un corte de caja y asigna el ID generado al objeto recibido. */
    public boolean insertar(CorteCaja corte) {
        String sql = "INSERT INTO CortesCaja (FechaCorte, IDUsuario, TotalVentasMXN, TotalVentasUSD, " +
                "EfectivoContadoMXN, EfectivoContadoUSD, DiferenciaMXN, DiferenciaUSD, " +
                "TotalTransacciones, Observaciones) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setTimestamp(1, corte.getFecha());
            stmt.setInt(2, corte.getUsuario().getUsuarioID());
            stmt.setBigDecimal(3, corte.getTotalVentasMXN());
            stmt.setBigDecimal(4, corte.getTotalVentasUSD());
            stmt.setBigDecimal(5, corte.getEfectivoContadoMXN());
            stmt.setBigDecimal(6, corte.getEfectivoContadoUSD());
            stmt.setBigDecimal(7, corte.getDiferenciaMXN());
            stmt.setBigDecimal(8, corte.getDiferenciaUSD());
            stmt.setInt(9, corte.getTotalTransacciones());
            stmt.setString(10, corte.getObservaciones());

            if (stmt.executeUpdate() > 0) {
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        corte.setCorteID(keys.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /** Todos los cortes, del más reciente al más antiguo. */
    public List<CorteCaja> obtenerTodos() {
        List<CorteCaja> cortes = new ArrayList<>();
        String sql = "SELECT * FROM CortesCaja ORDER BY FechaCorte DESC, CorteID DESC";

        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            UsuarioDAO usuarioDAO = new UsuarioDAO();
            Map<Integer, Usuario> usuarios = new HashMap<>(); // evita consultar el mismo usuario varias veces

            while (rs.next()) {
                int usuarioID = rs.getInt("IDUsuario");
                Usuario usuario = usuarios.computeIfAbsent(usuarioID, usuarioDAO::obtenerPorID);

                cortes.add(new CorteCaja(
                        rs.getInt("CorteID"),
                        rs.getTimestamp("FechaCorte"),
                        usuario,
                        rs.getBigDecimal("TotalVentasMXN"),
                        rs.getBigDecimal("TotalVentasUSD"),
                        rs.getBigDecimal("EfectivoContadoMXN"),
                        rs.getBigDecimal("EfectivoContadoUSD"),
                        rs.getBigDecimal("DiferenciaMXN"),
                        rs.getBigDecimal("DiferenciaUSD"),
                        rs.getInt("TotalTransacciones"),
                        rs.getString("Observaciones")
                ));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return cortes;
    }

    /**
     * Resumen de un día calculado desde Ventas (no guarda nada). Si fecha es null se usa hoy.
     * <ul>
     *   <li>TotalVentasMXN: suma de MontoTotal de las ventas en MXN.</li>
     *   <li>TotalVentasUSD: dólares recibidos (MontoEntregado - Cambio) en ventas en USD.</li>
     *   <li>EfectivoEsperadoMXN/USD: lo recibido (MontoEntregado - Cambio) en ventas con MetodoPago = 'Efectivo'.</li>
     *   <li>TotalTransacciones: número de ventas del día.</li>
     * </ul>
     */
    public ResumenCorteDTO obtenerResumenDelDia(Date fecha) {
        Date dia = (fecha != null) ? fecha : new Date(System.currentTimeMillis());
        Timestamp inicio = Timestamp.valueOf(dia.toLocalDate().atStartOfDay());
        Timestamp fin = Timestamp.valueOf(dia.toLocalDate().plusDays(1).atStartOfDay());

        String sql = "SELECT COUNT(*) AS Transacciones, " +
                "COALESCE(SUM(CASE WHEN Moneda = 'MXN' THEN MontoTotal ELSE 0 END), 0) AS TotalVentasMXN, " +
                "COALESCE(SUM(CASE WHEN Moneda = 'USD' THEN MontoEntregado - Cambio ELSE 0 END), 0) AS TotalVentasUSD, " +
                "COALESCE(SUM(CASE WHEN Moneda = 'MXN' AND MetodoPago = 'Efectivo' " +
                "THEN MontoEntregado - Cambio ELSE 0 END), 0) AS EfectivoEsperadoMXN, " +
                "COALESCE(SUM(CASE WHEN Moneda = 'USD' AND MetodoPago = 'Efectivo' " +
                "THEN MontoEntregado - Cambio ELSE 0 END), 0) AS EfectivoEsperadoUSD " +
                "FROM Ventas WHERE FechaCreacion >= ? AND FechaCreacion < ?";

        ResumenCorteDTO resumen = new ResumenCorteDTO();
        resumen.setFecha(dia);

        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setTimestamp(1, inicio);
            stmt.setTimestamp(2, fin);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    resumen.setTotalTransacciones(rs.getInt("Transacciones"));
                    resumen.setTotalVentasMXN(rs.getBigDecimal("TotalVentasMXN"));
                    resumen.setTotalVentasUSD(rs.getBigDecimal("TotalVentasUSD"));
                    resumen.setEfectivoEsperadoMXN(rs.getBigDecimal("EfectivoEsperadoMXN"));
                    resumen.setEfectivoEsperadoUSD(rs.getBigDecimal("EfectivoEsperadoUSD"));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return resumen;
    }
}
