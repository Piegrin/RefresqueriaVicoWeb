package ByteBuilders.Controladores;

import ByteBuilders.Negocio.UsuarioService;
import ByteBuilders.Entidad.Usuario;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

@WebServlet("/api/usuarios/*")
public class UsuarioServlet extends HttpServlet {
    private final UsuarioService usuarioService = new UsuarioService();
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarCORS(response);
        String pathInfo = request.getPathInfo();

        try {
            if (pathInfo == null || pathInfo.equals("/") || pathInfo.isEmpty()) {
                List<Usuario> usuarios = usuarioService.obtenerTodos();
                enviarJSON(response, HttpServletResponse.SC_OK, gson.toJson(usuarios));
            } else {
                String idStr = pathInfo.replaceFirst("/", "");
                int id = Integer.parseInt(idStr);
                Usuario usuario = usuarioService.obtenerPorID(id);
                if (usuario == null) {
                    manejarError(response, HttpServletResponse.SC_NOT_FOUND, "Usuario no encontrado con ID: " + id);
                    return;
                }
                enviarJSON(response, HttpServletResponse.SC_OK, gson.toJson(usuario));
            }
        } catch (NumberFormatException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "El ID proporcionado no es un número válido.");
        } catch (Exception e) {
            manejarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error interno al consultar usuarios: " + e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarCORS(response);
        try {
            Usuario usuario = gson.fromJson(request.getReader(), Usuario.class);
            if (usuario == null) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "El cuerpo de la petición está vacío o es inválido.");
                return;
            }

            boolean resultado = usuarioService.crearUsuario(usuario);
            if (!resultado) {
                manejarError(response, HttpServletResponse.SC_CONFLICT, "No se pudo crear el usuario: el registro ya existe o genera un conflicto.");
                return;
            }

            JsonObject json = new JsonObject();
            json.addProperty("mensaje", "Usuario creado correctamente");
            enviarJSON(response, HttpServletResponse.SC_CREATED, gson.toJson(json));

        } catch (JsonSyntaxException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "Formato JSON inválido.");
        } catch (IllegalArgumentException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (IllegalStateException e) {
            manejarError(response, HttpServletResponse.SC_CONFLICT, e.getMessage());
        } catch (Exception e) {
            manejarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error interno al crear usuario: " + e.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarCORS(response);
        try {
            Usuario usuario = gson.fromJson(request.getReader(), Usuario.class);
            if (usuario == null) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "El cuerpo de la petición está vacío o es inválido.");
                return;
            }

            boolean resultado = usuarioService.actualizarUsuario(usuario);
            if (!resultado) {
                manejarError(response, HttpServletResponse.SC_CONFLICT, "No se pudo actualizar el usuario: conflicto de datos o usuario inexistente.");
                return;
            }

            JsonObject json = new JsonObject();
            json.addProperty("mensaje", "Usuario actualizado correctamente");
            enviarJSON(response, HttpServletResponse.SC_OK, gson.toJson(json));

        } catch (JsonSyntaxException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "Formato JSON inválido.");
        } catch (IllegalArgumentException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (IllegalStateException e) {
            manejarError(response, HttpServletResponse.SC_CONFLICT, e.getMessage());
        } catch (Exception e) {
            manejarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error interno al actualizar usuario: " + e.getMessage());
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configurarCORS(response);
        String pathInfo = request.getPathInfo();

        try {
            if (pathInfo == null || pathInfo.equals("/") || pathInfo.isEmpty()) {
                manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "ID de usuario requerido para eliminar.");
                return;
            }
            String idStr = pathInfo.replaceFirst("/", "");
            int id = Integer.parseInt(idStr);

            boolean resultado = usuarioService.eliminarUsuario(id);
            if (!resultado) {
                manejarError(response, HttpServletResponse.SC_CONFLICT, "No se pudo eliminar el usuario con ID " + id + " (no existe o tiene registros asociados).");
                return;
            }

            JsonObject json = new JsonObject();
            json.addProperty("mensaje", "Usuario eliminado correctamente");
            enviarJSON(response, HttpServletResponse.SC_OK, gson.toJson(json));

        } catch (NumberFormatException e) {
            manejarError(response, HttpServletResponse.SC_BAD_REQUEST, "El ID proporcionado no es un número válido.");
        } catch (IllegalStateException e) {
            manejarError(response, HttpServletResponse.SC_CONFLICT, e.getMessage());
        } catch (Exception e) {
            manejarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error interno al eliminar usuario: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        configurarCORS(resp);
        resp.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        resp.setHeader("Access-Control-Allow-Headers", "Content-Type");
        resp.setStatus(HttpServletResponse.SC_OK);
    }

    private void configurarCORS(HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
    }

    private void enviarJSON(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        try (PrintWriter out = response.getWriter()) {
            out.print(json);
            out.flush();
        }
    }

    private void manejarError(HttpServletResponse response, int codigo, String mensaje) throws IOException {
        JsonObject errorJson = new JsonObject();
        errorJson.addProperty("status", codigo);
        errorJson.addProperty("mensaje", mensaje);

        System.err.println("ERROR [" + codigo + "]: " + mensaje);
        enviarJSON(response, codigo, gson.toJson(errorJson));
    }
}
