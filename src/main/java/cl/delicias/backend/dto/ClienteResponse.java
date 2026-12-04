package cl.delicias.backend.dto;

import cl.delicias.backend.model.Cliente;

public record ClienteResponse(
        Long id,
        String nombre,
        String apellidos,
        String telefono,
        String email,
        String direccion
) {
    public static ClienteResponse of(Cliente c) {
        return new ClienteResponse(c.getId(), c.getNombre(), c.getApellidos(), c.getTelefono(), c.getEmail(), c.getDireccion());
    }
}
