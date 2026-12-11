package ByteBuilders.Controladores;

import ByteBuilders.Entidad.CorteCaja;
import ByteBuilders.Negocio.CorteCajaService;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

/**
 * API del corte de caja.
 *   GET  /api/cortecaja          historial de cortes
 *   GET  /api/cortecaja/resumen  ventas del turno actual en MXN y USD
 *   POST /api/cortecaja          registra el corte con el efectivo contado;
 *                                el servicio verifica que usuarioID sea Administrador.
 */
@WebServlet("/api/cortecaja/*")
public class CorteCajaServlet extends HttpServlet {
    private static final String RUTA_RESUMEN = "/resumen";
    private static final String MENSAJE_ERROR_BD =
            "No se pudo conectar con la base de datos. Intenta de nuevo.";

    private final CorteCajaService corteCajaService = new CorteCajaService();
    private final Gson gson = new GsonBuilder().setDateFormat("yyyy-MM-dd'T'HH:mm:ss").create();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarRespuesta(response);
        String pathInfo = request.getPathInfo();
        try {
            if (pathInfo == null || pathInfo.equals("/")) {
                List<CorteCaja> historial = corteCajaService.obtenerHistorial();
                response.setStatus(HttpServletResponse.SC_OK);
                enviarJSON(response, gson.toJson(historial));
            } else if (pathInfo.equals(RUTA_RESUMEN)) {
                CorteCaja resumen = corteCajaService.obtenerResumenTurnoActual();
                response.setStatus(HttpServletResponse.SC_OK);
                enviarJSON(response, gson.toJson(resumen));
            } else {
                manejarError(response, HttpServletResponse.SC_NOT_FOUND, "Ruta no encontrada: " + pathInfo);
            }
        } catch (SQLException e) {
            registrarExcepcion(e);
            manejarError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, MENSAJE_ERROR_BD);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarRespuesta(response);
        String pathInfo = request.getPathInfo();
        if (pathInfo != null && !pathInfo.equals("/")) {
            manejarError(response, HttpServletResponse.SC_NOT_FOUND, "Ruta no encontrada: " + pathInfo);
            return;
        }

        try {
            JsonObject datos = gson.fromJson(request.getReader(), JsonObject.class);
            if (datos == null) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "La solicitud del corte está vacía.");
                return;
            }

            Integer usuarioID = leerEntero(datos, "usuarioID");
            if (usuarioID == null) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "No se identificó al usuario. Inicia sesión nuevamente.");
                return;
            }

            BigDecimal efectivoMXN = leerMonto(datos, "efectivoContadoMXN");
            BigDecimal efectivoUSD = leerMonto(datos, "efectivoContadoUSD");
            String observaciones = leerTexto(datos, "observaciones");

            String errorValidacion = corteCajaService.validarArqueo(efectivoMXN, efectivoUSD, observaciones);
            if (errorValidacion != null) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST, errorValidacion);
                return;
            }

            CorteCaja corte = corteCajaService.realizarCorte(usuarioID, efectivoMXN, efectivoUSD, observaciones);

            JsonObject json = new JsonObject();
            json.addProperty("exito", true);
            json.addProperty("mensaje", "Corte de caja #" + corte.getCorteID() + " registrado correctamente.");
            json.add("corte", gson.toJsonTree(corte));
            response.setStatus(HttpServletResponse.SC_CREATED);
            enviarJSON(response, gson.toJson(json));

        } catch (JsonParseException | IllegalStateException | NumberFormatException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Los datos del corte no tienen un formato válido.");
        } catch (SecurityException e) {
            manejarError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            registrarExcepcion(e);
            manejarError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, MENSAJE_ERROR_BD);
        }
    }

    @Override
    protected void doOptions(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        configurarRespuesta(resp);
        resp.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers", "Content-Type");
        resp.setStatus(HttpServletResponse.SC_OK);
    }

    /** Devuelve null si el campo no viene; lanza NumberFormatException si no es entero. */
    private Integer leerEntero(JsonObject datos, String campo) {
        JsonElement valor = datos.get(campo);
        if (valor == null || valor.isJsonNull()) {
            return null;
        }
        return Integer.valueOf(valor.getAsString().trim());
    }

    /** Devuelve null si el campo no viene, para que el servicio informe el faltante. */
    private BigDecimal leerMonto(JsonObject datos, String campo) {
        JsonElement valor = datos.get(campo);
        if (valor == null || valor.isJsonNull()) {
            return null;
        }
        String texto = valor.getAsString().trim();
        return texto.isEmpty() ? null : new BigDecimal(texto);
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
        System.err.println("ERROR CorteCajaServlet [" + codigo + "]: " + mensaje);
    }

    private void registrarExcepcion(Exception e) {
        System.err.println("ERROR CorteCajaServlet: " + e.getMessage());
        e.printStackTrace();
    }
}
