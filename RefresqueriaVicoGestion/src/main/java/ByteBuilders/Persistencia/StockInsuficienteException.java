package ByteBuilders.Persistencia;

import ByteBuilders.Entidad.FaltanteStock;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Se lanza cuando un pedido pide mas piezas de las que hay en inventario.
 * Trae cada producto faltante con sus piezas disponibles.
 */
public class StockInsuficienteException extends Exception {
    private final List<FaltanteStock> faltantes;

    public StockInsuficienteException(List<FaltanteStock> faltantes) {
        super("Stock insuficiente. " + faltantes.stream()
                .map(FaltanteStock::getMensaje)
                .collect(Collectors.joining("; ")));
        this.faltantes = Collections.unmodifiableList(faltantes);
    }

    public List<FaltanteStock> getFaltantes() {
        return faltantes;
    }
}
