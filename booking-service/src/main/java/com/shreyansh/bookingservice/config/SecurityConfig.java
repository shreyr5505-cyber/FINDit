package com.shreyansh.bookingservice.config;

import com.shreyansh.bookingservice.security.ApiSecurityErrors;
import com.shreyansh.bookingservice.security.JwtAuthFilter;
import com.shreyansh.bookingservice.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Stateless JWT security. Booking Service has no users, login or registration of its own: tokens
 * come from the Hostel Service. Only /health (and Boot's /error) is public; the student booking
 * endpoints need role STUDENT; /owner/** needs role OWNER; everything else needs authentication
 * (admin endpoints get their own rules in a later stage).
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService) throws Exception {

        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/health").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/swagger-ui.html").permitAll()
                        .requestMatchers("/swagger-ui/**").permitAll()
                        .requestMatchers("/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/bookings").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/bookings/**").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.PATCH, "/bookings/*/cancel").hasRole("STUDENT")
                        .requestMatchers("/owner/**").hasRole("OWNER")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new ApiSecurityErrors.JsonAuthenticationEntryPoint())
                        .accessDeniedHandler(new ApiSecurityErrors.JsonAccessDeniedHandler()))
                .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
