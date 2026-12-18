package cl.duoc.ejemplo.ms.administracion.archivos.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String CLIENTE = "CLIENTE";

    private static final String RUTA_DESCARGA =
            "/api/reservas/descargar";

    private static final String API_AUDIENCE =
            "8e66f847-180f-4c4e-ab3c-df7f6139c820";

    @Value("${APP_CLIENTE_PASSWORD:}")
    private String clientePassword;

    @Value("${APP_ADMIN_PASSWORD:}")
    private String adminPassword;

    @Value("${AZURE_ADMIN_OID:}")
    private String azureAdminOid;

    @Bean
    @Profile("!local")
    public SecurityFilterChain jwtSecurity(HttpSecurity http)
            throws Exception {

        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    HttpMethod.GET, RUTA_DESCARGA)
                    .hasAnyRole(CLIENTE, ADMIN)

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/eventos/disponibles",
                    "/api/eventos/{id}",
                    "/api/eventos/{id}/resumen",
                    "/api/compras/resumen")
                    .hasAnyRole(CLIENTE, ADMIN)

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/compras/confirmar")
                    .hasAnyRole(CLIENTE, ADMIN)

                .requestMatchers(
                    HttpMethod.POST, "/api/eventos")
                    .hasRole(ADMIN)

                .anyRequest().hasRole(ADMIN))

            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt
                    .jwtAuthenticationConverter(
                        jwtAuthenticationConverter())));

        return http.build();
    }

    @Bean
    @Profile("!local")
    public JwtAuthenticationConverter
            jwtAuthenticationConverter() {

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {

            String oid = jwt.getClaimAsString("oid");
            String sub = jwt.getSubject();
            String scope = jwt.getClaimAsString("scp");
            String policy = jwt.getClaimAsString("tfp");

            if (policy == null || policy.isBlank()) {
                policy = jwt.getClaimAsString("acr");
            }

            if (jwt.getAudience() == null
                    || !jwt.getAudience().contains(API_AUDIENCE)
                    || scope == null
                    || !List.of(scope.split("\\s+"))
                        .contains("access_as_user")
                    || !"B2C_1_reservas_login"
                        .equalsIgnoreCase(policy)) {

                return List.of();
            }

            String userId = oid;

            if (userId == null || userId.isBlank()) {
                userId = sub;
            }

            if (userId == null || userId.isBlank()) {
                return List.of();
            }

            if (!azureAdminOid.isBlank()
                    && userId.equalsIgnoreCase(
                        azureAdminOid.trim())) {

                return List.of(
                    new SimpleGrantedAuthority("ROLE_ADMIN"));
            }

            return List.of(
                new SimpleGrantedAuthority("ROLE_CLIENTE"));
        });

        return converter;
    }

    @Bean
    @Profile("local")
    public SecurityFilterChain localSecurity(HttpSecurity http)
            throws Exception {

        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    HttpMethod.GET, RUTA_DESCARGA)
                    .hasAnyRole(CLIENTE, ADMIN)

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/eventos/disponibles",
                    "/api/eventos/{id}",
                    "/api/eventos/{id}/resumen",
                    "/api/compras/resumen")
                    .hasAnyRole(CLIENTE, ADMIN)

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/compras/confirmar")
                    .hasAnyRole(CLIENTE, ADMIN)

                .requestMatchers(
                    HttpMethod.POST, "/api/eventos")
                    .hasRole(ADMIN)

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
    public UserDetailsService usuarios(
            PasswordEncoder encoder) {

        if (clientePassword == null
                || clientePassword.isBlank()
                || adminPassword == null
                || adminPassword.isBlank()) {

            throw new IllegalStateException(
                "Debe configurar las contrasenas de los usuarios locales");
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