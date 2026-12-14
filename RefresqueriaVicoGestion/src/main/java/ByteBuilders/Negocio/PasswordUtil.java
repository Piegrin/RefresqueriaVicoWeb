package ByteBuilders.Negocio;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Utilidad de hash y verificacion segura de contraseñas con PBKDF2WithHmacSHA256.
 */
public final class PasswordUtil {

    private static final String ALGORITMO = "PBKDF2WithHmacSHA256";
    private static final String PREFIJO = "pbkdf2";
    private static final int ITERACIONES = 65536;
    private static final int LONGITUD_CLAVE_BITS = 256;
    private static final int LONGITUD_SAL_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /**
     * Indica si el valor almacenado ya tiene formato de hash PBKDF2 generado por esta clase.
     */
    public static boolean esHash(String valor) {
        if (valor == null) {
            return false;
        }
        String[] partes = valor.split("\\$");
        return partes.length == 4 && PREFIJO.equals(partes[0]);
    }

    /**
     * Genera un hash PBKDF2WithHmacSHA256 con sal aleatoria por usuario.
     */
    public static String generarHash(String contrasenaPlana) {
        if (contrasenaPlana == null || contrasenaPlana.trim().isEmpty()) {
            throw new IllegalArgumentException("La contrasena no puede estar vacia.");
        }
        byte[] sal = new byte[LONGITUD_SAL_BYTES];
        RANDOM.nextBytes(sal);
        byte[] hash = derivar(contrasenaPlana.toCharArray(), sal, ITERACIONES, LONGITUD_CLAVE_BITS);
        Base64.Encoder enc = Base64.getEncoder();
        return PREFIJO + "$" + ITERACIONES + "$" + enc.encodeToString(sal) + "$" + enc.encodeToString(hash);
    }

    /**
     * Verifica una contrasena en texto plano contra PBKDF2, SHA-256 legado o texto plano en tiempo constante.
     */
    public static boolean verificar(String contrasenaPlana, String almacenado) {
        if (contrasenaPlana == null || almacenado == null || almacenado.isEmpty()) {
            return false;
        }
        if (!esHash(almacenado)) {
            if (almacenado.startsWith("sha256$")) {
                return verificarSha256Legado(contrasenaPlana, almacenado);
            }
            return MessageDigest.isEqual(
                    contrasenaPlana.getBytes(StandardCharsets.UTF_8),
                    almacenado.getBytes(StandardCharsets.UTF_8)
            );
        }
        try {
            String[] partes = almacenado.split("\\$");
            int iteraciones = Integer.parseInt(partes[1]);
            byte[] sal = Base64.getDecoder().decode(partes[2]);
            byte[] hashEsperado = Base64.getDecoder().decode(partes[3]);
            byte[] hashCalculado = derivar(contrasenaPlana.toCharArray(), sal, iteraciones, hashEsperado.length * 8);
            return MessageDigest.isEqual(hashCalculado, hashEsperado);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean verificarSha256Legado(String contrasenaPlana, String almacenado) {
        String[] partes = almacenado.split("\\$");
        if (partes.length != 3) {
            return false;
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((partes[1] + ":" + contrasenaPlana).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >>> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return MessageDigest.isEqual(
                    hex.toString().getBytes(StandardCharsets.UTF_8),
                    partes[2].toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    private static byte[] derivar(char[] contrasena, byte[] sal, int iteraciones, int bits) {
        PBEKeySpec spec = new PBEKeySpec(contrasena, sal, iteraciones, bits);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITMO);
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Error al derivar hash de contrasena.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
