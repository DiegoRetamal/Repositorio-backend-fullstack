package cl.delicias.backend.dto;

import cl.delicias.backend.model.DetallePedido;

public record ItemPedidoResponse(
        Long pizzaId,
        String pizzaNombre,
        Integer cantidad,
        Integer precioUnitario,
        Integer subtotal
) {
    public static ItemPedidoResponse of(DetallePedido d) {
        return new ItemPedidoResponse(d.getPizza().getId(), d.getPizza().getNombre(),
                d.getCantidad(), d.getPrecioUnitario(), d.getSubtotal());
    }
}
