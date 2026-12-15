package ByteBuilders.Entidad;

/**
 * Producto de un pedido que no tiene piezas suficientes en inventario.
 */
public class FaltanteStock {
    private final int productoID;
    private final String nombre;
    private final int cantidadSolicitada;
    private final int piezasDisponibles;

    public FaltanteStock(int productoID, String nombre, int cantidadSolicitada, int piezasDisponibles) {
        this.productoID = productoID;
        this.nombre = nombre;
        this.cantidadSolicitada = cantidadSolicitada;
        this.piezasDisponibles = piezasDisponibles;
    }

    public int getProductoID() { return productoID; }
    public String getNombre() { return nombre; }
    public int getCantidadSolicitada() { return cantidadSolicitada; }
    public int getPiezasDisponibles() { return piezasDisponibles; }

    /** Ejemplo: "Coca-Cola 600 ml: solicitaste 5, hay 2 disponibles". */
    public String getMensaje() {
        String producto = nombre != null ? nombre : "Producto " + productoID;
        return producto + ": solicitaste " + cantidadSolicitada + ", hay " + piezasDisponibles + " disponibles";
    }

    @Override
    public String toString() {
        return getMensaje();
    }
}
