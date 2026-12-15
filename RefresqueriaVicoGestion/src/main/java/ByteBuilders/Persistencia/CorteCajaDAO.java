package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.CorteCaja;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class CorteCajaDAO {

    private static final String MONEDA_MXN = "MXN";
    private static final String MONEDA_USD = "USD";
    private static final String METODO_PAGO_EFECTIVO = "Efectivo";
    private static final String ESTADO_COMPLETADA = "Completada";

    /*
     * El turno actual abarca las ventas desde el último corte registrado
     * (>= FechaCorte anterior). Si todavía no existe ningún corte, el turno
     * inicia al comienzo del día. Solo se suman ventas completadas y pagadas en
     * efectivo, que son las que deben estar físicamente en caja; MontoTotal ya
     * está en la moneda de la venta.
     *
     * Rango de cada corte: [FechaCorte anterior, FechaCorte nueva). Así una venta
     * cae exactamente en un corte, aunque tenga el mismo segundo que el corte.
     */
    private static final String SQL_RESUMEN_TURNO =
            "SELECT "
            + "COALESCE(SUM(CASE WHEN Moneda = ? THEN MontoTotal END), 0) AS TotalVentasMXN, "
            + "COALESCE(SUM(CASE WHEN Moneda = ? THEN MontoTotal END), 0) AS TotalVentasUSD, "
            + "COUNT(*) AS TotalTransacciones "
            + "FROM Ventas "
            + "WHERE MetodoPago = ? AND Estado = ? AND Moneda IN (?, ?) "
            + "AND FechaCreacion >= COALESCE((SELECT MAX(FechaCorte) FROM CortesCaja), CURDATE())";

    /** Límite superior exclusivo: la hora fija del corte que se está registrando. */
    private static final String SQL_RESUMEN_HASTA_CORTE = SQL_RESUMEN_TURNO + " AND FechaCreacion < ?";

    /*
     * Mientras se calcula y se guarda el corte, nadie puede insertar ventas ni
     * otro corte: una venta nueva espera a que termine el corte y cae en el
     * siguiente. LOCK TABLES espera también a que terminen las ventas que ya
     * estaban en una transacción abierta.
     */
    private static final String SQL_BLOQUEAR = "LOCK TABLES Ventas READ, CortesCaja WRITE";
    private static final String SQL_DESBLOQUEAR = "UNLOCK TABLES";
    private static final String SQL_HORA_CORTE = "SELECT NOW()";

    private static final String SQL_INSERTAR =
            "INSERT INTO CortesCaja (FechaCorte, IDUsuario, TotalVentasMXN, TotalVentasUSD, "
            + "EfectivoContadoMXN, EfectivoContadoUSD, DiferenciaMXN, DiferenciaUSD, "
            + "TotalTransacciones, Observaciones) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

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
        try (Connection conn = abrirConexion()) {
            CorteCaja resumen = new CorteCaja();
            llenarResumen(conn, resumen, null);
            return resumen;
        }
    }

    /**
     * Calcula el resumen del turno y registra el corte como una sola operación
     * atómica: una conexión, una transacción y las tablas Ventas y CortesCaja
     * bloqueadas. Primero se fija la hora del corte, después se suman las ventas
     * con FechaCreacion &gt;= corte anterior y &lt; hora del corte, y el corte se
     * guarda con esa misma hora. Nunca modifica ni borra cortes anteriores.
     *
     * @param corte           trae IDUsuario, efectivo contado y observaciones;
     *                        aquí se le asignan los totales, el ID y la fecha.
     * @param completarArqueo recibe el corte con los totales ya calculados para
     *                        aplicar las reglas de negocio (rol, diferencias)
     *                        antes de insertarlo; si lanza una excepción no se
     *                        guarda nada.
     * @return true si el registro se insertó.
     * @throws IllegalArgumentException si el corte es nulo.
     * @throws SQLException si no hay conexión o falla la operación.
     */
    public boolean registrarCorteDelTurno(CorteCaja corte, Consumer<CorteCaja> completarArqueo)
            throws SQLException {
        if (corte == null) {
            throw new IllegalArgumentException("El corte de caja a registrar no puede ser nulo.");
        }

        try (Connection conn = abrirConexion()) {
            conn.setAutoCommit(false);
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(SQL_BLOQUEAR);
            }
            try {
                Timestamp horaCorte = obtenerHoraCorte(conn);
                llenarResumen(conn, corte, horaCorte);
                completarArqueo.accept(corte);

                if (!insertarCorte(conn, corte, horaCorte)) {
                    conn.rollback();
                    return false;
                }
                conn.commit();
                corte.setFechaCorte(horaCorte);
                return true;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute(SQL_DESBLOQUEAR);
                }
                conn.setAutoCommit(true);
            }
        }
    }

    /** Hora del servidor de BD, ya con las tablas bloqueadas. */
    private Timestamp obtenerHoraCorte(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(SQL_HORA_CORTE);
             ResultSet rs = stmt.executeQuery()) {
            if (!rs.next()) {
                throw new SQLException("No se pudo obtener la hora del corte.");
            }
            return rs.getTimestamp(1);
        }
    }

    /**
     * Copia al corte los totales del turno.
     *
     * @param hasta límite superior exclusivo; null para incluir hasta este momento.
     */
    private void llenarResumen(Connection conn, CorteCaja corte, Timestamp hasta) throws SQLException {
        String sql = hasta == null ? SQL_RESUMEN_TURNO : SQL_RESUMEN_HASTA_CORTE;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, MONEDA_MXN);
            stmt.setString(2, MONEDA_USD);
            stmt.setString(3, METODO_PAGO_EFECTIVO);
            stmt.setString(4, ESTADO_COMPLETADA);
            stmt.setString(5, MONEDA_MXN);
            stmt.setString(6, MONEDA_USD);
            if (hasta != null) {
                stmt.setTimestamp(7, hasta);
            }

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    corte.setTotalVentasMXN(rs.getBigDecimal("TotalVentasMXN"));
                    corte.setTotalVentasUSD(rs.getBigDecimal("TotalVentasUSD"));
                    corte.setTotalTransacciones(rs.getInt("TotalTransacciones"));
                }
            }
        }
    }

    private boolean insertarCorte(Connection conn, CorteCaja corte, Timestamp horaCorte) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(SQL_INSERTAR, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setTimestamp(1, horaCorte);
            stmt.setInt(2, corte.getIdUsuario());
            stmt.setBigDecimal(3, corte.getTotalVentasMXN());
            stmt.setBigDecimal(4, corte.getTotalVentasUSD());
            stmt.setBigDecimal(5, corte.getEfectivoContadoMXN());
            stmt.setBigDecimal(6, corte.getEfectivoContadoUSD());
            stmt.setBigDecimal(7, corte.getDiferenciaMXN());
            stmt.setBigDecimal(8, corte.getDiferenciaUSD());
            stmt.setInt(9, corte.getTotalTransacciones());
            stmt.setString(10, corte.getObservaciones());

            if (stmt.executeUpdate() == 0) {
                return false;
            }
            try (ResultSet llaves = stmt.getGeneratedKeys()) {
                if (llaves.next()) {
                    corte.setCorteID(llaves.getInt(1));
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
