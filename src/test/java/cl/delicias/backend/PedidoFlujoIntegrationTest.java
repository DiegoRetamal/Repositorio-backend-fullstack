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
class PedidoFlujoIntegrationTest {

    static final String MARIA = "maria@correo.cl";
    static final String PEDRO = "pedro@correo.cl";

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
    Long pizzaId;
    String admin;
    String maria;
    String pedro;

    @BeforeEach
    void preparar() throws Exception {
        refreshTokens.deleteAll();
        detalles.deleteAll();
        pedidos.deleteAll();
        clientes.deleteAll();
        usuarios.deleteAll();
        pizzas.deleteAll();
        pizzaId = pizzas.save(new Pizza("Pepperoni Suprema", "Doble pepperoni con queso mozzarella.", 8990, "x")).getId();
        auth = new TestAuth(mvc, usuarios, encoder, json);
        admin = auth.admin();
        maria = auth.cliente(MARIA);
        pedro = auth.cliente(PEDRO);
    }

    private String pedidoJson(long pizza, int cantidad, String email) {
        return """
                {"cliente":{"nombre":"Cliente","apellidos":"Prueba","telefono":"+56912345678",
                 "email":"%s","direccion":"Av. Apoquindo 4500"},
                 "items":[{"pizzaId":%d,"cantidad":%d}]}
                """.formatted(email, pizza, cantidad);
    }

    private long crearPedido(String token, String email, int cantidad) throws Exception {
        String body = mvc.perform(post("/api/pedidos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson(pizzaId, cantidad, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    @Test
    void crearPedido_calculaTotalEnServidor_yQuedaPendiente() throws Exception {
        mvc.perform(post("/api/pedidos").header("Authorization", maria).contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson(pizzaId, 3, MARIA)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.total").value(8990 * 3))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].precioUnitario").value(8990));
    }

    @Test
    void crearPedido_sinToken_da401() throws Exception {
        mvc.perform(post("/api/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson(pizzaId, 1, MARIA)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void crearPedido_conCorreoDeOtraCuenta_da409() throws Exception {
        mvc.perform(post("/api/pedidos").header("Authorization", maria).contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson(pizzaId, 1, PEDRO)))
                .andExpect(status().isConflict());
    }

    @Test
    void pedidoSinItems_esInvalido() throws Exception {
        mvc.perform(post("/api/pedidos").header("Authorization", maria).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cliente":{"nombre":"A","apellidos":"B","telefono":"+56912345678",
                                 "email":"maria@correo.cl","direccion":"Calle 1"},"items":[]}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void emailInvalido_devuelve400ConDetalle() throws Exception {
        mvc.perform(post("/api/pedidos").header("Authorization", maria).contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson(pizzaId, 1, "no-es-correo")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details").isNotEmpty());
    }

    @Test
    void pizzaInexistente_devuelve404() throws Exception {
        mvc.perform(post("/api/pedidos").header("Authorization", maria).contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson(99999, 1, MARIA)))
                .andExpect(status().isNotFound());
    }

    @Test
    void pizzaNoDisponible_devuelve409() throws Exception {
        Pizza p = pizzas.findById(pizzaId).orElseThrow();
        p.setDisponible(false);
        pizzas.save(p);
        mvc.perform(post("/api/pedidos").header("Authorization", maria).contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson(pizzaId, 1, MARIA)))
                .andExpect(status().isConflict());
    }

    @Test
    void mismoCorreo_reutilizaCliente() throws Exception {
        crearPedido(maria, MARIA, 1);
        crearPedido(maria, MARIA, 2);
        mvc.perform(get("/api/clientes").header("Authorization", admin)).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/pedidos").header("Authorization", admin)).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void cadaClienteVeSoloSusPedidos() throws Exception {
        long idMaria = crearPedido(maria, MARIA, 1);
        crearPedido(pedro, PEDRO, 1);

        // mis-pedidos solo trae los propios
        mvc.perform(get("/api/pedidos/mis-pedidos").header("Authorization", maria))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(idMaria));

        // el dueño y el admin ven el pedido; otro cliente recibe 404
        mvc.perform(get("/api/pedidos/{id}", idMaria).header("Authorization", maria)).andExpect(status().isOk());
        mvc.perform(get("/api/pedidos/{id}", idMaria).header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/pedidos/{id}", idMaria).header("Authorization", pedro)).andExpect(status().isNotFound());

        // sin token -> 401
        mvc.perform(get("/api/pedidos/{id}", idMaria)).andExpect(status().isUnauthorized());
    }

    @Test
    void listadoGeneralYClientes_soloAdmin() throws Exception {
        mvc.perform(get("/api/pedidos").header("Authorization", maria)).andExpect(status().isForbidden());
        mvc.perform(get("/api/clientes").header("Authorization", maria)).andExpect(status().isForbidden());
        mvc.perform(get("/api/pedidos").header("Authorization", admin)).andExpect(status().isOk());
    }

    @Test
    void estados_soloAdmin_transicionValida_e_invalida() throws Exception {
        long id = crearPedido(maria, MARIA, 1);

        // un CLIENTE no puede cambiar estados
        mvc.perform(patch("/api/pedidos/{id}/estado", id).header("Authorization", maria)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"EN_PREPARACION\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/api/pedidos/{id}/estado", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"ENTREGADO\"}"))
                .andExpect(status().isConflict());

        mvc.perform(patch("/api/pedidos/{id}/estado", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"EN_PREPARACION\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));
    }

    @Test
    void modificarPedido_soloSiEstaPendiente() throws Exception {
        long id = crearPedido(maria, MARIA, 1);

        mvc.perform(put("/api/pedidos/{id}", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(pedidoJson(pizzaId, 5, MARIA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(8990 * 5));

        mvc.perform(patch("/api/pedidos/{id}/estado", id).header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"EN_PREPARACION\"}")).andExpect(status().isOk());

        mvc.perform(put("/api/pedidos/{id}", id).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(pedidoJson(pizzaId, 2, MARIA)))
                .andExpect(status().isConflict());
    }

    @Test
    void eliminarPedido_pendiente_ok_y_luegoNoExiste() throws Exception {
        long id = crearPedido(maria, MARIA, 1);
        mvc.perform(delete("/api/pedidos/{id}", id).header("Authorization", maria)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/pedidos/{id}", id).header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/pedidos/{id}", id).header("Authorization", admin)).andExpect(status().isNotFound());
    }

    @Test
    void pizzaConPedidos_noSePuedeEliminar() throws Exception {
        crearPedido(maria, MARIA, 1);
        mvc.perform(delete("/api/pizzas/{id}", pizzaId).header("Authorization", admin)).andExpect(status().isConflict());
    }
}
