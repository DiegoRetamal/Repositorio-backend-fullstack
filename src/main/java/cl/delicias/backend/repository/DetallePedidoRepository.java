package cl.delicias.backend.repository;

import cl.delicias.backend.model.DetallePedido;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DetallePedidoRepository extends JpaRepository<DetallePedido, Long> {

    boolean existsByPizzaId(Long pizzaId);
}
