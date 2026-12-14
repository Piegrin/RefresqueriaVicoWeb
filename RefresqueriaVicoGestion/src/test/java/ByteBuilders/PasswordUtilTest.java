package ByteBuilders;

import ByteBuilders.Negocio.PasswordUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas unitarias para PasswordUtil (hash PBKDF2, sal aleatoria y compatibilidad heredada).
 */
class PasswordUtilTest {

    @Test
    void generarHashUsaFormatoPbkdf2YSalUnica() {
        String hash1 = PasswordUtil.generarHash("Vico2026!");
        String hash2 = PasswordUtil.generarHash("Vico2026!");

        assertTrue(PasswordUtil.esHash(hash1));
        assertTrue(PasswordUtil.esHash(hash2));
        assertNotEquals(hash1, hash2);
        assertEquals(4, hash1.split("\\$").length);
    }

    @Test
    void verificarAceptaContrasenaCorrectaYRechazaIncorrecta() {
        String hash = PasswordUtil.generarHash("MiClaveSegura123");

        assertTrue(PasswordUtil.verificar("MiClaveSegura123", hash));
        assertFalse(PasswordUtil.verificar("OtraClave", hash));
        assertFalse(PasswordUtil.verificar(null, hash));
    }

    @Test
    void verificarSoportaHashSha256LegadoYTextoPlanoSinBloquearCuentas() {
        String shaLegado = "sha256$6010fcb168dcd044698e5889e78fd3b2$f3b52eefa58e8e7b36bf25f6969daef522faa8c8016250955c787273952ec6b4";
        assertFalse(PasswordUtil.esHash(shaLegado));
        assertTrue(PasswordUtil.verificar("1234", shaLegado));
        assertFalse(PasswordUtil.verificar("incorrecta", shaLegado));

        assertFalse(PasswordUtil.esHash("admin123"));
        assertTrue(PasswordUtil.verificar("admin123", "admin123"));
        assertFalse(PasswordUtil.verificar("admin124", "admin123"));
    }

    @Test
    void generarHashRechazaContrasenaVaciaONula() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.generarHash(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.generarHash("   "));
    }
}
