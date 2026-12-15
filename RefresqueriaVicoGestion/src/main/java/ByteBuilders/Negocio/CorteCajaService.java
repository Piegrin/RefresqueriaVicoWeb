package ByteBuilders.Negocio;

import ByteBuilders.Entidad.CorteCaja;
import ByteBuilders.Entidad.Usuario;
import ByteBuilders.Persistencia.CorteCajaDAO;
import ByteBuilders.Persistencia.UsuarioDAO;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

/**
 * Reglas de negocio del corte de caja.
 * Los totales de ventas y las diferencias se calculan siempre en el servidor;
 * del cliente solo se aceptan el usuario, el efectivo contado y las observaciones.
 */
public class CorteCajaService {

    public static final int MAX_OBSERVACIONES = 255;
    private static final String ROL_ADMINISTRADOR = "Administrador";
    /** Máximo que admite una columna DECIMAL(10,2). */
    private static final BigDecimal MONTO_MAXIMO = new BigDecimal("99999999.99");
    private static final int DECIMALES = 2;

    private final CorteCajaDAO corteCajaDAO = new CorteCajaDAO();
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    public CorteCaja obtenerResumenTurnoActual() throws SQLException {
        return corteCajaDAO.calcularResumenTurnoActual();
    }

    public List<CorteCaja> obtenerHistorial() throws SQLException {
        return corteCajaDAO.obtenerTodos();
    }

    /**
     * Devuelve el mensaje de error de validación, o null si los datos son válidos.
     */
    public String validarArqueo(BigDecimal efectivoMXN, BigDecimal efectivoUSD, String observaciones) {
        String error = validarMonto(efectivoMXN, "pesos (MXN)");
        if (error == null) {
            error = validarMonto(efectivoUSD, "dólares (USD)");
        }
        if (error == null && observaciones != null && observaciones.trim().length() > MAX_OBSERVACIONES) {
            error = "Las observaciones no pueden exceder " + MAX_OBSERVACIONES + " caracteres.";
        }
        return error;
    }

    /**
     * Recalcula el resumen del turno, obtiene las diferencias (contado - ventas)
     * y registra el corte a nombre del usuario indicado.
     *
     * @return el corte guardado con su ID y fecha.
     * @throws IllegalArgumentException si los datos no pasan la validación.
     * @throws SecurityException si el usuario no existe o no es Administrador.
     * @throws SQLException si falla la conexión o el registro.
     */
    public CorteCaja realizarCorte(int idUsuario, BigDecimal efectivoMXN, BigDecimal efectivoUSD,
                                   String observaciones) throws SQLException {
        String error = validarArqueo(efectivoMXN, efectivoUSD, observaciones);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }

        CorteCaja corte = new CorteCaja();
        corte.setIdUsuario(idUsuario);
        corte.setEfectivoContadoMXN(efectivoMXN);
        corte.setEfectivoContadoUSD(efectivoUSD);
        corte.setObservaciones(normalizarObservaciones(observaciones));

        // El DAO calcula los totales y guarda el corte en una sola transacción con
        // las tablas bloqueadas, para que ninguna venta quede fuera de ambos cortes.
        // El rol se valida ya con la conexión abierta: si no hay conexión lanza
        // SQLException, y así un fallo de conexión no se reporta como "no autorizado".
        boolean registrado = corteCajaDAO.registrarCorteDelTurno(corte, c -> {
            if (!esAdministrador(idUsuario)) {
                throw new SecurityException("Solo el Administrador puede registrar cortes de caja.");
            }
            c.setDiferenciaMXN(efectivoMXN.subtract(c.getTotalVentasMXN()));
            c.setDiferenciaUSD(efectivoUSD.subtract(c.getTotalVentasUSD()));
        });
        if (!registrado) {
            throw new SQLException("La base de datos no registró el corte de caja.");
        }
        return corte;
    }

    private boolean esAdministrador(int idUsuario) {
        Usuario usuario = usuarioDAO.obtenerPorID(idUsuario);
        return usuario != null && usuario.getRol() != null
                && ROL_ADMINISTRADOR.equals(usuario.getRol().getNombreRol());
    }

    private String validarMonto(BigDecimal monto, String descripcion) {
        if (monto == null) {
            return "Ingresa el efectivo contado en " + descripcion + ".";
        }
        if (monto.signum() < 0) {
            return "El efectivo contado en " + descripcion + " no puede ser negativo.";
        }
        if (monto.stripTrailingZeros().scale() > DECIMALES) {
            return "El efectivo contado en " + descripcion + " admite máximo 2 decimales.";
        }
        if (monto.compareTo(MONTO_MAXIMO) > 0) {
            return "El efectivo contado en " + descripcion + " excede el máximo permitido.";
        }
        return null;
    }

    private String normalizarObservaciones(String observaciones) {
        if (observaciones == null || observaciones.trim().isEmpty()) {
            return null;
        }
        return observaciones.trim();
    }
}
