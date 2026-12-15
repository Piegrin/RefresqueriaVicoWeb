package ByteBuilders.Entidad;

import java.sql.Timestamp;
import java.util.List;

/**
 * Venta de mostrador o pedido en linea. Ambos se guardan en Ventas y DetallesVenta.
 *
 * Pedido en linea: TipoVenta EnLinea, MetodoPago Tarjeta.
 * Estados del pedido: Recibido -> EnPreparacion -> ListoParaRecoger -> Entregado.
 * Se puede pasar a Cancelado mientras esta en Recibido o EnPreparacion.
 * Venta de mostrador: TipoVenta PuntoDeVenta, Estado Completada.
 */
public class Venta {

    public static final String TIPO_PUNTO_DE_VENTA = "PuntoDeVenta";
    public static final String TIPO_EN_LINEA = "EnLinea";

    public static final String METODO_EFECTIVO = "Efectivo";
    public static final String METODO_TARJETA = "Tarjeta";

    public static final String ESTADO_COMPLETADA = "Completada";
    public static final String ESTADO_RECIBIDO = "Recibido";
    public static final String ESTADO_EN_PREPARACION = "EnPreparacion";
    public static final String ESTADO_LISTO_PARA_RECOGER = "ListoParaRecoger";
    public static final String ESTADO_ENTREGADO = "Entregado";
    public static final String ESTADO_CANCELADO = "Cancelado";

    private int ventaID;
    private Usuario cliente;
    private Usuario empleado;
    private String tipoVenta;
    private String estado;
    private double montoTotal;
    private double montoEntregado;
    private double cambio;
    private String moneda;
    private String metodoPago;
    private Timestamp fechaCreacion;
    private List<DetalleVenta> detalles;

    public Venta() {}

    public Venta(int ventaID, Usuario cliente, Usuario empleado, String tipoVenta, String estado,
                 double montoTotal, Timestamp fechaCreacion) {
        this.ventaID = ventaID;
        this.cliente = cliente;
        this.empleado = empleado;
        this.tipoVenta = tipoVenta;
        this.estado = estado;
        this.montoTotal = montoTotal;
        this.fechaCreacion = fechaCreacion;
    }

    public int getVentaID() {
        return ventaID;
    }

    public void setVentaID(int ventaID) {
        this.ventaID = ventaID;
    }

    public Usuario getCliente() {
        return cliente;
    }

    public void setCliente(Usuario cliente) {
        this.cliente = cliente;
    }

    public Usuario getEmpleado() {
        return empleado;
    }

    public void setEmpleado(Usuario empleado) {
        this.empleado = empleado;
    }

    public String getTipoVenta() {
        return tipoVenta;
    }

    public void setTipoVenta(String tipoVenta) {
        this.tipoVenta = tipoVenta;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public double getMontoTotal() { return montoTotal; }
    public void setMontoTotal(double montoTotal) { this.montoTotal = montoTotal; }

    public double getMontoEntregado() { return montoEntregado; }
    public void setMontoEntregado(double montoEntregado) { this.montoEntregado = montoEntregado; }

    public double getCambio() { return cambio; }
    public void setCambio(double cambio) { this.cambio = cambio; }

    public String getMoneda() { return moneda; }
    public void setMoneda(String moneda) { this.moneda = moneda; }

    public String getMetodoPago() { return metodoPago; }
    public void setMetodoPago(String metodoPago) { this.metodoPago = metodoPago; }

    public boolean esPedidoEnLinea() {
        return TIPO_EN_LINEA.equals(tipoVenta);
    }

    public Timestamp getFechaCreacion() {
        return fechaCreacion;
    }

    public void setFechaCreacion(Timestamp fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    public List<DetalleVenta> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<DetalleVenta> detalles) {
        this.detalles = detalles;
    }

    @Override
    public String toString() {
        return "Venta #" + ventaID + " - Total: $" + montoTotal;
    }
}

