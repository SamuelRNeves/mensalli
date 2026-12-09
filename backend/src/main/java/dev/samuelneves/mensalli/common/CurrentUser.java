package dev.samuelneves.mensalli.common;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Lê o usuário e o tenant (negócio) do JWT da requisição atual.
 * Todo acesso a dados passa pelo tenantId daqui — é o que isola um cliente do outro.
 */
@Component
public class CurrentUser {

    public static final String CLAIM_TENANT = "tid";

    public UUID tenantId() {
        return UUID.fromString(jwt().getClaimAsString(CLAIM_TENANT));
    }

    public UUID userId() {
        return UUID.fromString(jwt().getSubject());
    }

    private Jwt jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw new IllegalStateException("Requisição sem usuário autenticado");
    }
}
