package dev.samuelneves.mensalli.auth;

import dev.samuelneves.mensalli.auth.AuthDtos.*;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.NotFoundException;
import dev.samuelneves.mensalli.tenant.Tenant;
import dev.samuelneves.mensalli.tenant.TenantRepository;
import dev.samuelneves.mensalli.usuario.Usuario;
import dev.samuelneves.mensalli.usuario.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private final TenantRepository tenants;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final SecureRandom random = new SecureRandom();

    public AuthService(TenantRepository tenants, UsuarioRepository usuarios,
                       PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.tenants = tenants;
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    /** Cria o negócio (tenant) e o usuário dono numa única transação. */
    @Transactional
    public TokenResponse registrar(RegistrarRequest req) {
        String email = req.email().trim().toLowerCase();
        if (usuarios.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("Já existe uma conta com este e-mail");
        }

        Tenant tenant = new Tenant();
        tenant.setNome(req.nomeNegocio().trim());
        tenant.setWebhookToken(gerarToken());
        tenants.save(tenant);

        Usuario usuario = new Usuario();
        usuario.setTenantId(tenant.getId());
        usuario.setNome(req.nome().trim());
        usuario.setEmail(email);
        usuario.setSenhaHash(passwordEncoder.encode(req.senha()));
        usuarios.save(usuario);

        return new TokenResponse(tokenService.gerar(usuario), toResponse(usuario, tenant));
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest req) {
        Usuario usuario = usuarios.findByEmailIgnoreCase(req.email().trim())
                .filter(u -> passwordEncoder.matches(req.senha(), u.getSenhaHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos"));
        Tenant tenant = tenants.findById(usuario.getTenantId()).orElseThrow();
        return new TokenResponse(tokenService.gerar(usuario), toResponse(usuario, tenant));
    }

    @Transactional(readOnly = true)
    public UsuarioResponse me(UUID userId) {
        Usuario usuario = usuarios.findById(userId)
                .orElseThrow(() -> new NotFoundException("Usuário não encontrado"));
        Tenant tenant = tenants.findById(usuario.getTenantId()).orElseThrow();
        return toResponse(usuario, tenant);
    }

    private UsuarioResponse toResponse(Usuario u, Tenant t) {
        return new UsuarioResponse(u.getId(), u.getNome(), u.getEmail(), t.getId(), t.getNome());
    }

    private String gerarToken() {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
