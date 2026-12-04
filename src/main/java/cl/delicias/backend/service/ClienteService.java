package cl.delicias.backend.service;

import cl.delicias.backend.dto.ClienteRequest;
import cl.delicias.backend.dto.ClienteResponse;
import cl.delicias.backend.exception.RecursoNoEncontradoException;
import cl.delicias.backend.exception.ReglaNegocioException;
import cl.delicias.backend.model.Cliente;
import cl.delicias.backend.repository.ClienteRepository;
import cl.delicias.backend.repository.PedidoRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final PedidoRepository pedidoRepository;

    public ClienteService(ClienteRepository clienteRepository, PedidoRepository pedidoRepository) {
        this.clienteRepository = clienteRepository;
        this.pedidoRepository = pedidoRepository;
    }

    @Transactional(readOnly = true)
    public List<ClienteResponse> listar() {
        return clienteRepository.findAll().stream().map(ClienteResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public ClienteResponse obtener(Long id) {
        return ClienteResponse.of(buscarOFallar(id));
    }

    @Transactional
    public ClienteResponse crear(ClienteRequest req) {
        if (clienteRepository.existsByEmailIgnoreCase(req.email().trim())) {
            throw new ReglaNegocioException("Ya existe un cliente con el correo " + req.email().trim());
        }
        Cliente cliente = new Cliente();
        aplicar(cliente, req);
        return ClienteResponse.of(clienteRepository.save(cliente));
    }

    @Transactional
    public ClienteResponse actualizar(Long id, ClienteRequest req) {
        Cliente cliente = buscarOFallar(id);
        if (clienteRepository.existsByEmailIgnoreCaseAndIdNot(req.email().trim(), id)) {
            throw new ReglaNegocioException("El correo " + req.email().trim() + " ya pertenece a otro cliente");
        }
        aplicar(cliente, req);
        return ClienteResponse.of(clienteRepository.save(cliente));
    }

    @Transactional
    public void eliminar(Long id) {
        Cliente cliente = buscarOFallar(id);
        if (pedidoRepository.existsByClienteId(id)) {
            throw new ReglaNegocioException("El cliente tiene pedidos registrados y no se puede eliminar");
        }
        clienteRepository.delete(cliente);
    }

    /**
     * Usado al confirmar un pedido: el checkout no pide registro previo, así que se busca al
     * cliente por correo; si existe se actualizan sus datos de contacto, si no se crea.
     */
    @Transactional
    public Cliente obtenerOCrearPorEmail(ClienteRequest req) {
        Cliente cliente = clienteRepository.findByEmailIgnoreCase(req.email().trim()).orElseGet(Cliente::new);
        aplicar(cliente, req);
        return clienteRepository.save(cliente);
    }

    private Cliente buscarOFallar(Long id) {
        return clienteRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Cliente", id));
    }

    private void aplicar(Cliente cliente, ClienteRequest req) {
        cliente.setNombre(req.nombre().trim());
        cliente.setApellidos(req.apellidos().trim());
        cliente.setTelefono(req.telefono().trim());
        cliente.setEmail(req.email().trim().toLowerCase());
        cliente.setDireccion(req.direccion().trim());
    }
}
