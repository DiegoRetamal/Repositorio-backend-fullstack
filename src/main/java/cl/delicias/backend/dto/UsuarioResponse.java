package cl.delicias.backend.dto;

import cl.delicias.backend.model.Rol;
import cl.delicias.backend.model.Usuario;

/** Nunca incluye el hash de la contraseña. */
public record UsuarioResponse(Long id, String nombre, String email, Rol rol, boolean activo) {

    public static UsuarioResponse of(Usuario u) {
        return new UsuarioResponse(u.getId(), u.getNombre(), u.getEmail(), u.getRol(), u.isActivo());
    }
}
