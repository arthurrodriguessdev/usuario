package com.projeto.usuario.usuario.business;

import com.projeto.usuario.usuario.business.converter.UsuarioMapper;
import com.projeto.usuario.usuario.business.dto.request.auth.LoginRequestDTO;
import com.projeto.usuario.usuario.business.dto.request.auth.RefreshTokenDTORequest;
import com.projeto.usuario.usuario.business.dto.request.endereco.EnderecoRequestDTO;
import com.projeto.usuario.usuario.business.dto.request.telefone.TelefoneRequestDTO;
import com.projeto.usuario.usuario.business.dto.request.usuario.UsuarioRequestDTO;
import com.projeto.usuario.usuario.business.dto.response.auth.LoginDTOResponse;
import com.projeto.usuario.usuario.business.dto.response.auth.ValidateAuthenticationDTOResponse;
import com.projeto.usuario.usuario.business.dto.response.endereco.EnderecoResponseDTO;
import com.projeto.usuario.usuario.business.dto.response.telefone.TelefoneResponseDTO;
import com.projeto.usuario.usuario.business.dto.response.usuario.UsuarioResponseDTO;
import com.projeto.usuario.usuario.exception.ConflictException;
import com.projeto.usuario.usuario.exception.ResourceNotFound;
import com.projeto.usuario.usuario.exception.UnauthorizedException;
import com.projeto.usuario.usuario.infraestructure.entity.Endereco;
import com.projeto.usuario.usuario.infraestructure.entity.Telefone;
import com.projeto.usuario.usuario.infraestructure.entity.Usuario;
import com.projeto.usuario.usuario.infraestructure.enums.TokenType;
import com.projeto.usuario.usuario.infraestructure.repository.EnderecoRepository;
import com.projeto.usuario.usuario.infraestructure.repository.TelefoneRepository;
import com.projeto.usuario.usuario.infraestructure.repository.UsuarioRepository;
import com.projeto.usuario.usuario.infraestructure.security.JwtUtil;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final EnderecoRepository enderecoRepository;
    private final TelefoneRepository telefoneRepository;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;
    private static final String USUARIO_NOT_FOUND_MESSAGE = "Usuário não encontrado";

    // Métodos auxiliares de busca
    private Usuario getUsuarioById(Long id){
        return usuarioRepository.findById(id).orElseThrow(
                ()-> new ResourceNotFound(USUARIO_NOT_FOUND_MESSAGE));
    }

    private Usuario getUsuarioByEmail(String email){
        return usuarioRepository.findByEmail(email).orElseThrow(
                () -> new ResourceNotFound(USUARIO_NOT_FOUND_MESSAGE)
        );
    }

    private Endereco getEnderecoById(Long id){
        return enderecoRepository.findById(id).orElseThrow(
                () -> new ResourceNotFound("Endereço não encontrado."));
    }

    private Telefone getTelefoneById(Long id){
        return telefoneRepository.findById(id).orElseThrow(
                () -> new ResourceNotFound("Telefone não encontrado."));
    }

    private Usuario getUsuarioAutenticado(UserDetails authenticatedUser){
        return getUsuarioByEmail(authenticatedUser.getUsername());
    }

    public UsuarioResponseDTO salvarUsuario(UsuarioRequestDTO usuarioRequestDTO){
        if(usuarioRepository.existsByEmail(usuarioRequestDTO.email())) {
            throw new ConflictException("Já existe um usuário cadastrado com o e-mail informado");
        }

        Usuario usuarioSalvar = usuarioMapper.toEntity(usuarioRequestDTO);
        usuarioSalvar.setSenha(passwordEncoder.encode(usuarioRequestDTO.senha()));
        associarDependentes(usuarioSalvar);
        return usuarioMapper.toResponse(usuarioRepository.save(usuarioSalvar));
    }

    public UsuarioResponseDTO buscarUsuario(Long id, UserDetails authenticatedUser){
        Usuario usuario = getUsuarioById(id);
        verificarProprietario(usuario, authenticatedUser);
        return usuarioMapper.toResponse(usuario);
    }

    public UsuarioResponseDTO buscarUsuarioPorEmail(String email, UserDetails authenticatedUser){
        if(!email.equals(authenticatedUser.getUsername())){
            throw new ResourceNotFound(USUARIO_NOT_FOUND_MESSAGE);
        }
        return usuarioMapper.toResponse(getUsuarioByEmail(email));
    }

    public void deletarUsuario(Long id, UserDetails authenticatedUser){
        verificarProprietario(getUsuarioById(id), authenticatedUser);
        usuarioRepository.deleteById(id);
    }

    public UsuarioResponseDTO atualizarDadosUsuario(
            UsuarioRequestDTO usuarioRequestDTO,
            Long id,
            UserDetails authenticatedUser
    ){
        Usuario usuarioEntity = getUsuarioById(id);
        verificarProprietario(usuarioEntity, authenticatedUser);
        if(usuarioRequestDTO.senha() != null){
            usuarioEntity.setSenha(passwordEncoder.encode(usuarioRequestDTO.senha()));
        }

        usuarioMapper.updateUsuario(usuarioRequestDTO, usuarioEntity);
        return usuarioMapper.toResponse(usuarioRepository.save(usuarioEntity));
    }

    public EnderecoResponseDTO atualizarDadosEndereco(
            Long idEndereco,
            EnderecoRequestDTO enderecoRequestDTO,
            UserDetails authenticatedUser
    ){
        Endereco endereco = getEnderecoById(idEndereco);
        verificarProprietario(endereco.getUsuario(), authenticatedUser, "Endereço não encontrado.");
        usuarioMapper.updateEndereco(enderecoRequestDTO, endereco);
        return usuarioMapper.toResponse(enderecoRepository.save(endereco));
    }

    public TelefoneResponseDTO atualizarDadosTelefone(
            Long idTelefone,
            TelefoneRequestDTO telefoneRequestDTO,
            UserDetails authenticatedUser
    ){
        Telefone telefone = getTelefoneById(idTelefone);
        verificarProprietario(telefone.getUsuario(), authenticatedUser, "Telefone não encontrado.");
        usuarioMapper.updateTelefone(telefoneRequestDTO, telefone);
        return usuarioMapper.toResponse(telefoneRepository.save(telefone));
    }

    public EnderecoResponseDTO cadastrarEndereco(
            EnderecoRequestDTO enderecoRequestDTO,
            UserDetails authenticatedUser
    ){
        Endereco enderecoEntity = usuarioMapper.toEntity(enderecoRequestDTO);
        enderecoEntity.setUsuario(getUsuarioAutenticado(authenticatedUser));
        Endereco enderecoCadastrado = enderecoRepository.save(enderecoEntity);
        return usuarioMapper.toResponse(enderecoCadastrado);
    }

    public TelefoneResponseDTO cadastrarTelefone(TelefoneRequestDTO telefoneRequestDTO, UserDetails authenticatedUser){
        Telefone telefoneEntity = usuarioMapper.toEntity(telefoneRequestDTO);
        telefoneEntity.setUsuario(getUsuarioAutenticado(authenticatedUser));
        Telefone telefoneCadastrado = telefoneRepository.save(telefoneEntity);
        return usuarioMapper.toResponse(telefoneCadastrado);
    }

    private void associarDependentes(Usuario usuario) {
        if (usuario.getEnderecos() != null) {
            usuario.getEnderecos().forEach(endereco -> endereco.setUsuario(usuario));
        }
        if (usuario.getTelefones() != null) {
            usuario.getTelefones().forEach(telefone -> telefone.setUsuario(usuario));
        }
    }

    private void verificarProprietario(Usuario usuario, UserDetails authenticatedUser){
        verificarProprietario(usuario, authenticatedUser, USUARIO_NOT_FOUND_MESSAGE);
    }

    private void verificarProprietario(Usuario usuario, UserDetails authenticatedUser, String notFoundMessage){
        if(usuario == null || !authenticatedUser.getUsername().equals(usuario.getEmail())){
            throw new ResourceNotFound(notFoundMessage);
        }
    }

    public LoginDTOResponse autenticarUsuario(LoginRequestDTO loginRequestDTO){
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequestDTO.email(), loginRequestDTO.senha()
                    )
            );

            // Gerando o refresh token e o access token
            String accessToken = jwtUtil.generateAccessToken(authentication.getName());
            String refreshToken = jwtUtil.generateRefreshToken(authentication.getName());

            log.info("Usuário: {} autenticado com sucesso", loginRequestDTO.email());
            return new LoginDTOResponse(accessToken, refreshToken);

        } catch(BadCredentialsException | UsernameNotFoundException | AuthorizationDeniedException e){
            log.error("Falha na autenticação do usuário {}. Erro: {}", loginRequestDTO.email(), e.getMessage());
            throw new UnauthorizedException("Usuário ou senha inválido", e.getCause());
        }
    }

    public LoginDTOResponse refreshToken(RefreshTokenDTORequest refreshTokenDTORequest){
        String refreshToken = refreshTokenDTORequest.refreshToken();

        try {
            String username = jwtUtil.extractUsername(refreshToken, TokenType.REFRESH);

            String novoAccessToken = jwtUtil.generateAccessToken(username);
            String novoRefreshToken = jwtUtil.generateRefreshToken(username);

            // TODO: invalidar o 'refreshToken' recebido e retornar o 'novoRefreshToken'
            return new LoginDTOResponse(novoAccessToken, novoRefreshToken);

        } catch(JwtException | IllegalArgumentException e){
            throw new UnauthorizedException("Refresh token inválido ou expirado", e);
        }
    }

    /**
     * Valida a autenticação do usuário.
     *
     * O processo de validação segue as seguintes regras:
     * <ul>
     *     <li>Se o access token for válido, retorna um DTO indicando que o usuário está autenticado.</li>
     *     <li>Se o access token estiver expirado, verifica o refresh token e, caso seja válido,
     *         gera novos tokens de acesso e atualização.
     *     </li>
     *     <li>Se os tokens forem inválidos ou ocorrer qualquer outra falha na validação,
     *         retorna um DTO indicando que o usuário não está autenticado.
     *     </li>
     * </ul>
     *
     * @param accessToken token de acesso utilizado para autenticar o usuário.
     * @param refreshToken token utilizado para renovar a autenticação quando o access token expira.
     * @return ValidateAuthenticationDTOResponse contendo o status da autenticação e, quando necessário, os novos tokens gerados.
     */
    public ValidateAuthenticationDTOResponse validateAuthentication(String accessToken, String refreshToken){
        try{
            jwtUtil.extractUsername(accessToken, TokenType.ACCESS);
            return new ValidateAuthenticationDTOResponse(true, null, null);

        } catch(ExpiredJwtException exception){
            try {
                jwtUtil.extractUsername(refreshToken, TokenType.REFRESH);
                LoginDTOResponse newTokens = this.refreshToken(new RefreshTokenDTORequest(refreshToken));
                return new ValidateAuthenticationDTOResponse(
                        true,
                        newTokens.accessToken(),
                        newTokens.refreshToken()
                );

            } catch(Exception internException){
                return new ValidateAuthenticationDTOResponse(false, null, null);
            }

        } catch(Exception exception){
            return new ValidateAuthenticationDTOResponse(false, null, null);
        }
    }
}