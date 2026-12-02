package ByteBuilders.Entidad;

import java.math.BigDecimal;
import java.sql.Timestamp;

/**
 * Corte de caja. Corresponde a la tabla CortesCaja:
 * CorteID, FechaCorte, IDUsuario, TotalVentasMXN, TotalVentasUSD, EfectivoContadoMXN, EfectivoContadoUSD,
 * DiferenciaMXN, DiferenciaUSD, TotalTransacciones, Observaciones.
 * Diferencia = efectivo contado - efectivo esperado (negativo = faltante, positivo = sobrante).
 */
public class CorteCaja {
    private int corteID;
    private Timestamp fecha;
    private Usuario usuario;
    private BigDecimal totalVentasMXN;
    private BigDecimal totalVentasUSD;
    private BigDecimal efectivoContadoMXN;
    private BigDecimal efectivoContadoUSD;
    private BigDecimal diferenciaMXN;
    private BigDecimal diferenciaUSD;
    private int totalTransacciones;
    private String observaciones;

    public CorteCaja() {}

    public CorteCaja(int corteID, Timestamp fecha, Usuario usuario,
                     BigDecimal totalVentasMXN, BigDecimal totalVentasUSD,
                     BigDecimal efectivoContadoMXN, BigDecimal efectivoContadoUSD,
                     BigDecimal diferenciaMXN, BigDecimal diferenciaUSD,
                     int totalTransacciones, String observaciones) {
        this.corteID = corteID;
        this.fecha = fecha;
        this.usuario = usuario;
        this.totalVentasMXN = totalVentasMXN;
        this.totalVentasUSD = totalVentasUSD;
        this.efectivoContadoMXN = efectivoContadoMXN;
        this.efectivoContadoUSD = efectivoContadoUSD;
        this.diferenciaMXN = diferenciaMXN;
        this.diferenciaUSD = diferenciaUSD;
        this.totalTransacciones = totalTransacciones;
        this.observaciones = observaciones;
    }

    public int getCorteID() { return corteID; }
    public void setCorteID(int corteID) { this.corteID = corteID; }

    public Timestamp getFecha() { return fecha; }
    public void setFecha(Timestamp fecha) { this.fecha = fecha; }

    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }

    public BigDecimal getTotalVentasMXN() { return totalVentasMXN; }
    public void setTotalVentasMXN(BigDecimal totalVentasMXN) { this.totalVentasMXN = totalVentasMXN; }

    public BigDecimal getTotalVentasUSD() { return totalVentasUSD; }
    public void setTotalVentasUSD(BigDecimal totalVentasUSD) { this.totalVentasUSD = totalVentasUSD; }

    public BigDecimal getEfectivoContadoMXN() { return efectivoContadoMXN; }
    public void setEfectivoContadoMXN(BigDecimal efectivoContadoMXN) { this.efectivoContadoMXN = efectivoContadoMXN; }

    public BigDecimal getEfectivoContadoUSD() { return efectivoContadoUSD; }
    public void setEfectivoContadoUSD(BigDecimal efectivoContadoUSD) { this.efectivoContadoUSD = efectivoContadoUSD; }

    public BigDecimal getDiferenciaMXN() { return diferenciaMXN; }
    public void setDiferenciaMXN(BigDecimal diferenciaMXN) { this.diferenciaMXN = diferenciaMXN; }

    public BigDecimal getDiferenciaUSD() { return diferenciaUSD; }
    public void setDiferenciaUSD(BigDecimal diferenciaUSD) { this.diferenciaUSD = diferenciaUSD; }

    public int getTotalTransacciones() { return totalTransacciones; }
    public void setTotalTransacciones(int totalTransacciones) { this.totalTransacciones = totalTransacciones; }

    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }

    @Override
    public String toString() {
        return "CorteCaja{corteID=" + corteID + ", fecha=" + fecha +
                ", totalVentasMXN=" + totalVentasMXN + ", totalVentasUSD=" + totalVentasUSD +
                ", diferenciaMXN=" + diferenciaMXN + ", diferenciaUSD=" + diferenciaUSD + "}";
    }
}
