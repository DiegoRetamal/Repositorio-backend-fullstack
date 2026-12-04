package cl.delicias.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Pedido tal como lo envía el frontend. No incluye precios ni totales:
 * el servidor los calcula a partir del menú vigente.
 */
public record PedidoRequest(
        @NotNull(message = "Los datos del cliente son obligatorios")
        @Valid
        ClienteRequest cliente,

        @NotEmpty(message = "El pedido debe tener al menos una pizza")
        @Valid
        List<ItemPedidoRequest> items
) {
}
