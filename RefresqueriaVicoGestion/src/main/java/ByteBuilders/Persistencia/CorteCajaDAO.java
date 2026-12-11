package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.CorteCaja;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class CorteCajaDAO {

    private static final String MONEDA_MXN = "MXN";
    private static final String MONEDA_USD = "USD";
    private static final String METODO_PAGO_EFECTIVO = "Efectivo";
    private static final String ESTADO_COMPLETADA = "Completada";

    /*
     * El turno actual abarca las ventas posteriores al último corte registrado.
     * Si todavía no existe ningún corte, el turno inicia al comienzo del día.
     * Solo se suman ventas completadas y pagadas en efectivo, que son las que
     * deben estar físicamente en caja; MontoTotal ya está en la moneda de la venta.
     */
    private static final String SQL_RESUMEN_TURNO =
            "SELECT "
            + "COALESCE(SUM(CASE WHEN Moneda = ? THEN MontoTotal END), 0) AS TotalVentasMXN, "
            + "COALESCE(SUM(CASE WHEN Moneda = ? THEN MontoTotal END), 0) AS TotalVentasUSD, "
            + "COUNT(*) AS TotalTransacciones "
            + "FROM Ventas "
            + "WHERE MetodoPago = ? AND Estado = ? AND Moneda IN (?, ?) "
            + "AND FechaCreacion > COALESCE((SELECT MAX(FechaCorte) FROM CortesCaja), CURDATE())";

    private static final String SQL_INSERTAR =
            "INSERT INTO CortesCaja (IDUsuario, TotalVentasMXN, TotalVentasUSD, "
            + "EfectivoContadoMXN, EfectivoContadoUSD, DiferenciaMXN, DiferenciaUSD, "
            + "TotalTransacciones, Observaciones) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_FECHA_POR_ID =
            "SELECT FechaCorte FROM CortesCaja WHERE CorteID = ?";

    private static final String SQL_OBTENER_TODOS =
            "SELECT c.CorteID, c.FechaCorte, c.IDUsuario, u.Nombre AS NombreUsuario, "
            + "c.TotalVentasMXN, c.TotalVentasUSD, c.EfectivoContadoMXN, c.EfectivoContadoUSD, "
            + "c.DiferenciaMXN, c.DiferenciaUSD, c.TotalTransacciones, c.Observaciones "
            + "FROM CortesCaja c "
            + "LEFT JOIN Usuarios u ON u.UsuarioID = c.IDUsuario "
            + "ORDER BY c.FechaCorte DESC, c.CorteID DESC";

    /**
     * Calcula las ventas del turno actual en MXN y USD.
     *
     * @return un CorteCaja con TotalVentasMXN, TotalVentasUSD y TotalTransacciones;
     *         el resto de los campos queda en sus valores iniciales.
     * @throws SQLException si no hay conexión o falla la consulta.
     */
    public CorteCaja calcularResumenTurnoActual() throws SQLException {
        try (Connection conn = abrirConexion();
             PreparedStatement stmt = conn.prepareStatement(SQL_RESUMEN_TURNO)) {

            stmt.setString(1, MONEDA_MXN);
            stmt.setString(2, MONEDA_USD);
            stmt.setString(3, METODO_PAGO_EFECTIVO);
            stmt.setString(4, ESTADO_COMPLETADA);
            stmt.setString(5, MONEDA_MXN);
            stmt.setString(6, MONEDA_USD);

            CorteCaja resumen = new CorteCaja();
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    resumen.setTotalVentasMXN(rs.getBigDecimal("TotalVentasMXN"));
                    resumen.setTotalVentasUSD(rs.getBigDecimal("TotalVentasUSD"));
                    resumen.setTotalTransacciones(rs.getInt("TotalTransacciones"));
                }
            }
            return resumen;
        }
    }

    /**
     * Inserta un nuevo corte; nunca modifica ni borra cortes anteriores.
     * La fecha la asigna la base de datos (DEFAULT CURRENT_TIMESTAMP) y se
     * copia al objeto junto con el CorteID generado.
     *
     * @return true si el registro se insertó.
     * @throws IllegalArgumentException si el corte es nulo.
     * @throws SQLException si no hay conexión o falla la inserción.
     */
    public boolean registrarCorte(CorteCaja corte) throws SQLException {
        if (corte == null) {
            throw new IllegalArgumentException("El corte de caja a registrar no puede ser nulo.");
        }

        try (Connection conn = abrirConexion();
             PreparedStatement stmt = conn.prepareStatement(SQL_INSERTAR, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, corte.getIdUsuario());
            stmt.setBigDecimal(2, corte.getTotalVentasMXN());
            stmt.setBigDecimal(3, corte.getTotalVentasUSD());
            stmt.setBigDecimal(4, corte.getEfectivoContadoMXN());
            stmt.setBigDecimal(5, corte.getEfectivoContadoUSD());
            stmt.setBigDecimal(6, corte.getDiferenciaMXN());
            stmt.setBigDecimal(7, corte.getDiferenciaUSD());
            stmt.setInt(8, corte.getTotalTransacciones());
            stmt.setString(9, corte.getObservaciones());

            if (stmt.executeUpdate() == 0) {
                return false;
            }

            try (ResultSet llaves = stmt.getGeneratedKeys()) {
                if (llaves.next()) {
                    corte.setCorteID(llaves.getInt(1));
                }
            }

            try (PreparedStatement stmtFecha = conn.prepareStatement(SQL_FECHA_POR_ID)) {
                stmtFecha.setInt(1, corte.getCorteID());
                try (ResultSet rs = stmtFecha.executeQuery()) {
                    if (rs.next()) {
                        corte.setFechaCorte(rs.getTimestamp("FechaCorte"));
                    }
                }
            }
            return true;
        }
    }

    /**
     * Obtiene el historial completo de cortes, del más reciente al más antiguo.
     *
     * @throws SQLException si no hay conexión o falla la consulta.
     */
    public List<CorteCaja> obtenerTodos() throws SQLException {
        List<CorteCaja> lista = new ArrayList<>();

        try (Connection conn = abrirConexion();
             PreparedStatement stmt = conn.prepareStatement(SQL_OBTENER_TODOS);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                lista.add(mapearCorte(rs));
            }
        }
        return lista;
    }

    private CorteCaja mapearCorte(ResultSet rs) throws SQLException {
        CorteCaja corte = new CorteCaja(
                rs.getInt("CorteID"),
                rs.getTimestamp("FechaCorte"),
                rs.getInt("IDUsuario"),
                rs.getBigDecimal("TotalVentasMXN"),
                rs.getBigDecimal("TotalVentasUSD"),
                rs.getBigDecimal("EfectivoContadoMXN"),
                rs.getBigDecimal("EfectivoContadoUSD"),
                rs.getBigDecimal("DiferenciaMXN"),
                rs.getBigDecimal("DiferenciaUSD"),
                rs.getInt("TotalTransacciones"),
                rs.getString("Observaciones")
        );
        corte.setNombreUsuario(rs.getString("NombreUsuario"));
        return corte;
    }

    /** ConexionBD devuelve null si falla; aquí se convierte en un error explícito. */
    private Connection abrirConexion() throws SQLException {
        Connection conn = ConexionBD.obtenerConexion();
        if (conn == null) {
            throw new SQLException("No se pudo establecer conexión con la base de datos.");
        }
        return conn;
    }
}
