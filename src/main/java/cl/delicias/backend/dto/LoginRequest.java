package cl.delicias.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @Schema(example = "admin@delicias.cl")
        @NotBlank(message = "El correo es obligatorio") String email,

        @Schema(example = "Admin123!")
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(max = 72, message = "La contraseña no puede superar los 72 caracteres") String password
) {
}
