package ByteBuilders.DTO;

import java.math.BigDecimal;
import java.sql.Date;

/**
 * Resumen calculado de las ventas de un día (no es una tabla).
 * Sirve para mostrar lo esperado en caja y como base del corte.
 */
public class ResumenCorteDTO {
    private Date fecha;
    private int totalTransacciones;
    private BigDecimal totalVentasMXN = BigDecimal.ZERO;      // suma de MontoTotal de ventas en MXN
    private BigDecimal totalVentasUSD = BigDecimal.ZERO;      // dólares recibidos (MontoEntregado - Cambio) en ventas en USD
    private BigDecimal efectivoEsperadoMXN = BigDecimal.ZERO; // efectivo MXN que debería haber en caja
    private BigDecimal efectivoEsperadoUSD = BigDecimal.ZERO; // efectivo USD que debería haber en caja

    public Date getFecha() { return fecha; }
    public void setFecha(Date fecha) { this.fecha = fecha; }

    public int getTotalTransacciones() { return totalTransacciones; }
    public void setTotalTransacciones(int totalTransacciones) { this.totalTransacciones = totalTransacciones; }

    public BigDecimal getTotalVentasMXN() { return totalVentasMXN; }
    public void setTotalVentasMXN(BigDecimal totalVentasMXN) { this.totalVentasMXN = totalVentasMXN; }

    public BigDecimal getTotalVentasUSD() { return totalVentasUSD; }
    public void setTotalVentasUSD(BigDecimal totalVentasUSD) { this.totalVentasUSD = totalVentasUSD; }

    public BigDecimal getEfectivoEsperadoMXN() { return efectivoEsperadoMXN; }
    public void setEfectivoEsperadoMXN(BigDecimal efectivoEsperadoMXN) { this.efectivoEsperadoMXN = efectivoEsperadoMXN; }

    public BigDecimal getEfectivoEsperadoUSD() { return efectivoEsperadoUSD; }
    public void setEfectivoEsperadoUSD(BigDecimal efectivoEsperadoUSD) { this.efectivoEsperadoUSD = efectivoEsperadoUSD; }
}
