package com.proyectohoussay.odonto.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.util.Collection;
import java.util.List;

@Configuration
public class SecurityConfiguration {

    @Bean
    SecretKey jwtSecretKey(@Value("${JWT_SECRET_BASE64}") String encodedSecret) {
        final byte[] secret;
        try {
            secret = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "JWT_SECRET_BASE64 must contain a valid Base64-encoded secret.", exception);
        }

        if (secret.length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET_BASE64 must decode to at least 32 bytes for HS256.");
        }

        return new SecretKeySpec(secret, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/auth/password-reset/request",
                                "/api/auth/password-reset/confirm",
                                "/api/health"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/chatbot/config", "/api/chatbot/status").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/obras-sociales").authenticated()
                        .requestMatchers("/api/auth/change-password", "/api/auth/me").authenticated()
                        .requestMatchers("/api/mi-cuenta", "/api/mi-cuenta/**").authenticated()
                        .requestMatchers("/api/chatbot/knowledge", "/api/chatbot/knowledge/**")
                        .hasRole(UserRole.ADMINISTRADOR.name())
                        .requestMatchers(HttpMethod.POST, "/api/chatbot/ask", "/api/chatbot/ilustraciones/*", "/api/chatbot/turnos/reservar")
                        .hasAnyRole(UserRole.PACIENTE.name(), UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(), UserRole.RECEPCIONISTA.name())
                        .requestMatchers(HttpMethod.GET, "/api/chatbot/doctores", "/api/chatbot/turnos/disponibles")
                        .hasAnyRole(UserRole.PACIENTE.name(), UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(), UserRole.RECEPCIONISTA.name())
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**")
                        .permitAll()
                        .requestMatchers("/api/usuarios/**", "/api/reports/**", "/api/finanzas/**", "/api/personal", "/api/personal/**")
                        .hasRole(UserRole.ADMINISTRADOR.name())
                        .requestMatchers("/api/admin/vinculos-paciente/**").hasRole(UserRole.ADMINISTRADOR.name())
                        .requestMatchers("/api/portal-paciente/**").hasRole(UserRole.PACIENTE.name())
                        .requestMatchers("/api/seguimiento/**")
                        .hasAnyRole(UserRole.ADMINISTRADOR.name(), UserRole.ODONTOLOGO.name())
                        .requestMatchers("/api/directorio", "/api/directorio/**")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name())
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/odontologos/**",
                                "/api/especialidades/**")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name())
                        .requestMatchers("/api/odontologos/**", "/api/especialidades/**")
                        .hasRole(UserRole.ADMINISTRADOR.name())
                        .requestMatchers("/api/pacientes/**", "/api/turnos/**")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name())
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/odontograma",
                                "/api/odontograma/**")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name())
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/ia/diagnostico-imagen/catalogo")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.PACIENTE.name())
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/ia/diagnostico-imagen/analizar",
                                "/api/ia/diagnostico-imagen/upload")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.PACIENTE.name())
                        .requestMatchers(
                                "/api/odontograma",
                                "/api/odontograma/**",
                                "/api/historias-clinicas/**",
                                "/api/historias/**",
                                "/api/diagnosticos/**",
                                "/api/tratamientos/**",
                                "/api/ia/**",
                                "/api/ai/**")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name())
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/teletriaje/solicitudes/*/prioridad")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name())
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/teletriaje/citas/*/revocar")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name())
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/teletriaje/citas/agenda")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name())
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/teletriaje/solicitudes")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name())
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/teletriaje/solicitudes/*/reservar")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name())
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/teletriaje/reservas")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name())
                        .requestMatchers("/api/teletriaje/**")
                        .hasAnyRole(
                                UserRole.ADMINISTRADOR.name(),
                                UserRole.ODONTOLOGO.name(),
                                UserRole.RECEPCIONISTA.name(),
                                UserRole.PACIENTE.name())
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(
                                jwtAuthenticationConverter())));

        return http.build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::authoritiesFromRoleClaim);
        return converter;
    }

    private Collection<GrantedAuthority> authoritiesFromRoleClaim(Jwt jwt) {
        return UserRole.from(jwt.getClaimAsString("role"))
                .<Collection<GrantedAuthority>>map(role -> List.of(
                        new SimpleGrantedAuthority("ROLE_" + role.name())))
                .orElseGet(List::of);
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setExposedHeaders(List.of("Authorization"));

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
