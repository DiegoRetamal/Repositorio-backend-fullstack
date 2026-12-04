package cl.delicias.backend.dto;

import cl.delicias.backend.model.EstadoPedido;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record CambioEstadoRequest(
        @Schema(example = "EN_PREPARACION")
        @NotNull(message = "El estado es obligatorio")
        EstadoPedido estado
) {
}
