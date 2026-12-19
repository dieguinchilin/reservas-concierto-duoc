
package cl.duoc.bff.reservas;

import java.util.List;
import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    @Value("${azure.audience}")
    private String audience;

    @Value("${azure.scope}")
    private String scope;

    @Value("${azure.policy}")
    private String policy;

    @Value("${azure.admin-oid:}")
    private String adminOid;

    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
    private String issuer;

    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
    private String jwkSetUri;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(
            List.of("http://localhost:5501"));

        config.setAllowedMethods(
            List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        config.setAllowedHeaders(
            List.of("Authorization", "Content-Type"));

        config.setExposedHeaders(
            List.of("Content-Disposition", "X-Reserva-Id"));

        config.setAllowCredentials(false);
        config.setMaxAge(300L);

        UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", config);

        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
            .cors(cors -> cors.configurationSource(
                corsConfigurationSource()))

            .csrf(csrf -> csrf.disable())

            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(auth -> auth

                .requestMatchers(HttpMethod.OPTIONS, "/**")
                    .permitAll()

                .requestMatchers("/actuator/health")
                    .permitAll()

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/bff/eventos",
                    "/api/bff/compras/resumen",
                    "/api/bff/reservas/descargar")
                    .hasAnyRole("CLIENTE", "ADMIN")

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/bff/compras/confirmar")
                    .hasAnyRole("CLIENTE", "ADMIN")

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/bff/tickets/consumir",
                    "/api/bff/eventos")
                    .hasRole("ADMIN")

                .anyRequest().denyAll()
            )
            .oauth2ResourceServer(oauth -> oauth
                .jwt(jwt -> jwt
                    .jwtAuthenticationConverter(token -> {

                        String oid =
                            token.getClaimAsString("oid");

                        if (oid == null || oid.isBlank()) {
                            oid = token.getSubject();
                        }

                        String rol = "ROLE_CLIENTE";

                        if (!adminOid.isBlank()
                                && adminOid.equals(oid)) {
                            rol = "ROLE_ADMIN";
                        }

                        return new JwtAuthenticationToken(
                            token,
                            List.of(
                                new SimpleGrantedAuthority(rol)),
                            oid
                        );
                    })
                )
            );

        return http.build();
    }

    @Bean
    public JwtDecoder jwtDecoder() {

        NimbusJwtDecoder decoder =
            NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .build();

        OAuth2TokenValidator<Jwt> validator = token -> {

            String tokenScope =
                token.getClaimAsString("scp");

            String tokenPolicy =
                token.getClaimAsString("tfp");

            if (tokenPolicy == null) {
                tokenPolicy =
                    token.getClaimAsString("acr");
            }

            String oid = token.getClaimAsString("oid");

            if (oid == null || oid.isBlank()) {
                oid = token.getSubject();
            }

            boolean validAudience =
                token.getAudience() != null
                && token.getAudience().contains(audience);

            boolean validScope =
                tokenScope != null
                && Arrays.asList(tokenScope.split("\\s+"))
                    .contains(scope);

            boolean validPolicy =
                policy.equalsIgnoreCase(tokenPolicy);

            boolean validIdentity =
                oid != null && !oid.isBlank();

            if (validAudience && validScope
                    && validPolicy && validIdentity) {

                return OAuth2TokenValidatorResult.success();
            }

            return OAuth2TokenValidatorResult.failure(
                new OAuth2Error(
                    "invalid_token",
                    "Token de Azure no autorizado",
                    null
                )
            );
        };

        decoder.setJwtValidator(
            new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                validator
            )
        );

        return decoder;
    }
}