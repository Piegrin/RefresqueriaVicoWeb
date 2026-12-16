package ByteBuilders.Negocio;

import ByteBuilders.Entidad.DetalleVenta;
import ByteBuilders.Entidad.FaltanteStock;
import ByteBuilders.Entidad.Usuario;
import ByteBuilders.Entidad.Venta;
import ByteBuilders.Persistencia.StockInsuficienteException;
import ByteBuilders.Persistencia.VentaDAO;

import java.sql.SQLException;
import java.util.List;

/**
 * Confirma un pedido en linea: valida el carrito y el stock, hace el pago simulado
 * y registra el pedido. Si el pago se rechaza no se crea el pedido.
 */
public class PedidoService {

    private final VentaDAO ventaDAO;
    private final PasarelaPagoSimulada pasarela;

    public PedidoService() {
        this(new VentaDAO(), new PasarelaPagoSimulada());
    }

    public PedidoService(VentaDAO ventaDAO, PasarelaPagoSimulada pasarela) {
        this.ventaDAO = ventaDAO;
        this.pasarela = pasarela;
    }

    /** Resultado de un pedido confirmado. */
    public static class Confirmacion {
        private final Venta pedido;
        private final String autorizacion;

        Confirmacion(Venta pedido, String autorizacion) {
            this.pedido = pedido;
            this.autorizacion = autorizacion;
        }

        public Venta getPedido() { return pedido; }
        public String getAutorizacion() { return autorizacion; }
    }

    /**
     * Orden: carrito -> tarjeta -> stock -> pago simulado -> registro.
     *
     * @throws IllegalArgumentException   carrito vacio o datos de tarjeta invalidos
     * @throws StockInsuficienteException falta stock (antes del pago, o al registrar; en ese caso se anula el pago)
     * @throws PagoRechazadoException     el pago simulado fue rechazado; no se crea el pedido
     */
    public Confirmacion confirmarPedido(int clienteID, List<DetalleVenta> carrito, PasarelaPagoSimulada.Tarjeta tarjeta)
            throws StockInsuficienteException, PagoRechazadoException, SQLException {
        if (carrito == null || carrito.isEmpty()) {
            throw new IllegalArgumentException("Tu carrito está vacío.");
        }
        for (DetalleVenta d : carrito) {
            if (d == null || d.getProducto() == null || d.getCantidad() <= 0) {
                throw new IllegalArgumentException("El carrito tiene un producto o cantidad no válidos.");
            }
        }
        String errorTarjeta = pasarela.validarFormato(tarjeta);
        if (errorTarjeta != null) {
            throw new IllegalArgumentException(errorTarjeta);
        }

        // Validar stock antes de cobrar.
        List<FaltanteStock> faltantes = ventaDAO.validarStock(carrito);
        if (!faltantes.isEmpty()) {
            throw new StockInsuficienteException(faltantes);
        }

        String autorizacion = pasarela.cobrar(tarjeta);

        Venta pedido = new Venta();
        Usuario cliente = new Usuario();
        cliente.setUsuarioID(clienteID);
        pedido.setCliente(cliente);
        pedido.setDetalles(carrito);
        try {
            ventaDAO.registrarPedido(pedido);
        } catch (StockInsuficienteException | SQLException | RuntimeException e) {
            // Otro cliente se llevo las piezas o fallo la BD despues del pago: se anula el pago.
            pasarela.anular(autorizacion);
            throw e;
        }
        return new Confirmacion(pedido, autorizacion);
    }
}
