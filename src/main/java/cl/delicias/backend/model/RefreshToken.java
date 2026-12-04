package cl.delicias.backend.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Registro de cada refresh token emitido (por su identificador "jti"). Permite revocarlos
 * (logout, rotación, detección de reutilización) aunque el JWT en sí siga siendo válido criptográficamente.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String jti;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private Instant expiraEn;

    @Column(nullable = false)
    private boolean revocado = false;

    public RefreshToken() {
    }

    public RefreshToken(String jti, Usuario usuario, Instant expiraEn) {
        this.jti = jti;
        this.usuario = usuario;
        this.expiraEn = expiraEn;
    }

    public Long getId() { return id; }
    public String getJti() { return jti; }
    public Usuario getUsuario() { return usuario; }
    public Instant getExpiraEn() { return expiraEn; }
    public boolean isRevocado() { return revocado; }
    public void setRevocado(boolean revocado) { this.revocado = revocado; }
}
