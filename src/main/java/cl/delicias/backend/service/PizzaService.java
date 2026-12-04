package cl.delicias.backend.service;

import cl.delicias.backend.dto.PizzaRequest;
import cl.delicias.backend.dto.PizzaResponse;
import cl.delicias.backend.exception.RecursoNoEncontradoException;
import cl.delicias.backend.exception.ReglaNegocioException;
import cl.delicias.backend.model.Pizza;
import cl.delicias.backend.repository.DetallePedidoRepository;
import cl.delicias.backend.repository.PizzaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PizzaService {

    private final PizzaRepository pizzaRepository;
    private final DetallePedidoRepository detalleRepository;

    public PizzaService(PizzaRepository pizzaRepository, DetallePedidoRepository detalleRepository) {
        this.pizzaRepository = pizzaRepository;
        this.detalleRepository = detalleRepository;
    }

    @Transactional(readOnly = true)
    public List<PizzaResponse> listar(String buscar, boolean soloDisponibles) {
        String q = buscar == null ? "" : buscar.trim();
        return pizzaRepository.buscar(q, soloDisponibles).stream().map(PizzaResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public PizzaResponse obtener(Long id) {
        return PizzaResponse.of(buscarOFallar(id));
    }

    @Transactional
    public PizzaResponse crear(PizzaRequest req) {
        if (pizzaRepository.existsByNombreIgnoreCase(req.nombre().trim())) {
            throw new ReglaNegocioException("Ya existe una pizza llamada '" + req.nombre().trim() + "'");
        }
        Pizza pizza = new Pizza();
        aplicar(pizza, req);
        return PizzaResponse.of(pizzaRepository.save(pizza));
    }

    @Transactional
    public PizzaResponse actualizar(Long id, PizzaRequest req) {
        Pizza pizza = buscarOFallar(id);
        if (pizzaRepository.existsByNombreIgnoreCaseAndIdNot(req.nombre().trim(), id)) {
            throw new ReglaNegocioException("Ya existe otra pizza llamada '" + req.nombre().trim() + "'");
        }
        aplicar(pizza, req);
        return PizzaResponse.of(pizzaRepository.save(pizza));
    }

    /**
     * Regla de negocio: una pizza que ya fue vendida no se borra, porque rompería el historial
     * de pedidos. En ese caso hay que marcarla como no disponible (PUT con disponible=false).
     */
    @Transactional
    public void eliminar(Long id) {
        Pizza pizza = buscarOFallar(id);
        if (detalleRepository.existsByPizzaId(id)) {
            throw new ReglaNegocioException("La pizza '" + pizza.getNombre()
                    + "' tiene pedidos asociados y no se puede eliminar; márcala como no disponible");
        }
        pizzaRepository.delete(pizza);
    }

    private Pizza buscarOFallar(Long id) {
        return pizzaRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Pizza", id));
    }

    private void aplicar(Pizza pizza, PizzaRequest req) {
        pizza.setNombre(req.nombre().trim());
        pizza.setPrecio(req.precio());
        pizza.setDescripcion(req.desc());
        pizza.setImg(req.img());
        pizza.setDisponible(req.disponible() == null || req.disponible());
    }
}
