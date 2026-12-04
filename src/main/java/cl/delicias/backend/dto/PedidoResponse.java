package cl.delicias.backend.dto;

import cl.delicias.backend.model.EstadoPedido;
import cl.delicias.backend.model.Pedido;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoResponse(
        Long id,
        ClienteResponse cliente,
        String direccionEntrega,
        LocalDateTime fecha,
        EstadoPedido estado,
        Integer total,
        List<ItemPedidoResponse> items
) {
    public static PedidoResponse of(Pedido p) {
        return new PedidoResponse(
                p.getId(),
                ClienteResponse.of(p.getCliente()),
                p.getDireccionEntrega(),
                p.getFecha(),
                p.getEstado(),
                p.getTotal(),
                p.getDetalles().stream().map(ItemPedidoResponse::of).toList());
    }
}
