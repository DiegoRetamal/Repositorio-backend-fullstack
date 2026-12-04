package cl.delicias.backend.service;

import cl.delicias.backend.config.JwtConfig;
import cl.delicias.backend.exception.CredencialesInvalidasException;
import cl.delicias.backend.model.RefreshToken;
import cl.delicias.backend.model.Usuario;
import cl.delicias.backend.repository.RefreshTokenRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Genera y valida los dos tokens:
 *  - access  (15 min por defecto): lleva id, email y roles; es el que se envía en cada petición.
 *  - refresh (7 días por defecto): solo sirve para pedir un nuevo par en /api/auth/refresh; se registra en la BD
 *    para poder revocarlo.
 */
@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final JwtDecoder refreshDecoder;
    private final RefreshTokenRepository refreshTokens;
    private final String issuer;
    private final long accessMinutes;
    private final long refreshDays;

    public TokenService(JwtEncoder encoder, SecretKey jwtSecretKey, RefreshTokenRepository refreshTokens,
                        @Value("${app.jwt.issuer}") String issuer,
                        @Value("${app.jwt.access-minutes}") long accessMinutes,
                        @Value("${app.jwt.refresh-days}") long refreshDays) {
        this.encoder = encoder;
        this.refreshTokens = refreshTokens;
        this.issuer = issuer;
        this.accessMinutes = accessMinutes;
        this.refreshDays = refreshDays;

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        OAuth2TokenValidator<Jwt> validador = JwtConfig.validador(issuer, JwtConfig.TIPO_REFRESH);
        decoder.setJwtValidator(validador);
        this.refreshDecoder = decoder;
    }

    public long segundosAccessToken() {
        return accessMinutes * 60;
    }

    public String crearAccessToken(Usuario usuario) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(ahora)
                .expiresAt(ahora.plus(accessMinutes, ChronoUnit.MINUTES))
                .id(UUID.randomUUID().toString())
                .claim(JwtConfig.CLAIM_TIPO, JwtConfig.TIPO_ACCESS)
                .claim(JwtConfig.CLAIM_ROLES, List.of(usuario.getRol().name()))
                .claim("email", usuario.getEmail())
                .build();
        return firmar(claims);
    }

    @Transactional
    public String crearRefreshToken(Usuario usuario) {
        Instant ahora = Instant.now();
        refreshTokens.eliminarExpirados(ahora); // limpieza oportunista de tokens vencidos

        String jti = UUID.randomUUID().toString();
        Instant expira = ahora.plus(refreshDays, ChronoUnit.DAYS);
        refreshTokens.save(new RefreshToken(jti, usuario, expira));

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(ahora)
                .expiresAt(expira)
                .id(jti)
                .claim(JwtConfig.CLAIM_TIPO, JwtConfig.TIPO_REFRESH)
                .build();
        return firmar(claims);
    }

    /** Verifica firma, expiración, emisor y que sea de tipo "refresh". */
    public Jwt validarRefresh(String token) {
        try {
            return refreshDecoder.decode(token);
        } catch (JwtException e) {
            throw new CredencialesInvalidasException("Refresh token inválido o expirado");
        }
    }

    private String firmar(JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
