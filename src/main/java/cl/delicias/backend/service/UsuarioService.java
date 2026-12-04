package cl.delicias.backend.service;

import cl.delicias.backend.dto.UsuarioResponse;
import cl.delicias.backend.exception.RecursoNoEncontradoException;
import cl.delicias.backend.exception.ReglaNegocioException;
import cl.delicias.backend.model.Rol;
import cl.delicias.backend.model.Usuario;
import cl.delicias.backend.repository.RefreshTokenRepository;
import cl.delicias.backend.repository.UsuarioRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Administración de usuarios (solo ADMIN, controlado en SecurityConfig). */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final RefreshTokenRepository refreshTokens;

    public UsuarioService(UsuarioRepository usuarios, RefreshTokenRepository refreshTokens) {
        this.usuarios = usuarios;
        this.refreshTokens = refreshTokens;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return usuarios.findAll().stream().map(UsuarioResponse::of).toList();
    }

    /** El nuevo rol rige desde el próximo access token (máx. 15 min) o al renovar la sesión. */
    @Transactional
    public UsuarioResponse cambiarRol(Long id, Rol rol, Long adminId) {
        Usuario usuario = buscar(id);
        if (usuario.getId().equals(adminId)) {
            throw new ReglaNegocioException("No puedes cambiar tu propio rol");
        }
        usuario.setRol(rol);
        return UsuarioResponse.of(usuarios.save(usuario));
    }

    /** Desactivar a un usuario revoca todas sus sesiones renovables. */
    @Transactional
    public UsuarioResponse cambiarActivo(Long id, boolean activo, Long adminId) {
        Usuario usuario = buscar(id);
        if (usuario.getId().equals(adminId)) {
            throw new ReglaNegocioException("No puedes desactivar tu propia cuenta");
        }
        usuario.setActivo(activo);
        if (!activo) {
            refreshTokens.revocarTodosDelUsuario(id);
        }
        return UsuarioResponse.of(usuarios.save(usuario));
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }
}
