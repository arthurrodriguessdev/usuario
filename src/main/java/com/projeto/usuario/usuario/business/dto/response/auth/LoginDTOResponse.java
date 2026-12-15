package com.projeto.usuario.usuario.business.dto.response.auth;

public record LoginDTOResponse(
        String accessToken,
        String refreshToken
){}
