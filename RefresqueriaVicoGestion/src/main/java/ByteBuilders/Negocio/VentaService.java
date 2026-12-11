package ByteBuilders.Negocio;

import ByteBuilders.Entidad.*;
import ByteBuilders.Persistencia.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

public class VentaService {

    // Debe coincidir con TIPO_CAMBIO de MenuVentas.html
    static final BigDecimal TIPO_CAMBIO_USD = new BigDecimal("19.5");

    private final VentaDAO ventaDAO = new VentaDAO();
    private final ProductoDAO productoDAO = new ProductoDAO();

    /**
     * Registra una venta si todos los productos estan activos y tienen stock suficiente.
     * MontoTotal, MontoEntregado y Cambio se guardan en la moneda de cobro (MXN o USD),
     * que es como los suma CorteCajaDAO.
     */
    public boolean registrarVenta(Venta venta) {
        if (venta == null || venta.getDetalles() == null || venta.getDetalles().isEmpty()) {
            return false;
        }

        String moneda = valorPorDefecto(venta.getMoneda(), "MXN").toUpperCase();
        if (!"MXN".equals(moneda) && !"USD".equals(moneda)) {
            return false;
        }
        venta.setMoneda(moneda);
        venta.setTipoCambio("USD".equals(moneda) ? TIPO_CAMBIO_USD.doubleValue() : 1.0);

        double totalMXN = validarStockYCalcularTotal(venta);
        if (totalMXN < 0) {
            return false;
        }

        BigDecimal total = convertirAMoneda(totalMXN, moneda);
        normalizarVenta(venta, total.doubleValue());

        if ("PuntoDeVenta".equalsIgnoreCase(venta.getTipoVenta())) {
            BigDecimal entregado = BigDecimal.valueOf(venta.getMontoEntregado()).setScale(2, RoundingMode.HALF_UP);
            if (entregado.compareTo(total) < 0) {
                return false;
            }
            venta.setMontoEntregado(entregado.doubleValue());
            venta.setCambio(entregado.subtract(total).doubleValue());
        }
        return ventaDAO.registrarVenta(venta);
    }

    /**
     * Convierte un total en MXN a la moneda de cobro, redondeado a 2 decimales.
     */
    static BigDecimal convertirAMoneda(double totalMXN, String moneda) {
        BigDecimal mxn = BigDecimal.valueOf(totalMXN);
        return "USD".equals(moneda)
                ? mxn.divide(TIPO_CAMBIO_USD, 2, RoundingMode.HALF_UP)
                : mxn.setScale(2, RoundingMode.HALF_UP);
    }

    private double validarStockYCalcularTotal(Venta venta) {
        Map<Integer, Producto> productosCache = new HashMap<>();
        Map<Integer, Integer> cantidadesPorProducto = new HashMap<>();
        double total = 0;

        for (DetalleVenta detalle : venta.getDetalles()) {
            if (detalle == null || detalle.getProducto() == null
                    || detalle.getProducto().getProductoID() <= 0
                    || detalle.getCantidad() <= 0) {
                return -1;
            }

            int productoId = detalle.getProducto().getProductoID();
            Producto producto = productosCache.computeIfAbsent(productoId, productoDAO::obtenerPorID);
            if (producto == null || !producto.isEstaActivo()) {
                return -1;
            }

            int cantidadAcumulada = cantidadesPorProducto.getOrDefault(productoId, 0) + detalle.getCantidad();
            if (producto.getInventario() < cantidadAcumulada) {
                return -1;
            }

            cantidadesPorProducto.put(productoId, cantidadAcumulada);
            detalle.setPrecioVenta(producto.getPrecioVenta());
            total += detalle.getPrecioVenta() * detalle.getCantidad();
        }
        return total;
    }

    private void normalizarVenta(Venta venta, double total) {
        String tipoVenta = valorPorDefecto(venta.getTipoVenta(), "PuntoDeVenta");
        venta.setMontoTotal(total);
        venta.setTipoVenta(tipoVenta);
        venta.setMoneda(valorPorDefecto(venta.getMoneda(), "MXN"));
        venta.setEstado(valorPorDefecto(venta.getEstado(), "Completada"));
        if ("PuntoDeVenta".equalsIgnoreCase(tipoVenta)) {
            venta.setMetodoPago("Efectivo");
        } else {
            venta.setMetodoPago(valorPorDefecto(venta.getMetodoPago(), "Efectivo"));
        }
    }

    private String valorPorDefecto(String valor, String porDefecto) {
        return (valor == null || valor.trim().isEmpty()) ? porDefecto : valor.trim();
    }

    /**
     * Obtiene una venta con sus detalles.
     */
    public Venta obtenerVentaPorID(int id) {
        return ventaDAO.obtenerPorID(id);
    }

    /**
     * Devuelve todas las ventas registradas.
     */
    public List<Venta> listarVentas() {
        return ventaDAO.obtenerTodas();
    }

    /**
     * Calcula el total de ventas registradas.
     */
    public double calcularTotalVentas() {
        List<Venta> ventas = ventaDAO.obtenerTodas();
        return ventas.stream().mapToDouble(Venta::getMontoTotal).sum();
    }

    public List<Venta> obtenerTodas() {
        return listarVentas();
    }

    public BigDecimal calcularTotalVentasDelDia() {
        return BigDecimal.valueOf(calcularTotalVentas());
    }

    public boolean realizarVenta(Venta venta) {
        return registrarVenta(venta);
    }
}


