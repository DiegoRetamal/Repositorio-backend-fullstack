package cl.delicias.backend;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cl.delicias.backend.model.Pizza;
import cl.delicias.backend.repository.ClienteRepository;
import cl.delicias.backend.repository.DetallePedidoRepository;
import cl.delicias.backend.repository.PedidoRepository;
import cl.delicias.backend.repository.PizzaRepository;
import cl.delicias.backend.repository.RefreshTokenRepository;
import cl.delicias.backend.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PizzaCrudIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder encoder;
    @Autowired PizzaRepository pizzas;
    @Autowired PedidoRepository pedidos;
    @Autowired ClienteRepository clientes;
    @Autowired DetallePedidoRepository detalles;
    @Autowired UsuarioRepository usuarios;
    @Autowired RefreshTokenRepository refreshTokens;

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

    @Test
    void crud_completo_comoAdmin() throws Exception {
        String admin = auth.admin();
        String body = """
                {"nombre":"Cuatro Quesos","precio":9490,"desc":"Mozzarella, Gorgonzola, Parmesano y Provolone.","img":"http://img"}""";

        String creada = mvc.perform(post("/api/pizzas").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.desc").value("Mozzarella, Gorgonzola, Parmesano y Provolone."))
                .andExpect(jsonPath("$.disponible").value(true))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(creada).get("id").asLong();

        mvc.perform(get("/api/pizzas/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Cuatro Quesos"));

        mvc.perform(put("/api/pizzas/{id}", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Cuatro Quesos\",\"precio\":9990,\"desc\":\"x\",\"img\":\"y\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(9990));

        mvc.perform(delete("/api/pizzas/{id}", id).header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/pizzas/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void menuEsPublico_peroEscrituraExigeAdmin() throws Exception {
        pizzas.save(new Pizza("BBQ Chicken", "Pollo", 9990, "x"));
        String nueva = "{\"nombre\":\"Nueva\",\"precio\":5000}";

        // lectura pública, sin token
        mvc.perform(get("/api/pizzas")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));

        // sin token -> 401
        mvc.perform(post("/api/pizzas").contentType(MediaType.APPLICATION_JSON).content(nueva))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // con token de CLIENTE -> 403
        mvc.perform(post("/api/pizzas").header("Authorization", auth.cliente("cli@test.cl"))
                        .contentType(MediaType.APPLICATION_JSON).content(nueva))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // con token de ADMIN -> 201
        mvc.perform(post("/api/pizzas").header("Authorization", auth.admin())
                        .contentType(MediaType.APPLICATION_JSON).content(nueva))
                .andExpect(status().isCreated());
    }

    @Test
    void nombreDuplicado_409_y_precioInvalido_400() throws Exception {
        String admin = auth.admin();
        pizzas.save(new Pizza("BBQ Chicken", "Pollo", 9990, "x"));

        mvc.perform(post("/api/pizzas").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"bbq chicken\",\"precio\":1000}"))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/pizzas").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Nueva\",\"precio\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void buscarPorIngrediente() throws Exception {
        pizzas.save(new Pizza("BBQ Chicken", "Pollo a la parrilla y salsa BBQ.", 9990, "x"));
        pizzas.save(new Pizza("Pepperoni Suprema", "Doble pepperoni con queso mozzarella.", 8990, "x"));

        mvc.perform(get("/api/pizzas").param("buscar", "POLLO"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nombre").value("BBQ Chicken"));
        mvc.perform(get("/api/pizzas")).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/pizzas").param("buscar", "piña verde")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void estado_confirmaConexionConBaseDeDatos() throws Exception {
        mvc.perform(get("/api/estado")).andExpect(status().isOk())
                .andExpect(jsonPath("$.baseDeDatos").value("UP"));
    }

    @Test
    void swaggerYOpenApiDisponibles_conEsquemaJwt() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/pizzas']").exists())
                .andExpect(jsonPath("$.paths['/api/pedidos']").exists())
                .andExpect(jsonPath("$.paths['/api/clientes']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login']").exists())
                .andExpect(jsonPath("$.components.securitySchemes['bearer-jwt'].scheme").value("bearer"));
    }
}
