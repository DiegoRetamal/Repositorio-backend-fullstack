package cl.delicias.backend.controller;

import cl.delicias.backend.dto.ErrorResponse;
import cl.delicias.backend.dto.PizzaRequest;
import cl.delicias.backend.dto.PizzaResponse;
import cl.delicias.backend.service.PizzaService;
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/pizzas")
@Tag(name = "Pizzas", description = "Menú de la pizzería: consulta y administración")
public class PizzaController {

    private final PizzaService service;

    public PizzaController(PizzaService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Listar el menú",
            description = "Devuelve todas las pizzas. Con `buscar` filtra por nombre o ingredientes (descripción).")
    @ApiResponse(responseCode = "200", description = "Listado de pizzas")
    public List<PizzaResponse> listar(
            @Parameter(description = "Texto a buscar en nombre o ingredientes", example = "pollo")
            @RequestParam(required = false) String buscar,
            @Parameter(description = "Si es true, oculta las pizzas no disponibles")
            @RequestParam(defaultValue = "false") boolean soloDisponibles) {
        return service.listar(buscar, soloDisponibles);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener una pizza por id")
    @ApiResponse(responseCode = "200", description = "Pizza encontrada")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public PizzaResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @Operation(summary = "Crear una pizza")
    @ApiResponse(responseCode = "201", description = "Pizza creada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Nombre duplicado", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<PizzaResponse> crear(@Valid @RequestBody PizzaRequest request) {
        PizzaResponse creada = service.crear(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(location).body(creada);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar una pizza",
            description = "Reemplaza los datos de la pizza. Usar `disponible=false` para retirarla del menú sin borrarla.")
    @ApiResponse(responseCode = "200", description = "Pizza actualizada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Nombre duplicado", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public PizzaResponse actualizar(@PathVariable Long id, @Valid @RequestBody PizzaRequest request) {
        return service.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar una pizza",
            description = "No permite eliminar pizzas que ya aparecen en pedidos (se responde 409).")
    @ApiResponse(responseCode = "204", description = "Eliminada")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Tiene pedidos asociados", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
