package cl.delicias.backend.dto;

import cl.delicias.backend.model.Rol;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record CambioRolRequest(
        @Schema(example = "ADMIN")
        @NotNull(message = "El rol es obligatorio") Rol rol
) {
}
