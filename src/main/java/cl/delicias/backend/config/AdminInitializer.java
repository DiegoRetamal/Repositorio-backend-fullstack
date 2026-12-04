package cl.delicias.backend.config;

import cl.delicias.backend.model.Rol;
import cl.delicias.backend.model.Usuario;
import cl.delicias.backend.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crea el primer administrador (los registros públicos siempre son CLIENTE). */
@Component
@ConditionalOnProperty(name = "app.seed.admin.enabled", havingValue = "true")
public class AdminInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public AdminInitializer(UsuarioRepository usuarios, PasswordEncoder encoder,
                            @Value("${app.seed.admin.email}") String email,
                            @Value("${app.seed.admin.password}") String password) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (usuarios.existsByEmailIgnoreCase(email)) {
            return;
        }
        usuarios.save(new Usuario("Administrador", email.toLowerCase(), encoder.encode(password), Rol.ADMIN));
        log.info("Administrador inicial creado: {} (cambia la clave con la variable ADMIN_PASSWORD)", email);
    }
}
