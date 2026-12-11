package ByteBuilders.Negocio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class VentaServiceTest {

    @Test
    public void convierteTotalMXNaUSD() {
        assertEquals(new BigDecimal("10.00"), VentaService.convertirAMoneda(195.0, "USD"));
        assertEquals(new BigDecimal("1.28"), VentaService.convertirAMoneda(25.0, "USD"));
    }

    @Test
    public void conservaTotalEnMXN() {
        assertEquals(new BigDecimal("195.00"), VentaService.convertirAMoneda(195.0, "MXN"));
    }
}
