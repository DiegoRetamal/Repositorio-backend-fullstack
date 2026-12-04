package cl.delicias.backend.security;

import cl.delicias.backend.config.JwtConfig;
import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

/** Lectura de los datos del usuario autenticado a partir de su JWT (ya verificado por Spring Security). */
public final class JwtUtil {

    private JwtUtil() {
    }

    public static Long usuarioId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    public static boolean esAdmin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList(JwtConfig.CLAIM_ROLES);
        return roles != null && roles.contains("ADMIN");
    }
}
