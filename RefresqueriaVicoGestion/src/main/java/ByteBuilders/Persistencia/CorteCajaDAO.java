package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.CorteCaja;
import ByteBuilders.Entidad.Usuario;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CorteCajaDAO {

    /** Guarda un corte de caja y asigna el ID generado al objeto recibido. */
    public boolean insertar(CorteCaja corte) {
        String sql = "INSERT INTO CortesCaja (FechaCorte, TotalVentas, TotalEfectivo, UsuarioID) VALUES (?, ?, ?, ?)";
        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setDate(1, corte.getFecha());
            stmt.setBigDecimal(2, corte.getTotalVentas());
            stmt.setBigDecimal(3, corte.getTotalEfectivo());
            stmt.setInt(4, corte.getUsuario().getUsuarioID());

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
                int usuarioID = rs.getInt("UsuarioID");
                Usuario usuario = usuarios.computeIfAbsent(usuarioID, usuarioDAO::obtenerPorID);

                cortes.add(new CorteCaja(
                        rs.getInt("CorteID"),
                        rs.getDate("FechaCorte"),
                        rs.getBigDecimal("TotalVentas"),
                        rs.getBigDecimal("TotalEfectivo"),
                        usuario
                ));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return cortes;
    }

    /**
     * Resumen de un día calculado desde Ventas (no guarda nada). Devuelve un CorteCaja sin ID ni usuario,
     * listo para completarse e insertarse.
     * <ul>
     *   <li>TotalVentas: suma de MontoTotal de todas las ventas del día.</li>
     *   <li>TotalEfectivo: efectivo realmente recibido (MontoEntregado - Cambio) en ventas en MXN.</li>
     * </ul>
     * Si fecha es null se usa el día de hoy.
     */
    public CorteCaja obtenerResumenDelDia(Date fecha) {
        Date dia = (fecha != null) ? fecha : new Date(System.currentTimeMillis());
        Timestamp inicio = Timestamp.valueOf(dia.toLocalDate().atStartOfDay());
        Timestamp fin = Timestamp.valueOf(dia.toLocalDate().plusDays(1).atStartOfDay());

        String sql = "SELECT COALESCE(SUM(MontoTotal), 0) AS TotalVentas, " +
                "COALESCE(SUM(CASE WHEN COALESCE(Moneda, 'MXN') = 'MXN' " +
                "THEN COALESCE(MontoEntregado, 0) - COALESCE(Cambio, 0) ELSE 0 END), 0) AS TotalEfectivo " +
                "FROM Ventas WHERE FechaCreacion >= ? AND FechaCreacion < ?";

        CorteCaja resumen = new CorteCaja();
        resumen.setFecha(dia);
        resumen.setTotalVentas(BigDecimal.ZERO);
        resumen.setTotalEfectivo(BigDecimal.ZERO);

        try (Connection conn = ConexionBD.obtenerConexion();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setTimestamp(1, inicio);
            stmt.setTimestamp(2, fin);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    resumen.setTotalVentas(rs.getBigDecimal("TotalVentas"));
                    resumen.setTotalEfectivo(rs.getBigDecimal("TotalEfectivo"));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return resumen;
    }
}
