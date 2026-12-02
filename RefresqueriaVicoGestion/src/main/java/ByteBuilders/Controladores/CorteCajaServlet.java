package ByteBuilders.Controladores;

import ByteBuilders.DTO.ResumenCorteDTO;
import ByteBuilders.Entidad.CorteCaja;
import ByteBuilders.Negocio.CorteCajaService;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * GET  /api/cortes                    -> historial de cortes
 * GET  /api/cortes?resumen=true[&fecha=yyyy-MM-dd] -> resumen calculado del día (no guarda)
 * POST /api/cortes  {usuarioID, efectivoContadoMXN, efectivoContadoUSD[, observaciones]} -> guarda el corte de hoy
 */
@WebServlet("/api/cortes")
public class CorteCajaServlet extends HttpServlet {
    private final CorteCajaService corteCajaService = new CorteCajaService();
    private static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarCORS(response);
        try {
            if ("true".equalsIgnoreCase(request.getParameter("resumen"))) {
                Date fecha = leerFecha(request.getParameter("fecha"));
                enviarJSON(response, gson.toJson(resumenAJson(corteCajaService.obtenerResumenDelDia(fecha))));
                return;
            }

            JsonArray lista = new JsonArray();
            List<CorteCaja> cortes = corteCajaService.obtenerHistorial();
            for (CorteCaja c : cortes) {
                lista.add(aJson(c));
            }
            enviarJSON(response, gson.toJson(lista));
        } catch (IllegalArgumentException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            manejarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarCORS(response);
        try {
            JsonElement raiz = JsonParser.parseReader(request.getReader());
            if (raiz == null || !raiz.isJsonObject()) {
                throw new IllegalArgumentException("El cuerpo de la solicitud debe ser un objeto JSON.");
            }
            JsonObject body = raiz.getAsJsonObject();

            int usuarioID = (int) leerDecimal(body, "usuarioID", true).longValue();
            BigDecimal contadoMXN = leerDecimal(body, "efectivoContadoMXN", true);
            BigDecimal contadoUSD = leerDecimal(body, "efectivoContadoUSD", true);
            String observaciones = body.has("observaciones") && !body.get("observaciones").isJsonNull()
                    ? body.get("observaciones").getAsString() : null;

            CorteCaja corte = corteCajaService.registrarCorte(usuarioID, contadoMXN, contadoUSD, observaciones);

            JsonObject json = new JsonObject();
            json.addProperty("mensaje", "Corte de caja guardado correctamente");
            json.add("corte", aJson(corte));
            response.setStatus(HttpServletResponse.SC_CREATED);
            enviarJSON(response, gson.toJson(json));
        } catch (JsonParseException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "El cuerpo de la solicitud no es un JSON válido.");
        } catch (IllegalArgumentException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            manejarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        configurarCORS(resp);
        resp.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers", "Content-Type");
        resp.setStatus(HttpServletResponse.SC_OK);
    }

    /** Se arma el JSON a mano para no exponer el objeto Usuario completo (incluye ContrasenaHash). */
    private JsonObject aJson(CorteCaja c) {
        JsonObject json = new JsonObject();
        json.addProperty("corteID", c.getCorteID());
        json.addProperty("fecha", c.getFecha() != null
                ? c.getFecha().toLocalDateTime().format(FORMATO_FECHA_HORA) : null);
        json.addProperty("totalVentasMXN", c.getTotalVentasMXN());
        json.addProperty("totalVentasUSD", c.getTotalVentasUSD());
        json.addProperty("efectivoContadoMXN", c.getEfectivoContadoMXN());
        json.addProperty("efectivoContadoUSD", c.getEfectivoContadoUSD());
        json.addProperty("diferenciaMXN", c.getDiferenciaMXN());
        json.addProperty("diferenciaUSD", c.getDiferenciaUSD());
        json.addProperty("totalTransacciones", c.getTotalTransacciones());
        json.addProperty("observaciones", c.getObservaciones());
        if (c.getUsuario() != null) {
            json.addProperty("usuarioID", c.getUsuario().getUsuarioID());
            json.addProperty("usuarioNombre", c.getUsuario().getNombre());
        }
        return json;
    }

    private JsonObject resumenAJson(ResumenCorteDTO r) {
        JsonObject json = new JsonObject();
        json.addProperty("fecha", r.getFecha() != null ? r.getFecha().toString() : null);
        json.addProperty("totalTransacciones", r.getTotalTransacciones());
        json.addProperty("totalVentasMXN", r.getTotalVentasMXN());
        json.addProperty("totalVentasUSD", r.getTotalVentasUSD());
        json.addProperty("efectivoEsperadoMXN", r.getEfectivoEsperadoMXN());
        json.addProperty("efectivoEsperadoUSD", r.getEfectivoEsperadoUSD());
        return json;
    }

    private BigDecimal leerDecimal(JsonObject body, String campo, boolean obligatorio) {
        JsonElement e = body.get(campo);
        if (e == null || e.isJsonNull()) {
            if (obligatorio) throw new IllegalArgumentException("El campo " + campo + " es obligatorio.");
            return null;
        }
        try {
            return e.getAsBigDecimal();
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("El campo " + campo + " debe ser numérico.");
        }
    }

    private Date leerFecha(String texto) {
        if (texto == null || texto.trim().isEmpty()) return null;
        try {
            return Date.valueOf(texto.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("La fecha debe tener el formato yyyy-MM-dd.");
        }
    }

    private void configurarCORS(HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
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
        json.addProperty("mensaje", mensaje != null ? mensaje : "Ocurrió un error inesperado.");
        enviarJSON(response, gson.toJson(json));
        System.err.println("ERROR: " + mensaje);
    }
}
