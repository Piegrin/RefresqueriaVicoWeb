package ByteBuilders.Negocio;

import ByteBuilders.DTO.ResumenCorteDTO;
import ByteBuilders.Entidad.CorteCaja;
import ByteBuilders.Entidad.Usuario;
import ByteBuilders.Persistencia.CorteCajaDAO;
import ByteBuilders.Persistencia.UsuarioDAO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.List;

public class CorteCajaService {
    private static final BigDecimal MAXIMO = new BigDecimal("99999999.99"); // límite de DECIMAL(10,2)
    private static final int MAX_OBSERVACIONES = 255;

    private final CorteCajaDAO corteCajaDAO = new CorteCajaDAO();
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    public List<CorteCaja> obtenerHistorial() {
        return corteCajaDAO.obtenerTodos();
    }

    public ResumenCorteDTO obtenerResumenDelDia(Date fecha) {
        return corteCajaDAO.obtenerResumenDelDia(fecha);
    }

    /**
     * Valida el efectivo contado, calcula en el servidor lo esperado según las ventas de hoy
     * (no se confía en totales enviados por el cliente), obtiene la diferencia y guarda el corte.
     * @throws IllegalArgumentException con el motivo si algún dato no es válido
     */
    public CorteCaja registrarCorte(int usuarioID, BigDecimal contadoMXN, BigDecimal contadoUSD, String observaciones) {
        // Primero las validaciones que no requieren base de datos
        validarMonto(contadoMXN, "El efectivo contado en MXN");
        validarMonto(contadoUSD, "El efectivo contado en USD");

        String notas = (observaciones == null || observaciones.trim().isEmpty()) ? null : observaciones.trim();
        if (notas != null && notas.length() > MAX_OBSERVACIONES) {
            throw new IllegalArgumentException("Las observaciones no pueden exceder " + MAX_OBSERVACIONES + " caracteres.");
        }

        Usuario usuario = usuarioDAO.obtenerPorID(usuarioID);
        if (usuario == null) {
            throw new IllegalArgumentException("El usuario que realiza el corte no existe.");
        }

        ResumenCorteDTO resumen = corteCajaDAO.obtenerResumenDelDia(null);

        CorteCaja corte = new CorteCaja();
        corte.setFecha(new Timestamp(System.currentTimeMillis()));
        corte.setUsuario(usuario);
        corte.setTotalVentasMXN(resumen.getTotalVentasMXN());
        corte.setTotalVentasUSD(resumen.getTotalVentasUSD());
        corte.setEfectivoContadoMXN(contadoMXN.setScale(2, RoundingMode.HALF_UP));
        corte.setEfectivoContadoUSD(contadoUSD.setScale(2, RoundingMode.HALF_UP));
        corte.setDiferenciaMXN(corte.getEfectivoContadoMXN().subtract(resumen.getEfectivoEsperadoMXN()).setScale(2, RoundingMode.HALF_UP));
        corte.setDiferenciaUSD(corte.getEfectivoContadoUSD().subtract(resumen.getEfectivoEsperadoUSD()).setScale(2, RoundingMode.HALF_UP));
        corte.setTotalTransacciones(resumen.getTotalTransacciones());
        corte.setObservaciones(notas);

        if (!corteCajaDAO.insertar(corte)) {
            throw new IllegalStateException("No se pudo guardar el corte de caja.");
        }
        return corte;
    }

    private void validarMonto(BigDecimal monto, String nombre) {
        if (monto == null) {
            throw new IllegalArgumentException(nombre + " es obligatorio.");
        }
        if (monto.signum() < 0) {
            throw new IllegalArgumentException(nombre + " no puede ser negativo.");
        }
        if (monto.compareTo(MAXIMO) > 0) {
            throw new IllegalArgumentException(nombre + " excede el máximo permitido.");
        }
    }
}
