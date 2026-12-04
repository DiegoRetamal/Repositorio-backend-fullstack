package cl.delicias.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ItemPedidoRequest(
        @Schema(example = "1", description = "Id de la pizza")
        @NotNull(message = "pizzaId es obligatorio")
        Long pizzaId,

        @Schema(example = "2")
        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad mínima es 1")
        @Max(value = 20, message = "La cantidad máxima por pizza es 20")
        Integer cantidad
) {
}
