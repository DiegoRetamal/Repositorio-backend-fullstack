package cl.delicias.backend.config;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Autorización por rol. Regla general: todo lo que no esté listado explícitamente exige estar autenticado
 * ("denegar por defecto"). Sin sesiones ni cookies: cada petición se autentica solo con su JWT.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Convierte el claim "roles" del JWT en autoridades ROLE_xxx de Spring Security. */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(JwtConfig.CLAIM_ROLES);
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationConverter converter,
                                                   RestAuthenticationEntryPoint entryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)   // sin cookies de sesión no hay CSRF que prevenir
                .cors(Customizer.withDefaults())          // usa CorsConfig (orígenes permitidos)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h.frameOptions(f -> f.sameOrigin())) // necesario solo para la consola H2 (desarrollo)
                .authorizeHttpRequests(auth -> auth
                        // --- Público ---
                        .requestMatchers(antMatcher(HttpMethod.OPTIONS, "/**")).permitAll()
                        .requestMatchers(antMatcher(HttpMethod.POST, "/api/auth/register"),
                                antMatcher(HttpMethod.POST, "/api/auth/login"),
                                antMatcher(HttpMethod.POST, "/api/auth/refresh"),
                                antMatcher(HttpMethod.POST, "/api/auth/logout")).permitAll()
                        .requestMatchers(antMatcher(HttpMethod.GET, "/api/pizzas/**")).permitAll()
                        .requestMatchers(antMatcher(HttpMethod.GET, "/api/estado")).permitAll()
                        .requestMatchers(antMatcher("/swagger-ui.html"), antMatcher("/swagger-ui/**"),
                                antMatcher("/v3/api-docs/**")).permitAll()
                        .requestMatchers(antMatcher("/h2-console/**")).permitAll()
                        // --- Solo ADMIN ---
                        .requestMatchers(antMatcher(HttpMethod.POST, "/api/pizzas/**"),
                                antMatcher(HttpMethod.PUT, "/api/pizzas/**"),
                                antMatcher(HttpMethod.DELETE, "/api/pizzas/**")).hasRole("ADMIN")
                        .requestMatchers(antMatcher("/api/clientes/**"), antMatcher("/api/usuarios/**")).hasRole("ADMIN")
                        .requestMatchers(antMatcher(HttpMethod.GET, "/api/pedidos")).hasRole("ADMIN")
                        .requestMatchers(antMatcher(HttpMethod.PUT, "/api/pedidos/**"),
                                antMatcher(HttpMethod.PATCH, "/api/pedidos/**"),
                                antMatcher(HttpMethod.DELETE, "/api/pedidos/**")).hasRole("ADMIN")
                        // --- Usuario autenticado (CLIENTE o ADMIN) ---
                        .requestMatchers(antMatcher(HttpMethod.POST, "/api/pedidos")).hasAnyRole("CLIENTE", "ADMIN")
                        .requestMatchers(antMatcher(HttpMethod.GET, "/api/pedidos/**")).authenticated()
                        .requestMatchers(antMatcher(HttpMethod.GET, "/api/auth/me")).authenticated()
                        // --- Todo lo demás: autenticado ---
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }
}
