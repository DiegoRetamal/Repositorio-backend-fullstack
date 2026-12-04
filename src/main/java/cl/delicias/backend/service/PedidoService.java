package cl.delicias.backend.service;

import cl.delicias.backend.dto.CambioEstadoRequest;
import cl.delicias.backend.dto.ItemPedidoRequest;
import cl.delicias.backend.dto.PedidoRequest;
import cl.delicias.backend.dto.PedidoResponse;
import cl.delicias.backend.exception.RecursoNoEncontradoException;
import cl.delicias.backend.exception.ReglaNegocioException;
import cl.delicias.backend.model.Cliente;
import cl.delicias.backend.model.DetallePedido;
import cl.delicias.backend.model.EstadoPedido;
import cl.delicias.backend.model.Pedido;
import cl.delicias.backend.model.Pizza;
import cl.delicias.backend.model.Usuario;
import cl.delicias.backend.repository.PedidoRepository;
import cl.delicias.backend.repository.PizzaRepository;
import cl.delicias.backend.repository.UsuarioRepository;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidoService {

    /** Máximo de unidades de una misma pizza dentro de un pedido (evita pedidos erróneos). */
    static final int MAX_UNIDADES_POR_PIZZA = 20;

    private final PedidoRepository pedidoRepository;
    private final PizzaRepository pizzaRepository;
    private final ClienteService clienteService;
    private final UsuarioRepository usuarioRepository;

    public PedidoService(PedidoRepository pedidoRepository, PizzaRepository pizzaRepository,
                         ClienteService clienteService, UsuarioRepository usuarioRepository) {
        this.pedidoRepository = pedidoRepository;
        this.pizzaRepository = pizzaRepository;
        this.clienteService = clienteService;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listar(EstadoPedido estado, Long clienteId) {
        List<Pedido> pedidos;
        if (clienteId != null) {
            pedidos = pedidoRepository.findByClienteIdOrderByFechaDesc(clienteId);
            if (estado != null) {
                pedidos = pedidos.stream().filter(p -> p.getEstado() == estado).toList();
            }
        } else if (estado != null) {
            pedidos = pedidoRepository.findByEstadoOrderByFechaDesc(estado);
        } else {
            pedidos = pedidoRepository.findAllByOrderByFechaDesc();
        }
        return pedidos.stream().map(PedidoResponse::of).toList();
    }

    /** Pedidos del usuario autenticado (nadie más los ve). */
    @Transactional(readOnly = true)
    public List<PedidoResponse> listarMios(Long usuarioId) {
        return pedidoRepository.findByUsuarioIdOrderByFechaDesc(usuarioId).stream().map(PedidoResponse::of).toList();
    }

    /**
     * Un CLIENTE solo puede ver sus propios pedidos; si el pedido es de otro responde 404 (igual que si no existiera)
     * para no revelar qué números de pedido existen. El ADMIN puede ver cualquiera.
     */
    @Transactional(readOnly = true)
    public PedidoResponse obtener(Long id, Long usuarioId, boolean esAdmin) {
        Pedido pedido = buscarOFallar(id);
        boolean esDueno = pedido.getUsuario() != null && pedido.getUsuario().getId().equals(usuarioId);
        if (!esAdmin && !esDueno) {
            throw new RecursoNoEncontradoException("Pedido", id);
        }
        return PedidoResponse.of(pedido);
    }

    /**
     * Crea un pedido. El servidor es la única fuente de verdad de los precios:
     * ignora lo que el navegador tenga en el carrito y recalcula todo desde la base de datos.
     */
    @Transactional
    public PedidoResponse crear(PedidoRequest req, Long usuarioId, boolean esAdmin) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", usuarioId));
        // Los datos de contacto se guardan por correo: un CLIENTE no puede pedir "a nombre" del correo de otra persona
        // (sobrescribiría los datos de ese cliente). El ADMIN sí puede registrar pedidos para cualquiera.
        if (!esAdmin && !usuario.getEmail().equalsIgnoreCase(req.cliente().email().trim())) {
            throw new ReglaNegocioException("El correo del pedido debe coincidir con el de tu cuenta");
        }
        Cliente cliente = clienteService.obtenerOCrearPorEmail(req.cliente());

        Pedido pedido = new Pedido();
        pedido.setUsuario(usuario);
        pedido.setCliente(cliente);
        pedido.setDireccionEntrega(req.cliente().direccion().trim());
        pedido.setFecha(LocalDateTime.now());
        pedido.setEstado(EstadoPedido.PENDIENTE);
        cargarItems(pedido, req.items());

        return PedidoResponse.of(pedidoRepository.save(pedido));
    }

    /** Solo se puede modificar un pedido que todavía no entró a cocina. */
    @Transactional
    public PedidoResponse actualizar(Long id, PedidoRequest req) {
        Pedido pedido = buscarOFallar(id);
        if (pedido.getEstado() != EstadoPedido.PENDIENTE) {
            throw new ReglaNegocioException("Solo se pueden modificar pedidos PENDIENTES (estado actual: "
                    + pedido.getEstado() + ")");
        }
        pedido.setCliente(clienteService.obtenerOCrearPorEmail(req.cliente()));
        pedido.setDireccionEntrega(req.cliente().direccion().trim());
        cargarItems(pedido, req.items());
        return PedidoResponse.of(pedidoRepository.save(pedido));
    }

    @Transactional
    public PedidoResponse cambiarEstado(Long id, CambioEstadoRequest req) {
        Pedido pedido = buscarOFallar(id);
        EstadoPedido destino = req.estado();
        if (!pedido.getEstado().puedePasarA(destino)) {
            throw new ReglaNegocioException("No se puede pasar un pedido de " + pedido.getEstado()
                    + " a " + destino);
        }
        pedido.setEstado(destino);
        return PedidoResponse.of(pedidoRepository.save(pedido));
    }

    /** Solo se eliminan pedidos que no llegaron a prepararse (PENDIENTE) o ya cancelados. */
    @Transactional
    public void eliminar(Long id) {
        Pedido pedido = buscarOFallar(id);
        if (pedido.getEstado() != EstadoPedido.PENDIENTE && pedido.getEstado() != EstadoPedido.CANCELADO) {
            throw new ReglaNegocioException("No se puede eliminar un pedido en estado " + pedido.getEstado()
                    + "; solo PENDIENTE o CANCELADO");
        }
        pedidoRepository.delete(pedido);
    }

    // ------------------------------------------------------------------ helpers

    private Pedido buscarOFallar(Long id) {
        return pedidoRepository.findWithDetallesById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", id));
    }

    /**
     * Reemplaza las líneas del pedido: junta pizzas repetidas, valida existencia/disponibilidad/cantidad
     * y calcula subtotales y total con el precio vigente.
     */
    private void cargarItems(Pedido pedido, List<ItemPedidoRequest> items) {
        Map<Long, Integer> porPizza = new LinkedHashMap<>();
        for (ItemPedidoRequest item : items) {
            porPizza.merge(item.pizzaId(), item.cantidad(), Integer::sum);
        }

        pedido.getDetalles().clear();
        int total = 0;
        for (Map.Entry<Long, Integer> entry : porPizza.entrySet()) {
            Pizza pizza = pizzaRepository.findById(entry.getKey())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Pizza", entry.getKey()));
            if (!pizza.isDisponible()) {
                throw new ReglaNegocioException("La pizza '" + pizza.getNombre() + "' no está disponible por ahora");
            }
            if (entry.getValue() > MAX_UNIDADES_POR_PIZZA) {
                throw new ReglaNegocioException("Máximo " + MAX_UNIDADES_POR_PIZZA + " unidades de '"
                        + pizza.getNombre() + "' por pedido");
            }
            DetallePedido detalle = new DetallePedido(pizza, entry.getValue());
            pedido.agregarDetalle(detalle);
            total += detalle.getSubtotal();
        }
        pedido.setTotal(total);
    }
}
