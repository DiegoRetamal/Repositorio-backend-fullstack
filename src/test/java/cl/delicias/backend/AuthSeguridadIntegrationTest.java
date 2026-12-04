package cl.delicias.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cl.delicias.backend.model.Rol;
import cl.delicias.backend.model.Usuario;
import cl.delicias.backend.repository.ClienteRepository;
import cl.delicias.backend.repository.DetallePedidoRepository;
import cl.delicias.backend.repository.PedidoRepository;
import cl.delicias.backend.repository.PizzaRepository;
import cl.delicias.backend.repository.RefreshTokenRepository;
import cl.delicias.backend.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
class AuthSeguridadIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired UsuarioRepository usuarios;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired PedidoRepository pedidos;
    @Autowired DetallePedidoRepository detalles;
    @Autowired ClienteRepository clientes;
    @Autowired PizzaRepository pizzas;

    TestAuth auth;

    @BeforeEach
    void limpiar() {
        refreshTokens.deleteAll();
        detalles.deleteAll();
        pedidos.deleteAll();
        clientes.deleteAll();
        usuarios.deleteAll();
        pizzas.deleteAll();
        auth = new TestAuth(mvc, usuarios, encoder, json);
    }

    // ------------------------------------------------------------------ helpers
    private JsonNode postJson(String url, String body) throws Exception {
        return json.readTree(mvc.perform(MockMvcRequestBuilders.post(url)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString());
    }

    private String loginBody(String email, String pass) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + pass + "\"}";
    }

    private String tokenConClaims(JwtEncoder enc, Instant emision, Instant expira, String tipo) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("delicias-backend").subject("1")
                .issuedAt(emision).expiresAt(expira)
                .claim("tipo", tipo).claim("roles", List.of("ADMIN")).build();
        return enc.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    // ------------------------------------------------------------------ registro y login
    @Test
    void registro_creaCliente_devuelveTokens_yNuncaElHash() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana\",\"email\":\"ana@correo.cl\",\"password\":\"Pizza1234\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.usuario.passwordHash").doesNotExist());

        Usuario guardado = usuarios.findByEmailIgnoreCase("ana@correo.cl").orElseThrow();
        org.junit.jupiter.api.Assertions.assertNotEquals("Pizza1234", guardado.getPasswordHash());
        org.junit.jupiter.api.Assertions.assertTrue(guardado.getPasswordHash().startsWith("$2"), "debe ser un hash BCrypt");
    }

    @Test
    void registro_rechazaClaveDebil_yCorreoDuplicado() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana\",\"email\":\"ana@correo.cl\",\"password\":\"corta\"}"))
                .andExpect(status().isBadRequest());

        String body = "{\"nombre\":\"Ana\",\"email\":\"ana@correo.cl\",\"password\":\"Pizza1234\"}";
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
    }

    @Test
    void login_incorrecto_da401ConMensajeGenerico() throws Exception {
        auth.cliente("ana@correo.cl");
        String claveMala = loginBody("ana@correo.cl", "otraClave1");
        String correoInexistente = loginBody("nadie@correo.cl", "Pizza1234");

        String m1 = mvc.perform(MockMvcRequestBuilders.post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(claveMala))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String m2 = mvc.perform(MockMvcRequestBuilders.post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(correoInexistente))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        // mismo mensaje: no se revela si el correo existe
        org.junit.jupiter.api.Assertions.assertEquals(json.readTree(m1).get("message"), json.readTree(m2).get("message"));
    }

    @Test
    void cuentaSeBloqueaTrasCincoIntentosFallidos() throws Exception {
        auth.cliente("ana@correo.cl");
        for (int i = 0; i < 5; i++) {
            mvc.perform(MockMvcRequestBuilders.post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON).content(loginBody("ana@correo.cl", "incorrecta1")))
                    .andExpect(status().isUnauthorized());
        }
        // aunque ahora la clave sea correcta, la cuenta está bloqueada (423)
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(loginBody("ana@correo.cl", TestAuth.PASSWORD)))
                .andExpect(status().isLocked());
    }

    // ------------------------------------------------------------------ verificación de tokens
    @Test
    void me_conToken_ok_sinToken_401() throws Exception {
        String token = auth.cliente("ana@correo.cl");
        mvc.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@correo.cl"))
                .andExpect(jsonPath("$.rol").value("CLIENTE"));
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenConFirmaAlterada_da401() throws Exception {
        String t1 = auth.cliente("ana@correo.cl").substring(7);
        String t2 = auth.cliente("ana@correo.cl").substring(7);
        String[] p1 = t1.split("\\.");
        String[] p2 = t2.split("\\.");
        String falsificado = p1[0] + "." + p1[1] + "." + p2[2]; // firma de otro token
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + falsificado))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer basura.que.no.es.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenExpirado_da401() throws Exception {
        Instant hace2h = Instant.now().minus(2, ChronoUnit.HOURS);
        String expirado = tokenConClaims(jwtEncoder, hace2h, hace2h.plus(15, ChronoUnit.MINUTES), "access");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expirado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenFirmadoConOtraClave_da401() throws Exception {
        JwtEncoder otro = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(
                new SecretKeySpec("otra-clave-distinta-0123456789-abcdefgh".getBytes(), "HmacSHA256")));
        String falso = tokenConClaims(otro, Instant.now(), Instant.now().plus(10, ChronoUnit.MINUTES), "access");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + falso))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshToken_noSirveComoAccessToken_yViceversa() throws Exception {
        JsonNode sesion = auth.login("ana@correo.cl", Rol.CLIENTE);
        String access = sesion.get("accessToken").asText();
        String refresh = sesion.get("refreshToken").asText();

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + refresh))
                .andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"" + access + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ renovación
    @Test
    void refresh_rotaTokens_yDetectaReutilizacion() throws Exception {
        JsonNode s1 = auth.login("ana@correo.cl", Rol.CLIENTE);
        String refresh1 = s1.get("refreshToken").asText();

        JsonNode s2 = postJson("/api/auth/refresh", "{\"refreshToken\":\"" + refresh1 + "\"}");
        String refresh2 = s2.get("refreshToken").asText();
        org.junit.jupiter.api.Assertions.assertNotEquals(refresh1, refresh2);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + s2.get("accessToken").asText()))
                .andExpect(status().isOk());

        // reutilizar el refresh ya usado: 401 y además se revocan TODAS las sesiones del usuario
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"" + refresh1 + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"" + refresh2 + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_revocaElRefreshToken() throws Exception {
        String refresh = auth.login("ana@correo.cl", Rol.CLIENTE).get("refreshToken").asText();
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ roles
    @Test
    void adminGestionaRoles_yClienteNoPuede() throws Exception {
        String admin = auth.admin();
        String cliente = auth.cliente("ana@correo.cl");
        Long idAna = usuarios.findByEmailIgnoreCase("ana@correo.cl").orElseThrow().getId();
        Long idAdmin = usuarios.findByEmailIgnoreCase("admin@test.cl").orElseThrow().getId();

        mvc.perform(get("/api/usuarios").header("Authorization", cliente)).andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios").header("Authorization", admin)).andExpect(status().isOk());

        mvc.perform(patch("/api/usuarios/{id}/rol", idAna).header("Authorization", cliente)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/api/usuarios/{id}/rol", idAna).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ADMIN"));

        // el admin no puede quitarse su propio rol
        mvc.perform(patch("/api/usuarios/{id}/rol", idAdmin).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"CLIENTE\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void usuarioDesactivado_noPuedeIniciarSesionNiRenovar() throws Exception {
        String admin = auth.admin();
        JsonNode sesion = auth.login("ana@correo.cl", Rol.CLIENTE);
        Long idAna = usuarios.findByEmailIgnoreCase("ana@correo.cl").orElseThrow().getId();

        mvc.perform(patch("/api/usuarios/{id}/activo", idAna).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
                .andExpect(status().isOk());

        mvc.perform(MockMvcRequestBuilders.post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(loginBody("ana@correo.cl", TestAuth.PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + sesion.get("refreshToken").asText() + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rutaDesconocida_exigeAutenticacion_denegarPorDefecto() throws Exception {
        mvc.perform(get("/api/loquesea")).andExpect(status().isUnauthorized());
    }
}
