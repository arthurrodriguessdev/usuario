package com.projeto.usuario.usuario.infraestructure.security;

import com.projeto.usuario.usuario.infraestructure.enums.TokenType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;

@Service
public class JwtUtil {
    @Value("${secretKey}")
    private String secretKey;

    private static final long TIME_VALIDATE_REFRESH_TOKEN = 7 * 24 * 60 * 60;
    private static final long TIME_VALIDATE_ACCESS_TOKEN = 10 * 60;
    private static final String TOKEN_TYPE_CLAIM = "type";

    private SecretKey getSecretKey(){
        byte[] key = Base64.getDecoder().decode(secretKey);
        return Keys.hmacShaKeyFor(key);
    }

    private String generateToken(String username, TokenType tokenType, long timeValidate) {
        return Jwts.builder()
                .subject(username)
                .claim(TOKEN_TYPE_CLAIM, tokenType.toString().toLowerCase())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + (timeValidate * 1000L)))
                .signWith(getSecretKey())
                .compact();
    }

    public String generateAccessToken(String username){
        return generateToken(username, TokenType.ACCESS, TIME_VALIDATE_ACCESS_TOKEN);
    }

    public String generateRefreshToken(String username){
        return generateToken(username, TokenType.REFRESH, TIME_VALIDATE_REFRESH_TOKEN);
    }

    public Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSecretKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUsername(String token, TokenType expectedType) {
        Claims claims = extractClaims(token);
        String actualType = claims.get(TOKEN_TYPE_CLAIM, String.class);

        // Verifica se tem o mesmo type (access ou refresh)
        if (!expectedType.toString().toLowerCase().equals(actualType)) {
            throw new IllegalArgumentException("Tipo de token inválido");
        }

        return claims.getSubject();
    }
}
