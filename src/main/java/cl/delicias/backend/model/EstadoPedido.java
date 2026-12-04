package cl.delicias.backend.model;

/**
 * Ciclo de vida de un pedido. Las transiciones permitidas son una regla de negocio:
 * PENDIENTE -> EN_PREPARACION -> EN_CAMINO -> ENTREGADO, y CANCELADO solo
 * antes de que el pedido salga a reparto.
 */
public enum EstadoPedido {
    PENDIENTE,
    EN_PREPARACION,
    EN_CAMINO,
    ENTREGADO,
    CANCELADO;

    public boolean puedePasarA(EstadoPedido destino) {
        return switch (this) {
            case PENDIENTE -> destino == EN_PREPARACION || destino == CANCELADO;
            case EN_PREPARACION -> destino == EN_CAMINO || destino == CANCELADO;
            case EN_CAMINO -> destino == ENTREGADO;
            case ENTREGADO, CANCELADO -> false;
        };
    }
}
