package cl.delicias.backend.controller;

import cl.delicias.backend.dto.AuthResponse;
import cl.delicias.backend.dto.ErrorResponse;
import cl.delicias.backend.dto.LoginRequest;
import cl.delicias.backend.dto.RefreshRequest;
import cl.delicias.backend.dto.RegistroRequest;
import cl.delicias.backend.dto.UsuarioResponse;
import cl.delicias.backend.security.JwtUtil;
import cl.delicias.backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Registro, login, renovación de token (JWT) y cierre de sesión")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/register")
    @Operation(summary = "Registrarse como cliente",
            description = "Crea una cuenta con rol CLIENTE y deja la sesión iniciada (devuelve los tokens).")
    @ApiResponse(responseCode = "201", description = "Cuenta creada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Correo ya registrado", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<AuthResponse> registrar(@Valid @RequestBody RegistroRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.registrar(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión",
            description = "Devuelve un accessToken (15 min) y un refreshToken (7 días). "
                    + "Tras 5 intentos fallidos la cuenta se bloquea 15 minutos.")
    @ApiResponse(responseCode = "200", description = "Sesión iniciada")
    @ApiResponse(responseCode = "401", description = "Correo o contraseña incorrectos", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "423", description = "Cuenta bloqueada temporalmente", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar tokens",
            description = "Canjea un refreshToken vigente por un par nuevo. El refreshToken usado queda invalidado (rotación).")
    @ApiResponse(responseCode = "200", description = "Tokens renovados")
    @ApiResponse(responseCode = "401", description = "Refresh token inválido, expirado o ya usado", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public AuthResponse refrescar(@Valid @RequestBody RefreshRequest request) {
        return service.refrescar(request.refreshToken());
    }

    @PostMapping("/logout")
    @Operation(summary = "Cerrar sesión", description = "Revoca el refreshToken enviado.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        service.cerrarSesion(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Datos del usuario autenticado")
    @ApiResponse(responseCode = "200", description = "Usuario actual")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public UsuarioResponse me(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return service.perfil(JwtUtil.usuarioId(jwt));
    }
}
