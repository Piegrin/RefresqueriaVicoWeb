package ByteBuilders.Negocio;

/**
 * El pago simulado fue rechazado. No se crea el pedido.
 */
public class PagoRechazadoException extends Exception {
    public PagoRechazadoException(String mensaje) {
        super(mensaje);
    }
}
