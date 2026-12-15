package com.projeto.usuario.usuario.business.dto.response.usuario;

import com.projeto.usuario.usuario.business.dto.response.endereco.EnderecoResponseDTO;
import com.projeto.usuario.usuario.business.dto.response.telefone.TelefoneResponseDTO;

import java.util.List;

public record UsuarioResponseDTO(
        Long id,
        String nome,
        String email,
        List<EnderecoResponseDTO> enderecos,
        List<TelefoneResponseDTO> telefones
) {}
