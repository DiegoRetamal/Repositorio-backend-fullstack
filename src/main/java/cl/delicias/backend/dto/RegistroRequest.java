package cl.delicias.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistroRequest(
        @Schema(example = "María González")
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100) String nombre,

        @Schema(example = "maria@correo.cl")
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 120) String email,

        @Schema(example = "Pizza1234", description = "Mínimo 8 caracteres, con al menos una letra y un número")
        @NotBlank(message = "La contraseña es obligatoria")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
                message = "La contraseña debe tener entre 8 y 72 caracteres, con al menos una letra y un número")
        String password
) {
}
