package com.shreyansh.hostelfinderbackend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Authenticates calls to /internal/** and nothing else. Anything the user-token filter decided
 * earlier in the chain is thrown away first, so a user token, whatever its role, can never reach
 * an internal endpoint. A valid service token gets exactly one authority, INTERNAL_SERVICE.
 *
 * Created by SecurityConfig (not a Spring component), so it only runs in the security chain.
 */
public class ServiceTokenFilter extends OncePerRequestFilter {

    public static final String AUTHORITY = "INTERNAL_SERVICE";
    private static final String BEARER_PREFIX = "Bearer ";

    private final ServiceTokenVerifier verifier;

    public ServiceTokenFilter(ServiceTokenVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        SecurityContextHolder.clearContext();

        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER_PREFIX)
                && verifier.isValid(header.substring(BEARER_PREFIX.length()).trim())) {

            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(
                            "booking-service", null, List.of(new SimpleGrantedAuthority(AUTHORITY))));
        }

        filterChain.doFilter(request, response);
    }
}
