package cl.delicias.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.delicias.backend.model.Rol;
import cl.delicias.backend.model.Usuario;
import cl.delicias.backend.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** Ayuda para los tests: crea usuarios y obtiene tokens reales haciendo login por la API. */
class TestAuth {

    static final String PASSWORD = "Pizza1234";

    private final MockMvc mvc;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final ObjectMapper json;

    TestAuth(MockMvc mvc, UsuarioRepository usuarios, PasswordEncoder encoder, ObjectMapper json) {
        this.mvc = mvc;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.json = json;
    }

    /** Devuelve el valor para la cabecera Authorization ("Bearer xxx"). */
    String bearer(String email, Rol rol) throws Exception {
        return "Bearer " + login(email, rol).get("accessToken").asText();
    }

    com.fasterxml.jackson.databind.JsonNode login(String email, Rol rol) throws Exception {
        if (!usuarios.existsByEmailIgnoreCase(email)) {
            usuarios.save(new Usuario("Usuario Test", email, encoder.encode(PASSWORD), rol));
        }
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    String admin() throws Exception {
        return bearer("admin@test.cl", Rol.ADMIN);
    }

    String cliente(String email) throws Exception {
        return bearer(email, Rol.CLIENTE);
    }
}
