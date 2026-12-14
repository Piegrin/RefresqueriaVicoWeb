package ByteBuilders.Controladores;

import ByteBuilders.Negocio.UsuarioService;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * Filtro de autenticacion, autorizacion por rol y CORS local para todos los endpoints /api/*.
 */
@WebFilter("/api/*")
public class AuthFilter implements Filter {

    public static final String ATTR_USUARIO_ID = "usuarioID";
    public static final String ATTR_ROL = "rol";
    public static final String ATTR_NOMBRE = "nombre";

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        try {
            int migradas = new UsuarioService().migrarContrasenasPendientes();
            if (migradas > 0) {
                System.out.println("AuthFilter: migradas " + migradas + " contrasenas a PBKDF2.");
            }
        } catch (Exception e) {
            System.err.println("AuthFilter: no se pudo ejecutar la migracion inicial de contrasenas.");
        }
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        aplicarCorsLocal(request, response);
        String metodo = request.getMethod() == null ? "GET" : request.getMethod().toUpperCase();
        if ("OPTIONS".equals(metodo)) {
            response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            response.setHeader("Access-Control-Allow-Headers", "Content-Type");
            response.setStatus(HttpServletResponse.SC_OK);
            return;
        }

        String ruta = obtenerRutaRelativa(request);
        if (esRutaPublica(ruta, metodo)) {
            chain.doFilter(req, res);
            return;
        }

        HttpSession session = request.getSession(false);
        Integer usuarioID = session == null ? null : (Integer) session.getAttribute(ATTR_USUARIO_ID);
        String rol = session == null ? null : (String) session.getAttribute(ATTR_ROL);

        if (usuarioID == null || rol == null || rol.trim().isEmpty()) {
            escribirErrorJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Sesion requerida. Inicia sesion para continuar.");
            return;
        }

        if (!tienePermiso(ruta, metodo, rol, usuarioID)) {
            escribirErrorJson(response, HttpServletResponse.SC_FORBIDDEN,
                    "Acceso denegado para tu rol.");
            return;
        }

        chain.doFilter(req, res);
    }

    @Override
    public void destroy() {
    }

    private String obtenerRutaRelativa(HttpServletRequest request) {
        String contextPath = request.getContextPath() == null ? "" : request.getContextPath();
        String uri = request.getRequestURI() == null ? "" : request.getRequestURI();
        String ruta = uri.startsWith(contextPath) ? uri.substring(contextPath.length()) : uri;
        if (ruta.length() > 1 && ruta.endsWith("/")) {
            ruta = ruta.substring(0, ruta.length() - 1);
        }
        return ruta;
    }

    private boolean esRutaPublica(String ruta, String metodo) {
        if ("POST".equals(metodo) && ("/api/login".equals(ruta) || "/api/logout".equals(ruta))) {
            return true;
        }
        if ("GET".equals(metodo) && "/api/sesion".equals(ruta)) {
            return true;
        }
        if ("POST".equals(metodo) && "/api/usuarios".equals(ruta)) {
            return true;
        }
        if ("GET".equals(metodo) && (coincidePrefijo(ruta, "/api/productos") || coincidePrefijo(ruta, "/api/categorias"))) {
            return true;
        }
        return false;
    }

    private boolean tienePermiso(String ruta, String metodo, String rol, int usuarioID) {
        boolean esAdmin = "Administrador".equalsIgnoreCase(rol);
        boolean esEmpleado = "Empleado".equalsIgnoreCase(rol);

        if (coincidePrefijo(ruta, "/api/cortecaja") || coincidePrefijo(ruta, "/api/notificaciones")) {
            return esAdmin;
        }
        if (coincidePrefijo(ruta, "/api/ventas")) {
            return esAdmin || esEmpleado;
        }
        if (coincidePrefijo(ruta, "/api/productos") || coincidePrefijo(ruta, "/api/categorias")) {
            return esAdmin;
        }
        if (coincidePrefijo(ruta, "/api/usuarios")) {
            if (esAdmin) {
                return true;
            }
            if ("PUT".equals(metodo) && "/api/usuarios".equals(ruta)) {
                return true;
            }
            if ("GET".equals(metodo) && ruta.startsWith("/api/usuarios/")) {
                return coincideIdPropio(ruta.substring("/api/usuarios/".length()), usuarioID);
            }
            return false;
        }
        return true;
    }

    private boolean coincidePrefijo(String ruta, String base) {
        return ruta.equals(base) || ruta.startsWith(base + "/");
    }

    private boolean coincideIdPropio(String segmentoId, int usuarioID) {
        try {
            return Integer.parseInt(segmentoId) == usuarioID;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private void aplicarCorsLocal(HttpServletRequest request, HttpServletResponse response) {
        String origin = request.getHeader("Origin");
        if (origin != null && (origin.startsWith("http://localhost") || origin.startsWith("http://127.0.0.1"))) {
            response.setHeader("Access-Control-Allow-Origin", origin);
            response.setHeader("Vary", "Origin");
            response.setHeader("Access-Control-Allow-Credentials", "true");
        }
    }

    private void escribirErrorJson(HttpServletResponse response, int codigo, String mensaje) throws IOException {
        response.setStatus(codigo);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        try (PrintWriter out = response.getWriter()) {
            out.print("{\"exito\":false,\"mensaje\":\"" + mensaje + "\"}");
            out.flush();
        }
    }
}
