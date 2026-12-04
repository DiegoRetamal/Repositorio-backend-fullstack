package cl.delicias.backend.controller;

import cl.delicias.backend.dto.CambioActivoRequest;
import cl.delicias.backend.dto.CambioRolRequest;
import cl.delicias.backend.dto.ErrorResponse;
import cl.delicias.backend.dto.UsuarioResponse;
import cl.delicias.backend.security.JwtUtil;
import cl.delicias.backend.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "Usuarios (ADMIN)", description = "Administración de cuentas y roles. Solo rol ADMIN")
public class UsuarioController {

    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Listar usuarios")
    @ApiResponse(responseCode = "403", description = "No eres ADMIN", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public List<UsuarioResponse> listar() {
        return service.listar();
    }

    @PatchMapping("/{id}/rol")
    @Operation(summary = "Cambiar el rol de un usuario")
    @ApiResponse(responseCode = "200", description = "Rol actualizado")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "No puedes cambiar tu propio rol", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public UsuarioResponse cambiarRol(@PathVariable Long id, @Valid @RequestBody CambioRolRequest request,
                                      @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return service.cambiarRol(id, request.rol(), JwtUtil.usuarioId(jwt));
    }

    @PatchMapping("/{id}/activo")
    @Operation(summary = "Activar o desactivar una cuenta",
            description = "Al desactivar se revocan sus refresh tokens: no podrá renovar la sesión.")
    @ApiResponse(responseCode = "200", description = "Estado actualizado")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "No puedes desactivar tu propia cuenta", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public UsuarioResponse cambiarActivo(@PathVariable Long id, @Valid @RequestBody CambioActivoRequest request,
                                         @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return service.cambiarActivo(id, request.activo(), JwtUtil.usuarioId(jwt));
    }
}
