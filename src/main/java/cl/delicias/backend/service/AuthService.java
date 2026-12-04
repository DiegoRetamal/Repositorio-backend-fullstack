package cl.delicias.backend.service;

import cl.delicias.backend.dto.AuthResponse;
import cl.delicias.backend.dto.LoginRequest;
import cl.delicias.backend.dto.RegistroRequest;
import cl.delicias.backend.dto.UsuarioResponse;
import cl.delicias.backend.exception.CredencialesInvalidasException;
import cl.delicias.backend.exception.CuentaBloqueadaException;
import cl.delicias.backend.exception.ReglaNegocioException;
import cl.delicias.backend.model.RefreshToken;
import cl.delicias.backend.model.Rol;
import cl.delicias.backend.model.Usuario;
import cl.delicias.backend.repository.RefreshTokenRepository;
import cl.delicias.backend.repository.UsuarioRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String MSG_CREDENCIALES = "Correo o contraseña incorrectos";

    private final UsuarioRepository usuarios;
    private final RefreshTokenRepository refreshTokens;
    private final TokenService tokens;
    private final PasswordEncoder encoder;
    private final int maxIntentos;
    private final long bloqueoMinutos;
    /** Hash de relleno: se compara aunque el correo no exista, para que ambos casos tarden lo mismo. */
    private final String hashRelleno;

    public AuthService(UsuarioRepository usuarios, RefreshTokenRepository refreshTokens, TokenService tokens,
                       PasswordEncoder encoder,
                       @Value("${app.security.max-intentos}") int maxIntentos,
                       @Value("${app.security.bloqueo-minutos}") long bloqueoMinutos) {
        this.usuarios = usuarios;
        this.refreshTokens = refreshTokens;
        this.tokens = tokens;
        this.encoder = encoder;
        this.maxIntentos = maxIntentos;
        this.bloqueoMinutos = bloqueoMinutos;
        this.hashRelleno = encoder.encode("relleno-anti-timing");
    }

    /** El registro público siempre crea usuarios con rol CLIENTE (nunca ADMIN). */
    @Transactional
    public AuthResponse registrar(RegistroRequest req) {
        String email = req.email().trim().toLowerCase();
        if (usuarios.existsByEmailIgnoreCase(email)) {
            throw new ReglaNegocioException("Ya existe una cuenta con ese correo");
        }
        Usuario usuario = usuarios.save(new Usuario(req.nombre().trim(), email, encoder.encode(req.password()), Rol.CLIENTE));
        return emitir(usuario);
    }

    /**
     * Sin @Transactional a propósito: los contadores de intentos fallidos deben guardarse
     * aunque el método termine lanzando una excepción (si no, el rollback los borraría).
     */
    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        Usuario usuario = usuarios.findByEmailIgnoreCase(email).orElse(null);

        if (usuario == null) {
            encoder.matches(req.password(), hashRelleno);
            throw new CredencialesInvalidasException(MSG_CREDENCIALES);
        }

        LocalDateTime ahora = LocalDateTime.now();
        if (usuario.getBloqueadoHasta() != null && usuario.getBloqueadoHasta().isAfter(ahora)) {
            throw new CuentaBloqueadaException(
                    "Cuenta bloqueada temporalmente por demasiados intentos fallidos. Intenta más tarde");
        }

        boolean passwordOk = encoder.matches(req.password(), usuario.getPasswordHash());
        if (!passwordOk || !usuario.isActivo()) {
            registrarFallo(usuario, ahora);
            throw new CredencialesInvalidasException(MSG_CREDENCIALES);
        }

        if (usuario.getIntentosFallidos() > 0 || usuario.getBloqueadoHasta() != null) {
            usuario.setIntentosFallidos(0);
            usuario.setBloqueadoHasta(null);
            usuarios.save(usuario);
        }
        return emitir(usuario);
    }

    /**
     * Renovación con rotación: el refresh token usado queda revocado y se entrega un par nuevo.
     * Si llega un refresh token ya usado/revocado se asume robo y se revocan TODAS las sesiones del usuario.
     * noRollbackFor: esa revocación masiva debe confirmarse aunque se lance la excepción.
     */
    @Transactional(noRollbackFor = CredencialesInvalidasException.class)
    public AuthResponse refrescar(String refreshToken) {
        Jwt jwt = tokens.validarRefresh(refreshToken);
        RefreshToken guardado = refreshTokens.findByJti(jwt.getId())
                .orElseThrow(() -> new CredencialesInvalidasException("Refresh token inválido o expirado"));

        Usuario usuario = guardado.getUsuario();
        if (guardado.isRevocado()) {
            refreshTokens.revocarTodosDelUsuario(usuario.getId());
            throw new CredencialesInvalidasException("Refresh token inválido o expirado");
        }
        if (!String.valueOf(usuario.getId()).equals(jwt.getSubject())
                || guardado.getExpiraEn().isBefore(Instant.now())
                || !usuario.isActivo()) {
            throw new CredencialesInvalidasException("Refresh token inválido o expirado");
        }

        guardado.setRevocado(true);
        refreshTokens.save(guardado);
        return emitir(usuario); // el nuevo access token toma el rol vigente en la BD
    }

    /** Cierra sesión revocando el refresh token. Es idempotente: un token inválido se ignora. */
    @Transactional
    public void cerrarSesion(String refreshToken) {
        try {
            Jwt jwt = tokens.validarRefresh(refreshToken);
            refreshTokens.findByJti(jwt.getId()).ifPresent(rt -> {
                rt.setRevocado(true);
                refreshTokens.save(rt);
            });
        } catch (CredencialesInvalidasException ignorado) {
            // nada que revocar
        }
    }

    @Transactional(readOnly = true)
    public UsuarioResponse perfil(Long usuarioId) {
        Usuario usuario = usuarios.findById(usuarioId)
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new CredencialesInvalidasException("Sesión inválida"));
        return UsuarioResponse.of(usuario);
    }

    private AuthResponse emitir(Usuario usuario) {
        return new AuthResponse(tokens.crearAccessToken(usuario), tokens.crearRefreshToken(usuario),
                "Bearer", tokens.segundosAccessToken(), UsuarioResponse.of(usuario));
    }

    private void registrarFallo(Usuario usuario, LocalDateTime ahora) {
        int intentos = usuario.getIntentosFallidos() + 1;
        if (intentos >= maxIntentos) {
            usuario.setBloqueadoHasta(ahora.plusMinutes(bloqueoMinutos));
            intentos = 0;
        }
        usuario.setIntentosFallidos(intentos);
        usuarios.save(usuario);
    }
}
