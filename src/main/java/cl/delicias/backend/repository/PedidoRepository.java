package cl.delicias.backend.repository;

import cl.delicias.backend.model.EstadoPedido;
import cl.delicias.backend.model.Pedido;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    @EntityGraph(attributePaths = {"cliente", "detalles", "detalles.pizza"})
    List<Pedido> findAllByOrderByFechaDesc();

    @EntityGraph(attributePaths = {"cliente", "detalles", "detalles.pizza"})
    List<Pedido> findByEstadoOrderByFechaDesc(EstadoPedido estado);

    @EntityGraph(attributePaths = {"cliente", "detalles", "detalles.pizza"})
    List<Pedido> findByClienteIdOrderByFechaDesc(Long clienteId);

    @EntityGraph(attributePaths = {"cliente", "detalles", "detalles.pizza"})
    List<Pedido> findByUsuarioIdOrderByFechaDesc(Long usuarioId);

    @EntityGraph(attributePaths = {"cliente", "detalles", "detalles.pizza"})
    Optional<Pedido> findWithDetallesById(Long id);

    boolean existsByClienteId(Long clienteId);
}
