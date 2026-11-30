package co.edu.icesi.ami.distributed.cod;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * C7 Gestión de Identidad. Emite y valida tokens firmados con HMAC-SHA256 (mismo principio de un JWT:
 * payload + firma; sin librerías extra). Usuarios de demostración: operador1..operador30 (cada uno con
 * un circuito MT-01..MT-04, como los 30 ingenieros del COD) y supervisor (todos los circuitos).
 * Contraseña de demostración: "ami2026".
 */
@Service
@Profile("cod")
public class TokenService {

    public record Usuario(String nombre, String rol, Set<String> circuitos) {
    }

    private static final String DEMO_PASSWORD = "ami2026";

    private final byte[] secret;
    private final long ttlMs;
    private final Map<String, Usuario> usuarios = new LinkedHashMap<>();

    public TokenService(@Value("${ami.jwt.secret}") String secret, @Value("${ami.jwt.ttl-minutes:480}") long ttlMinutes) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttlMs = ttlMinutes * 60_000;
        for (int i = 1; i <= 30; i++) {
            String circuito = String.format("MT-%02d", (i - 1) % 4 + 1);
            usuarios.put("operador" + i, new Usuario("operador" + i, "OPERADOR", Set.of(circuito)));
        }
        usuarios.put("supervisor", new Usuario("supervisor", "SUPERVISOR", Set.of("MT-01", "MT-02", "MT-03", "MT-04")));
    }

    /** @return token, o null si las credenciales no son válidas */
    public String login(String usuario, String clave) {
        Usuario u = usuarios.get(usuario);
        if (u == null || !MessageDigest.isEqual(DEMO_PASSWORD.getBytes(StandardCharsets.UTF_8),
                String.valueOf(clave).getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        String payload = u.nombre() + "|" + u.rol() + "|" + String.join(",", u.circuitos()) + "|"
                + (System.currentTimeMillis() + ttlMs);
        String p = b64(payload.getBytes(StandardCharsets.UTF_8));
        return p + "." + b64(sign(p));
    }

    /** @return el usuario del token, o null si la firma no coincide o expiró */
    public Usuario validate(String token) {
        if (token == null) {
            return null;
        }
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        int dot = token.indexOf('.');
        if (dot < 0) {
            return null;
        }
        String p = token.substring(0, dot);
        byte[] sig = Base64.getUrlDecoder().decode(token.substring(dot + 1));
        if (!MessageDigest.isEqual(sig, sign(p))) {
            return null;
        }
        String[] f = new String(Base64.getUrlDecoder().decode(p), StandardCharsets.UTF_8).split("\\|");
        if (f.length < 4 || Long.parseLong(f[3]) < System.currentTimeMillis()) {
            return null;
        }
        return new Usuario(f[0], f[1], Set.of(f[2].split(",")));
    }

    private byte[] sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}
