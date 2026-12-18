package cl.duoc.consumidor.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${AZURE_ADMIN_OID:3fd3877e-2113-4e26-aada-f74c5eb49086}")
    private String adminOid;

    private static final String AUDIENCE =
            "8e66f847-180f-4c4e-ab3c-df7f6139c820";

    private static final String POLICY =
            "B2C_1_reservas_login";

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
            .csrf(csrf -> csrf.disable())

            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/tickets/consumir")
                .hasRole("ADMIN")

                .anyRequest().denyAll()
            )

            .oauth2ResourceServer(oauth2 ->
                oauth2.jwt(jwt ->
                    jwt.jwtAuthenticationConverter(
                        this::convertirToken)));

        return http.build();
    }

    private JwtAuthenticationToken convertirToken(Jwt jwt) {

        String oid = jwt.getClaimAsString("oid");

        if (oid == null || oid.isBlank()) {
            oid = jwt.getSubject();
        }

        String policy = jwt.getClaimAsString("tfp");

        if (policy == null) {
            policy = jwt.getClaimAsString("acr");
        }

        String scope = jwt.getClaimAsString("scp");

        boolean scopeValido = scope != null
                && List.of(scope.split("\\s+"))
                       .contains("access_as_user");

        boolean tokenValido =
                jwt.getAudience().contains(AUDIENCE)
                && POLICY.equalsIgnoreCase(policy)
                && scopeValido
                && oid != null
                && !oid.isBlank();

        if (!tokenValido) {

            throw new org.springframework.security.oauth2
                .core.OAuth2AuthenticationException(
                    "invalid_token");
        }

        String rol = adminOid.equals(oid)
                ? "ROLE_ADMIN"
                : "ROLE_CLIENTE";

        return new JwtAuthenticationToken(
                jwt,
                List.of(new SimpleGrantedAuthority(rol)),
                oid);
    }
}