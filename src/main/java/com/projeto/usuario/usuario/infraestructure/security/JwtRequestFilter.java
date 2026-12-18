package com.projeto.usuario.usuario.infraestructure.security;

import com.projeto.usuario.usuario.infraestructure.enums.TokenType;
import com.projeto.usuario.usuario.infraestructure.handler.GlobalErrorMessage;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

public class JwtRequestFilter extends OncePerRequestFilter {
    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;
    private final String refreshEndpoint;
    private final String validateAuthenticationEndpoint;

    public JwtRequestFilter(
            JwtUtil jwtUtil,
            UserDetailsService userDetailsService,
            String refreshEndpoint,
            String validateAuthenticationEndpoint)
    {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
        this.refreshEndpoint = refreshEndpoint;
        this.validateAuthenticationEndpoint = validateAuthenticationEndpoint;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // O endpoint de refresh deve ser ignorado pelos filtros
        String path = request.getServletPath();
        return refreshEndpoint.equals(path) || validateAuthenticationEndpoint.equals(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        try {
            final String authorizationHeader = request.getHeader("Authorization");

            if(authorizationHeader != null && authorizationHeader.startsWith("Bearer ")){
                final String token = authorizationHeader.substring(7);
                final String username = jwtUtil.extractUsername(token, TokenType.ACCESS);

                if(username != null && SecurityContextHolder.getContext().getAuthentication() == null){
                    UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }

            chain.doFilter(request, response);

        } catch(JwtException | IllegalArgumentException e) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType("application/json");
            response.getWriter().write(
                    buildError(HttpStatus.UNAUTHORIZED, "Token JWT inválido ou expirado"));
        }
    }

    private String buildError(HttpStatus status, String message){
        GlobalErrorMessage globalErrorMessage = new GlobalErrorMessage(status, message);
        ObjectMapper objectMapper = new ObjectMapper();
        return objectMapper.writeValueAsString(globalErrorMessage);
    }
}