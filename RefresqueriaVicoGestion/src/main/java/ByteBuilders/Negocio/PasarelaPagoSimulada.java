package ByteBuilders.Negocio;

import java.time.YearMonth;
import java.util.UUID;

/**
 * Pago con tarjeta simulado (no hay cobro real). Tarjetas de prueba:
 *   4242 4242 4242 4242  aprobada
 *   4000 0000 0000 0002  rechazada (fondos insuficientes)
 * Cualquier otro numero se rechaza como tarjeta no reconocida.
 * Los datos de la tarjeta no se guardan ni se imprimen.
 */
public class PasarelaPagoSimulada {

    public static final String TARJETA_APROBADA = "4242424242424242";
    public static final String TARJETA_RECHAZADA = "4000000000000002";

    /** Datos de la tarjeta capturados en el carrito. */
    public static class Tarjeta {
        private final String numero;
        private final String titular;
        private final String vencimiento;
        private final String cvv;

        public Tarjeta(String numero, String titular, String vencimiento, String cvv) {
            this.numero = numero == null ? "" : numero.replaceAll("[\\s-]", "");
            this.titular = titular == null ? "" : titular.trim();
            this.vencimiento = vencimiento == null ? "" : vencimiento.trim();
            this.cvv = cvv == null ? "" : cvv.trim();
        }

        public String getNumero() { return numero; }
        public String getTitular() { return titular; }
        public String getVencimiento() { return vencimiento; }
        public String getCvv() { return cvv; }

        public String getUltimos4() {
            return numero.length() >= 4 ? numero.substring(numero.length() - 4) : numero;
        }
    }

    /**
     * Revisa el formato de la tarjeta.
     *
     * @return mensaje de error, o null si el formato es correcto
     */
    public String validarFormato(Tarjeta t) {
        if (t == null) {
            return "Captura los datos de la tarjeta.";
        }
        if (!t.getNumero().matches("\\d{16}")) {
            return "El número de tarjeta debe tener 16 dígitos.";
        }
        if (t.getTitular().isEmpty()) {
            return "Escribe el nombre del titular de la tarjeta.";
        }
        if (!t.getVencimiento().matches("(0[1-9]|1[0-2])/\\d{2}")) {
            return "El vencimiento debe tener el formato MM/AA.";
        }
        int mes = Integer.parseInt(t.getVencimiento().substring(0, 2));
        int anio = 2000 + Integer.parseInt(t.getVencimiento().substring(3));
        if (YearMonth.of(anio, mes).isBefore(YearMonth.now())) {
            return "La tarjeta está vencida.";
        }
        if (!t.getCvv().matches("\\d{3}")) {
            return "El CVV debe tener 3 dígitos.";
        }
        return null;
    }

    /**
     * Simula el cobro.
     *
     * @return codigo de autorizacion del pago aprobado
     * @throws PagoRechazadoException si la tarjeta es la de rechazo o no es una tarjeta de prueba
     */
    public String cobrar(Tarjeta t) throws PagoRechazadoException {
        String error = validarFormato(t);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        if (TARJETA_APROBADA.equals(t.getNumero())) {
            return "SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }
        if (TARJETA_RECHAZADA.equals(t.getNumero())) {
            throw new PagoRechazadoException("Pago rechazado por el banco: fondos insuficientes.");
        }
        throw new PagoRechazadoException("Tarjeta no reconocida por el pago simulado. Usa una tarjeta de prueba.");
    }

    /** Anula un pago aprobado cuando el pedido no se pudo registrar. */
    public void anular(String autorizacion) {
        System.out.println("Pago simulado " + autorizacion + " anulado.");
    }
}
