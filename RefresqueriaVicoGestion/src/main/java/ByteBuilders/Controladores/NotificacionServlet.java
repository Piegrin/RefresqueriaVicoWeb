package ByteBuilders.Controladores;
import ByteBuilders.Entidad.Notificacion;
import ByteBuilders.Persistencia.NotificacionDAO;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

@WebServlet(urlPatterns = {"/api/notificaciones", "/api/notificaciones/*"})
public class NotificacionServlet extends HttpServlet {
    private final NotificacionDAO notificacionDAO = new NotificacionDAO();
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarCORS(response);
        try{
        notificacionDAO.generarAlertasStockBajo(5);
        List<Notificacion> notificaciones = notificacionDAO.obtenerNoLeidas();
        response.setStatus(HttpServletResponse.SC_OK);
        enviarJSON(response, gson.toJson(notificaciones));
    } catch (Exception e) {
        manejarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Error al consultar notificaciones: " + e.getMessage());
    }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String pathInfo = request.getPathInfo(); // Esperado: /{id}/leida

        if (pathInfo == null) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Ruta invalida. Use PUT /api/notificaciones/{id}/leida");
            return;
        }

        String[] partes = pathInfo.split("/");
        if (partes.length != 3 || !"leida".equals(partes[2])) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Ruta invalida. Use PUT /api/notificaciones/{id}/leida");
            return;
        }

        int notificacionID;
        try {
            notificacionID = Integer.parseInt(partes[1]);
            if (notificacionID <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "El ID de la notificacion debe ser un numero entero positivo");
            return;
        }

        try {
            boolean actualizado = notificacionDAO.marcarLeida(notificacionID);
            if (!actualizado) {
                manejarError(response, HttpServletResponse.SC_NOT_FOUND, "Notificacion no encontrada");
                return;
            }

            response.setStatus(HttpServletResponse.SC_OK);
            JsonObject resultado = new JsonObject();
            resultado.addProperty("exito", true);
            resultado.addProperty("mensaje", "Notificacion marcada como leida");
            enviarJSON(response, gson.toJson(resultado));
        } catch (Exception e) {
            manejarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Error al actualizar notificacion: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarCORS(response);
        response.setHeader("Access-Control-Allow-Methods", "GET, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type");
        response.setStatus(HttpServletResponse.SC_OK);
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
        JsonObject error = new JsonObject();
        error.addProperty("exito", false);
        error.addProperty("mensaje", mensaje);
        enviarJSON(response, gson.toJson(error));
        System.err.println("ERROR NotificacionServlet [" + codigo + "]: " + mensaje);
    }
}
