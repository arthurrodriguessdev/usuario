package com.projeto.usuario.usuario.business.dto.request.auth;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenDTORequest(
        @NotBlank(message = "O refresh token não pode ficar em branco.")
        String refreshToken
){}