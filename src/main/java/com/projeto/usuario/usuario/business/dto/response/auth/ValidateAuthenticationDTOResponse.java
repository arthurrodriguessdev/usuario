package com.projeto.usuario.usuario.business.dto.response.auth;

public record ValidateAuthenticationDTOResponse(
        boolean authenticated,
        String accessToken,
        String refeshToken
){}