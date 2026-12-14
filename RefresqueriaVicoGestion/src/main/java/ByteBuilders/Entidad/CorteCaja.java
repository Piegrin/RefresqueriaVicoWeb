package ByteBuilders.Entidad;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class CorteCaja {
    private int corteID;
    private Timestamp fechaCorte;
    private int idUsuario;
    private String nombreUsuario;
    private BigDecimal totalVentasMXN = BigDecimal.ZERO;
    private BigDecimal totalVentasUSD = BigDecimal.ZERO;
    private BigDecimal efectivoContadoMXN = BigDecimal.ZERO;
    private BigDecimal efectivoContadoUSD = BigDecimal.ZERO;
    private BigDecimal diferenciaMXN = BigDecimal.ZERO;
    private BigDecimal diferenciaUSD = BigDecimal.ZERO;
    private int totalTransacciones;
    private String observaciones;

    public CorteCaja() {}

    public CorteCaja(int corteID, Timestamp fechaCorte, int idUsuario,
                     BigDecimal totalVentasMXN, BigDecimal totalVentasUSD,
                     BigDecimal efectivoContadoMXN, BigDecimal efectivoContadoUSD,
                     BigDecimal diferenciaMXN, BigDecimal diferenciaUSD,
                     int totalTransacciones, String observaciones) {
        this.corteID = corteID;
        this.fechaCorte = fechaCorte;
        this.idUsuario = idUsuario;
        this.totalVentasMXN = montoSeguro(totalVentasMXN);
        this.totalVentasUSD = montoSeguro(totalVentasUSD);
        this.efectivoContadoMXN = montoSeguro(efectivoContadoMXN);
        this.efectivoContadoUSD = montoSeguro(efectivoContadoUSD);
        this.diferenciaMXN = montoSeguro(diferenciaMXN);
        this.diferenciaUSD = montoSeguro(diferenciaUSD);
        this.totalTransacciones = totalTransacciones;
        this.observaciones = observaciones;
    }

    private static BigDecimal montoSeguro(BigDecimal monto) {
        return monto != null ? monto : BigDecimal.ZERO;
    }

    public int getCorteID() {
        return corteID;
    }

    public void setCorteID(int corteID) {
        this.corteID = corteID;
    }

    public Timestamp getFechaCorte() {
        return fechaCorte;
    }

    public void setFechaCorte(Timestamp fechaCorte) {
        this.fechaCorte = fechaCorte;
    }

    public int getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(int idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public void setNombreUsuario(String nombreUsuario) {
        this.nombreUsuario = nombreUsuario;
    }

    public BigDecimal getTotalVentasMXN() {
        return totalVentasMXN;
    }

    public void setTotalVentasMXN(BigDecimal totalVentasMXN) {
        this.totalVentasMXN = montoSeguro(totalVentasMXN);
    }

    public BigDecimal getTotalVentasUSD() {
        return totalVentasUSD;
    }

    public void setTotalVentasUSD(BigDecimal totalVentasUSD) {
        this.totalVentasUSD = montoSeguro(totalVentasUSD);
    }

    public BigDecimal getEfectivoContadoMXN() {
        return efectivoContadoMXN;
    }

    public void setEfectivoContadoMXN(BigDecimal efectivoContadoMXN) {
        this.efectivoContadoMXN = montoSeguro(efectivoContadoMXN);
    }

    public BigDecimal getEfectivoContadoUSD() {
        return efectivoContadoUSD;
    }

    public void setEfectivoContadoUSD(BigDecimal efectivoContadoUSD) {
        this.efectivoContadoUSD = montoSeguro(efectivoContadoUSD);
    }

    public BigDecimal getDiferenciaMXN() {
        return diferenciaMXN;
    }

    public void setDiferenciaMXN(BigDecimal diferenciaMXN) {
        this.diferenciaMXN = montoSeguro(diferenciaMXN);
    }

    public BigDecimal getDiferenciaUSD() {
        return diferenciaUSD;
    }

    public void setDiferenciaUSD(BigDecimal diferenciaUSD) {
        this.diferenciaUSD = montoSeguro(diferenciaUSD);
    }

    public int getTotalTransacciones() {
        return totalTransacciones;
    }

    public void setTotalTransacciones(int totalTransacciones) {
        this.totalTransacciones = totalTransacciones;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    @Override
    public String toString() {
        return "Corte #" + corteID + " - " + fechaCorte
                + " - MXN: $" + totalVentasMXN + " / USD: $" + totalVentasUSD;
    }
}
