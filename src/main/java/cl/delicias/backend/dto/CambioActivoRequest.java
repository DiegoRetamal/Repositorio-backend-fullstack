package cl.delicias.backend.dto;

import jakarta.validation.constraints.NotNull;

public record CambioActivoRequest(
        @NotNull(message = "El campo activo es obligatorio") Boolean activo
) {
}
