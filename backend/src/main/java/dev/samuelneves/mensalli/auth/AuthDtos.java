package dev.samuelneves.mensalli.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegistrarRequest(
            @NotBlank(message = "Informe o nome do negócio") @Size(max = 120) String nomeNegocio,
            @NotBlank(message = "Informe seu nome") @Size(max = 120) String nome,
            @NotBlank @Email(message = "E-mail inválido") String email,
            @NotBlank @Size(min = 8, max = 72, message = "A senha precisa ter entre 8 e 72 caracteres") String senha
    ) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String senha
    ) {
    }

    public record TokenResponse(String token, UsuarioResponse usuario) {
    }

    public record UsuarioResponse(UUID id, String nome, String email, UUID tenantId, String nomeNegocio) {
    }
}
