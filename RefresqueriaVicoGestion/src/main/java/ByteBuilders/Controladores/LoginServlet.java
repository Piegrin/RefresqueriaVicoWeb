package ByteBuilders.Controladores;

import ByteBuilders.Negocio.UsuarioService;
import ByteBuilders.Entidad.Usuario;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.io.PrintWriter;

@WebServlet(urlPatterns = {"/api/login", "/api/logout", "/api/sesion"})
public class LoginServlet extends HttpServlet {
    private static final int TIMEOUT_SESION_SEGUNDOS = 1800;
    private final UsuarioService usuarioService = new UsuarioService();
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarRespuestaJson(response);
        HttpSession session = request.getSession(false);
        Integer usuarioID = session == null ? null : (Integer) session.getAttribute(AuthFilter.ATTR_USUARIO_ID);
        String rol = session == null ? null : (String) session.getAttribute(AuthFilter.ATTR_ROL);
        String nombre = session == null ? null : (String) session.getAttribute(AuthFilter.ATTR_NOMBRE);
        if (usuarioID == null || rol == null) {
            manejarError(response, HttpServletResponse.SC_UNAUTHORIZED, "No hay sesion activa");
            return;
        }
        response.setStatus(HttpServletResponse.SC_OK);
        JsonObject json = new JsonObject();
        json.addProperty("exito", true);
        json.addProperty("usuarioID", usuarioID);
        json.addProperty("nombre", nombre);
        json.addProperty("rol", rol);
        enviarJSON(response, gson.toJson(json));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarRespuestaJson(response);
        String ruta = obtenerRuta(request);
        if ("/api/logout".equals(ruta)) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            response.setStatus(HttpServletResponse.SC_OK);
            JsonObject json = new JsonObject();
            json.addProperty("exito", true);
            json.addProperty("mensaje", "Sesion cerrada correctamente");
            enviarJSON(response, gson.toJson(json));
            return;
        }

        try {
            JsonObject credenciales = gson.fromJson(request.getReader(), JsonObject.class);
            if (credenciales == null) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "Solicitud de inicio de sesion vacia");
                return;
            }

            String identificador = "";
            if (credenciales.has("identificador") && !credenciales.get("identificador").isJsonNull()) {
                identificador = credenciales.get("identificador").getAsString();
            } else if (credenciales.has("correo") && !credenciales.get("correo").isJsonNull()) {
                identificador = credenciales.get("correo").getAsString();
            }
            String contrasena = (credenciales.has("contrasena") && !credenciales.get("contrasena").isJsonNull())
                    ? credenciales.get("contrasena").getAsString()
                    : "";

            String errorValidacion = usuarioService.validarCredencialesEntrada(identificador, contrasena);
            if (errorValidacion != null) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST, errorValidacion);
                return;
            }

            Usuario usuario = usuarioService.iniciarSesion(identificador, contrasena);
            if (usuario != null) {
                HttpSession sesionAnterior = request.getSession(false);
                if (sesionAnterior != null) {
                    sesionAnterior.invalidate();
                }
                String nombreRol = (usuario.getRol() != null && usuario.getRol().getNombreRol() != null)
                        ? usuario.getRol().getNombreRol()
                        : "Cliente";
                int rolID = (usuario.getRol() != null) ? usuario.getRol().getRolID() : 3;

                HttpSession nuevaSesion = request.getSession(true);
                nuevaSesion.setMaxInactiveInterval(TIMEOUT_SESION_SEGUNDOS);
                nuevaSesion.setAttribute(AuthFilter.ATTR_USUARIO_ID, usuario.getUsuarioID());
                nuevaSesion.setAttribute(AuthFilter.ATTR_ROL, nombreRol);
                nuevaSesion.setAttribute(AuthFilter.ATTR_NOMBRE, usuario.getNombre());

                response.setStatus(HttpServletResponse.SC_OK);
                JsonObject json = new JsonObject();
                json.addProperty("exito", true);
                json.addProperty("mensaje", "Bienvenido " + usuario.getNombre());
                json.addProperty("usuarioID", usuario.getUsuarioID());
                json.addProperty("nombre", usuario.getNombre());
                json.addProperty("correo", usuario.getCorreo());
                json.addProperty("rolID", rolID);
                json.addProperty("rol", nombreRol);
                enviarJSON(response, gson.toJson(json));
            } else {
                manejarError(response, HttpServletResponse.SC_UNAUTHORIZED, "Credenciales invalidas");
            }
        } catch (Exception e) {
            System.err.println("ERROR LoginServlet: " + e.getMessage());
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "Error al procesar el inicio de sesion");
        }
    }

    @Override
    protected void doOptions(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        configurarRespuestaJson(resp);
        resp.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers", "Content-Type");
        resp.setStatus(HttpServletResponse.SC_OK);
    }

    private String obtenerRuta(HttpServletRequest request) {
        String contextPath = request.getContextPath() == null ? "" : request.getContextPath();
        String uri = request.getRequestURI() == null ? "" : request.getRequestURI();
        return uri.startsWith(contextPath) ? uri.substring(contextPath.length()) : uri;
    }

    private void configurarRespuestaJson(HttpServletResponse response) {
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
        JsonObject errorJson = new JsonObject();
        errorJson.addProperty("exito", false);
        errorJson.addProperty("mensaje", mensaje);
        enviarJSON(response, gson.toJson(errorJson));
        System.err.println("ERROR LoginServlet [" + codigo + "]: " + mensaje);
    }
}
