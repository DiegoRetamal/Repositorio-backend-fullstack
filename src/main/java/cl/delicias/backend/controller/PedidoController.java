package cl.delicias.backend.controller;

import cl.delicias.backend.dto.CambioEstadoRequest;
import cl.delicias.backend.dto.ErrorResponse;
import cl.delicias.backend.dto.PedidoRequest;
import cl.delicias.backend.dto.PedidoResponse;
import cl.delicias.backend.model.EstadoPedido;
import cl.delicias.backend.security.JwtUtil;
import cl.delicias.backend.service.PedidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/pedidos")
@Tag(name = "Pedidos", description = "Compra de pizzas: creación, seguimiento y administración de pedidos")
public class PedidoController {

    private final PedidoService service;

    public PedidoController(PedidoService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Listar todos los pedidos (ADMIN)", description = "Del más reciente al más antiguo. Se puede filtrar por estado y/o cliente.")
    @ApiResponse(responseCode = "200", description = "Listado de pedidos")
    public List<PedidoResponse> listar(
            @Parameter(description = "Filtrar por estado") @RequestParam(required = false) EstadoPedido estado,
            @Parameter(description = "Filtrar por id de cliente") @RequestParam(required = false) Long clienteId) {
        return service.listar(estado, clienteId);
    }

    @GetMapping("/mis-pedidos")
    @Operation(summary = "Listar mis pedidos", description = "Pedidos del usuario autenticado, del más reciente al más antiguo.")
    @ApiResponse(responseCode = "200", description = "Mis pedidos")
    public List<PedidoResponse> misPedidos(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return service.listarMios(JwtUtil.usuarioId(jwt));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener un pedido por id", description = "Un CLIENTE solo puede ver sus propios pedidos; el ADMIN, cualquiera.")
    @ApiResponse(responseCode = "200", description = "Pedido encontrado")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public PedidoResponse obtener(@PathVariable Long id, @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return service.obtener(id, JwtUtil.usuarioId(jwt), JwtUtil.esAdmin(jwt));
    }

    @PostMapping
    @Operation(summary = "Crear un pedido (checkout)",
            description = "Recibe los datos del cliente y las pizzas con su cantidad. "
                    + "El servidor calcula precios y total con el menú vigente y deja el pedido en estado PENDIENTE.")
    @ApiResponse(responseCode = "201", description = "Pedido creado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Una pizza del pedido no existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Pizza no disponible o cantidad fuera de regla", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<PedidoResponse> crear(@Valid @RequestBody PedidoRequest request,
                                                @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        PedidoResponse creado = service.crear(request, JwtUtil.usuarioId(jwt), JwtUtil.esAdmin(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar un pedido", description = "Solo si está PENDIENTE. Reemplaza cliente, dirección y pizzas, y recalcula el total.")
    @ApiResponse(responseCode = "200", description = "Pedido actualizado")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "El pedido ya no es PENDIENTE", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public PedidoResponse actualizar(@PathVariable Long id, @Valid @RequestBody PedidoRequest request) {
        return service.actualizar(id, request);
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar el estado de un pedido",
            description = "Transiciones válidas: PENDIENTE→EN_PREPARACION→EN_CAMINO→ENTREGADO; "
                    + "CANCELADO solo desde PENDIENTE o EN_PREPARACION.")
    @ApiResponse(responseCode = "200", description = "Estado actualizado")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Transición no permitida", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public PedidoResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody CambioEstadoRequest request) {
        return service.cambiarEstado(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar un pedido", description = "Solo pedidos PENDIENTE o CANCELADO.")
    @ApiResponse(responseCode = "204", description = "Eliminado")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Estado no permite eliminar", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
