
package com.expenseflow.expenseflow.security;

import com.expenseflow.expenseflow.entity.User;
import com.expenseflow.expenseflow.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserRepository userRepository) {

        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        // Continue if Bearer token is not provided.
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7).trim();

        // Reject an empty Bearer token.
        if (token.isEmpty()) {
            SecurityContextHolder.clearContext();
            filterChain.doFilter(request, response);
            return;
        }

        try {

            // Validate JWT.
            if (!jwtService.isTokenValid(token)) {
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }

            String email = jwtService.extractUsername(token);
            String tokenRole = jwtService.extractRole(token);

            if (email != null &&
                    !email.isBlank() &&
                    tokenRole != null &&
                    !tokenRole.isBlank() &&
                    SecurityContextHolder.getContext()
                            .getAuthentication() == null) {

                // Retrieve user from database.
                User user = userRepository.findByEmail(email)
                        .orElse(null);

                if (user != null &&
                        Boolean.TRUE.equals(user.getIsActive()) &&
                        user.getRole() != null &&
                        tokenRole.equals(user.getRole().getRoleName())) {

                    // Create authenticated user.
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    email,
                                    null,
                                    List.of(
                                            new SimpleGrantedAuthority(
                                                    "ROLE_" + tokenRole
                                            )
                                    )
                            );

                    authentication.setDetails(
                            new WebAuthenticationDetailsSource()
                                    .buildDetails(request)
                    );

                    // Set security context.
                    SecurityContext context =
                            SecurityContextHolder.createEmptyContext();

                    context.setAuthentication(authentication);

                    SecurityContextHolder.setContext(context);
                }
            }

        } catch (io.jsonwebtoken.JwtException |
                 IllegalArgumentException ex) {

            // Invalid, expired or malformed token.
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
