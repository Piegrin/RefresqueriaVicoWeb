package ByteBuilders.Controladores;

import ByteBuilders.Entidad.DetalleVenta;
import ByteBuilders.Entidad.FaltanteStock;
import ByteBuilders.Entidad.Producto;
import ByteBuilders.Entidad.Venta;
import ByteBuilders.Negocio.PagoRechazadoException;
import ByteBuilders.Negocio.PasarelaPagoSimulada;
import ByteBuilders.Negocio.PedidoService;
import ByteBuilders.Persistencia.StockInsuficienteException;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * POST /api/pedidos  confirma el pedido en linea del carrito con pago simulado.
 *
 * El cliente se toma de la sesion del servidor (la crea LoginServlet), no del cuerpo.
 * Cuerpo: { "usuarioID": 3, "items": [{"productoID": 1, "cantidad": 2}],
 *           "tarjeta": {"numero": "...", "titular": "...", "vencimiento": "MM/AA", "cvv": "123"} }
 * usuarioID solo se compara con la sesion para detectar que cambio el usuario del navegador.
 *
 */
@WebServlet("/api/pedidos")
public class PedidoServlet extends HttpServlet {
    public static final String SESION_USUARIO_ID = "usuarioID";
    public static final String SESION_ROL = "rol";
    private static final String ROL_CLIENTE = "Cliente";
    private static final String MENSAJE_ERROR_BD =
            "No se pudo conectar con la base de datos. Tu pago no se cobró; intenta de nuevo.";

    private final PedidoService pedidoService = new PedidoService();
    private final Gson gson = new Gson();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarRespuesta(response);

        HttpSession sesion = request.getSession(false);
        Object idSesion = sesion != null ? sesion.getAttribute(SESION_USUARIO_ID) : null;
        if (!(idSesion instanceof Integer)) {
            manejarError(response, HttpServletResponse.SC_UNAUTHORIZED, "Inicia sesión para pagar tu pedido.");
            return;
        }
        int clienteID = (Integer) idSesion;
        if (!ROL_CLIENTE.equals(sesion.getAttribute(SESION_ROL))) {
            manejarError(response, HttpServletResponse.SC_FORBIDDEN, "Solo los clientes pueden hacer pedidos en línea.");
            return;
        }

        try {
            JsonObject datos = gson.fromJson(request.getReader(), JsonObject.class);
            if (datos == null) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "La solicitud del pedido está vacía.");
                return;
            }
            JsonElement idNavegador = datos.get("usuarioID");
            if (idNavegador != null && !idNavegador.isJsonNull()
                    && !String.valueOf(clienteID).equals(idNavegador.getAsString().trim())) {
                manejarError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Tu sesión cambió. Inicia sesión de nuevo para pagar.");
                return;
            }

            List<DetalleVenta> carrito = leerCarrito(datos);
            PasarelaPagoSimulada.Tarjeta tarjeta = leerTarjeta(datos);

            PedidoService.Confirmacion confirmacion = pedidoService.confirmarPedido(clienteID, carrito, tarjeta);
            Venta pedido = confirmacion.getPedido();

            JsonObject json = new JsonObject();
            json.addProperty("exito", true);
            json.addProperty("mensaje", "Pedido #" + pedido.getVentaID() + " confirmado.");
            json.addProperty("ventaID", pedido.getVentaID());
            json.addProperty("estado", pedido.getEstado());
            json.addProperty("montoTotal", pedido.getMontoTotal());
            json.addProperty("autorizacion", confirmacion.getAutorizacion());
            json.addProperty("tarjeta", "**** " + tarjeta.getUltimos4());
            JsonArray detalles = new JsonArray();
            for (DetalleVenta d : pedido.getDetalles()) {
                JsonObject item = new JsonObject();
                item.addProperty("productoID", d.getProducto().getProductoID());
                item.addProperty("nombre", d.getProducto().getNombre());
                item.addProperty("cantidad", d.getCantidad());
                item.addProperty("precioUnitario", d.getPrecioVenta());
                item.addProperty("subtotal", d.getPrecioVenta() * d.getCantidad());
                detalles.add(item);
            }
            json.add("detalles", detalles);
            response.setStatus(HttpServletResponse.SC_CREATED);
            enviarJSON(response, gson.toJson(json));

        } catch (PagoRechazadoException e) {
            JsonObject json = new JsonObject();
            json.addProperty("exito", false);
            json.addProperty("pagoRechazado", true);
            json.addProperty("mensaje", e.getMessage() + " No se creó el pedido.");
            response.setStatus(HttpServletResponse.SC_PAYMENT_REQUIRED);
            enviarJSON(response, gson.toJson(json));
        } catch (StockInsuficienteException e) {
            JsonObject json = new JsonObject();
            json.addProperty("exito", false);
            json.addProperty("mensaje", "No hay piezas suficientes para completar tu pedido. No se hizo ningún cobro.");
            JsonArray faltantes = new JsonArray();
            for (FaltanteStock f : e.getFaltantes()) {
                JsonObject item = new JsonObject();
                item.addProperty("productoID", f.getProductoID());
                item.addProperty("nombre", f.getNombre());
                item.addProperty("cantidadSolicitada", f.getCantidadSolicitada());
                item.addProperty("piezasDisponibles", f.getPiezasDisponibles());
                item.addProperty("mensaje", f.getMensaje());
                faltantes.add(item);
            }
            json.add("faltantes", faltantes);
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            enviarJSON(response, gson.toJson(json));
        } catch (JsonParseException | IllegalStateException | NumberFormatException | UnsupportedOperationException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "Los datos del pedido no tienen un formato válido.");
        } catch (IllegalArgumentException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            System.err.println("ERROR PedidoServlet: " + e.getMessage());
            manejarError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, MENSAJE_ERROR_BD);
        }
    }

    private List<DetalleVenta> leerCarrito(JsonObject datos) {
        List<DetalleVenta> carrito = new ArrayList<>();
        JsonElement items = datos.get("items");
        if (items == null || !items.isJsonArray()) {
            return carrito;
        }
        for (JsonElement e : items.getAsJsonArray()) {
            JsonObject item = e.getAsJsonObject();
            if (!item.has("productoID") || !item.has("cantidad")) {
                throw new IllegalArgumentException("Cada producto del carrito debe indicar productoID y cantidad.");
            }
            Producto producto = new Producto();
            producto.setProductoID(item.get("productoID").getAsInt());
            DetalleVenta detalle = new DetalleVenta();
            detalle.setProducto(producto);
            detalle.setCantidad(item.get("cantidad").getAsInt());
            carrito.add(detalle);
        }
        return carrito;
    }

    private PasarelaPagoSimulada.Tarjeta leerTarjeta(JsonObject datos) {
        JsonElement t = datos.get("tarjeta");
        if (t == null || !t.isJsonObject()) {
            return null;
        }
        JsonObject tarjeta = t.getAsJsonObject();
        return new PasarelaPagoSimulada.Tarjeta(
                leerTexto(tarjeta, "numero"), leerTexto(tarjeta, "titular"),
                leerTexto(tarjeta, "vencimiento"), leerTexto(tarjeta, "cvv"));
    }

    private String leerTexto(JsonObject datos, String campo) {
        JsonElement valor = datos.get(campo);
        return (valor == null || valor.isJsonNull()) ? null : valor.getAsString();
    }

    private void configurarRespuesta(HttpServletResponse response) {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
    }

    private void enviarJSON(HttpServletResponse response, String json) throws IOException {
        try (PrintWriter out = response.getWriter()) {
            out.print(json);
            out.flush();
        }
    }

    private void manejarError(HttpServletResponse response, int codigo, String mensaje) throws IOException {
        response.setStatus(codigo);
        JsonObject json = new JsonObject();
        json.addProperty("exito", false);
        json.addProperty("mensaje", mensaje);
        enviarJSON(response, gson.toJson(json));
    }
}
