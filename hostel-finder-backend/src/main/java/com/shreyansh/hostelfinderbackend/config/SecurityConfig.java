package com.shreyansh.hostelfinderbackend.config;

import com.shreyansh.hostelfinderbackend.security.JwtAuthFilter;
import com.shreyansh.hostelfinderbackend.security.ServiceTokenFilter;
import com.shreyansh.hostelfinderbackend.security.ServiceTokenVerifier;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final ServiceTokenVerifier serviceTokenVerifier;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // Authentication endpoints
                        .requestMatchers("/users/register", "/users/login").permitAll()

                        // Authenticated user's own hostels
                        // Must come BEFORE /hostels/**
                        .requestMatchers("/hostels/my").authenticated()

                        // Public hostel browsing
                        .requestMatchers(HttpMethod.GET, "/hostels/**").permitAll()

                        // Public review viewing
                        .requestMatchers(
                                HttpMethod.GET,
                                "/hostels/{hostelId}/reviews"
                        ).permitAll()

                        // OWNER-only hostel management
                        .requestMatchers(HttpMethod.POST, "/hostels").hasRole("OWNER")
                        .requestMatchers(HttpMethod.PUT, "/hostels/*").hasRole("OWNER")
                        .requestMatchers(HttpMethod.DELETE, "/hostels/*").hasRole("OWNER")

                        // Booking Service only: needs a valid service token, never a user token
                        .requestMatchers("/internal/**").hasAuthority(ServiceTokenFilter.AUTHORITY)
                        // ADMIN-only endpoints
                        .requestMatchers("/admin/**").hasRole("ADMIN")

                        // Authenticated review operations
                        .requestMatchers(
                                HttpMethod.POST,
                                "/hostels/{hostelId}/reviews"
                        ).authenticated()

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/reviews/{reviewId}"
                        ).authenticated()

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/reviews/{reviewId}"
                        ).authenticated()

                        // Authenticated favorites
                        .requestMatchers(
                                HttpMethod.POST,
                                "/hostels/{hostelId}/favorite"
                        ).authenticated()

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/hostels/{hostelId}/favorite"
                        ).authenticated()

                        .requestMatchers(
                                HttpMethod.GET,
                                "/users/me/favorites"
                        ).authenticated()

                        // Allow Spring error handling
                        .requestMatchers("/error").permitAll()

                        // Everything else requires authentication
                        .anyRequest().authenticated()

                )

                .addFilterBefore(
                        jwtAuthFilter,
                        UsernamePasswordAuthenticationFilter.class
                )
                .addFilterAfter(
                        new ServiceTokenFilter(serviceTokenVerifier),
                        JwtAuthFilter.class
                );

        return http.build();
    }
}