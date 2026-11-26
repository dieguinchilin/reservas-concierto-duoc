package cl.duoc.ejemplo.ms.administracion.archivos.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String CLIENTE = "CLIENTE";
    private static final String RUTA_TICKET =
            "/api/reservas/ticket";

    @Value("${APP_CLIENTE_PASSWORD:}")
    private String clientePassword;

    @Value("${APP_ADMIN_PASSWORD:}")
    private String adminPassword;

    @Bean
    @Profile("!local")
    public SecurityFilterChain jwtSecurity(HttpSecurity http)
            throws Exception {

        http
            .csrf(Customizer.withDefaults())
            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.POST, RUTA_TICKET)
                    .hasAnyRole(CLIENTE, ADMIN)
                .anyRequest().hasRole(ADMIN))
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(Customizer.withDefaults()));

        return http.build();
    }

    @Bean
    @Profile("local")
    public SecurityFilterChain localSecurity(HttpSecurity http)
            throws Exception {

        http
            .csrf(Customizer.withDefaults())
            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.POST, RUTA_TICKET)
                    .hasAnyRole(CLIENTE, ADMIN)
                .anyRequest().hasRole(ADMIN))
            .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    @Profile("local")
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Profile("local")
    public UserDetailsService usuarios(PasswordEncoder encoder) {

        if (clientePassword == null
                || clientePassword.isBlank()
                || adminPassword == null
                || adminPassword.isBlank()) {

            throw new IllegalStateException(
                "Debe configurar las contraseñas de los usuarios locales");
        }

        UserDetails cliente = User.builder()
                .username("cliente")
                .password(encoder.encode(clientePassword))
                .roles(CLIENTE)
                .build();

        UserDetails administrador = User.builder()
                .username("admin")
                .password(encoder.encode(adminPassword))
                .roles(ADMIN)
                .build();

        return new InMemoryUserDetailsManager(
                cliente, administrador);
    }
}