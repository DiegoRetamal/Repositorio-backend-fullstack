package cl.delicias.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClienteRequest(
        @Schema(example = "María")
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 80) String nombre,

        @Schema(example = "González Pérez")
        @NotBlank(message = "Los apellidos son obligatorios")
        @Size(max = 80) String apellidos,

        @Schema(example = "+56 9 1234 5678")
        @NotBlank(message = "El teléfono es obligatorio")
        @Pattern(regexp = "^[+0-9 ()-]{7,20}$", message = "El teléfono no tiene un formato válido")
        String telefono,

        @Schema(example = "maria@correo.cl")
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 120) String email,

        @Schema(example = "Av. Apoquindo 4500, Las Condes")
        @NotBlank(message = "La dirección es obligatoria")
        @Size(max = 200) String direccion
) {
}
