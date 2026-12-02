package pe.edu.unsm.imssdarm.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;
import pe.edu.unsm.imssdarm.repository.Db;
import pe.edu.unsm.imssdarm.security.CredentialVault;

import static pe.edu.unsm.imssdarm.util.Input.map;

@Configuration
public class SecurityConfig {
    @Getter
    public static final class Principal extends User {
        private final long id;
        private final String identity;
        private final String revision;

        public Principal(long id, String identity, String username, CredentialVault.Credential credential) {
            super(username, credential.hash(), AuthorityUtils.createAuthorityList("ADMINISTRATIVO"));
            this.id = id;
            this.identity = identity;
            this.revision = credential.revision();
        }
    }

    @Bean
    PasswordEncoder passwordEncoder() { return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8(); }

    @Bean
    UserDetailsService userDetails(Db db, CredentialVault vault) {
        return username -> {
            var row = db.optional("""
                SELECT id, identidad_auth, nombre_usuario FROM usuario_administrativo
                WHERE nombre_usuario=:username AND archivado_en IS NULL
                """, map("username", username));
            if (row.isEmpty()) throw new UsernameNotFoundException("Credenciales inválidas.");
            var account = row.get();
            String identity = (String) account.get("identidad_auth");
            var credential = vault.get(identity);
            if (credential == null) throw new UsernameNotFoundException("Credenciales inválidas.");
            return new Principal(Db.number(account, "id"), identity, (String) account.get("nombre_usuario"), credential);
        };
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, ObjectMapper mapper) throws Exception {
        return http
            .cors(cors -> {})
            .requestCache(cache -> cache.disable())
            .authorizeHttpRequests(registry -> registry
                .requestMatchers(HttpMethod.GET, "/api/auth/csrf", "/api/salud").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                .anyRequest().authenticated())
            .formLogin(login -> login.loginProcessingUrl("/api/auth/login")
                .successHandler((req, res, auth) -> res.setStatus(204))
                .failureHandler((req, res, ex) -> error(res, mapper, 401, "CREDENCIALES_INVALIDAS", "Usuario o contraseña incorrectos.")))
            .logout(logout -> logout.logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((req, res, auth) -> res.setStatus(204))
                .deleteCookies("IMSSDARM_SESSION"))
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((req, res, ex) -> error(res, mapper, 401, "SESION_REQUERIDA", "Inicie sesión."))
                .accessDeniedHandler((req, res, ex) -> error(res, mapper, 403, "ACCESO_DENEGADO", "Permiso insuficiente o token CSRF inválido.")))
            .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${imssdarm.cors-origins}") String origins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList());
        cors.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "X-CSRF-TOKEN", "Idempotency-Key"));
        cors.setExposedHeaders(List.of("Content-Disposition", "Location"));
        cors.setAllowCredentials(true);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    private void error(HttpServletResponse response, ObjectMapper mapper, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        mapper.writeValue(response.getOutputStream(), map("codigo", code, "mensaje", message));
    }
}
