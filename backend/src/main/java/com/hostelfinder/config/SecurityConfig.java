package com.hostelfinder.config;

import com.hostelfinder.security.JwtAuthFilter;
import com.hostelfinder.service.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtService jwtService;

    /** Comma separated list of allowed browser origins. Empty = same-origin only (no CORS). */
    @Value("${app.cors.allowed-origins:}")
    private String allowedOrigins;

    /** The H2 console is only reachable when it is enabled (dev profile only). */
    @Value("${spring.h2.console.enabled:false}")
    private boolean h2ConsoleEnabled;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable) // stateless JWT API, no cookies
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Anonymous request to a protected URL -> 401 (not the default 403)
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))

                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(antMatcher(HttpMethod.OPTIONS, "/**")).permitAll();

                    // ---- public ----
                    auth.requestMatchers(antMatcher("/auth/**")).permitAll();
                    auth.requestMatchers(antMatcher(HttpMethod.GET, "/hostels/**")).permitAll();
                    auth.requestMatchers(antMatcher(HttpMethod.GET, "/reviews/hostel/**")).permitAll();
                    auth.requestMatchers(antMatcher("/swagger-ui/**"),
                            antMatcher("/swagger-ui.html"),
                            antMatcher("/v3/api-docs/**")).permitAll(); // disabled entirely in prod profile
                    if (h2ConsoleEnabled) {
                        auth.requestMatchers(antMatcher("/h2-console/**")).permitAll();
                    }
                    auth.requestMatchers(antMatcher("/actuator/health/**"),
                            antMatcher("/actuator/health"),
                            antMatcher("/actuator/info")).permitAll();

                    // ---- role based ----
                    auth.requestMatchers(antMatcher("/actuator/**")).hasRole("ADMIN");
                    auth.requestMatchers(antMatcher("/admin/**")).hasRole("ADMIN");
                    auth.requestMatchers(antMatcher(HttpMethod.GET, "/bookings/hostel/**")).hasAnyRole( "ADMIN");
                    auth.requestMatchers(antMatcher(HttpMethod.PATCH, "/bookings/*/status")).hasAnyRole( "ADMIN");
                    auth.requestMatchers(antMatcher(HttpMethod.POST, "/reviews/*/owner-reply")).hasAnyRole("ADMIN");

                    // everything else needs a valid login
                    auth.anyRequest().authenticated();
                })

                .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);

        // The H2 console runs in a frame; keep the default (deny) everywhere else.
        if (h2ConsoleEnabled) {
            http.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
        }

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        // No wildcard fallback any more: an empty list means no cross-origin access is granted.
        config.setAllowedOriginPatterns(origins);

        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
