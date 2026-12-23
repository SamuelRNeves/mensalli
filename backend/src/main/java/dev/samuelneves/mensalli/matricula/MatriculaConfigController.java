package dev.samuelneves.mensalli.matricula;

import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.tenant.Tenant;
import dev.samuelneves.mensalli.tenant.TenantRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Liga, desliga e troca o link de matrícula do negócio. */
@RestController
@RequestMapping("/api/matricula")
public class MatriculaConfigController {

    private final TenantRepository tenants;
    private final CurrentUser currentUser;
    private final TransactionTemplate tx;

    public MatriculaConfigController(TenantRepository tenants, CurrentUser currentUser, TransactionTemplate tx) {
        this.tenants = tenants;
        this.currentUser = currentUser;
        this.tx = tx;
    }

    public record LinkMatricula(String slug, boolean ativo) {
    }

    public record AtivarRequest(@NotNull Boolean ativo) {
    }

    @GetMapping
    public LinkMatricula obter() {
        return of(tenants.findById(currentUser.tenantId()).orElseThrow());
    }

    @PutMapping
    public LinkMatricula ativar(@Valid @RequestBody AtivarRequest req) {
        UUID tenantId = currentUser.tenantId();
        return tx.execute(s -> {
            Tenant t = tenants.findById(tenantId).orElseThrow();
            t.setMatriculaAtiva(req.ativo());
            return of(t);
        });
    }

    /** Gera um link novo; o antigo para de funcionar (útil se o link vazou para quem não devia). */
    @PostMapping("/novo-link")
    public LinkMatricula novoLink() {
        UUID tenantId = currentUser.tenantId();
        return tx.execute(s -> {
            Tenant t = tenants.findById(tenantId).orElseThrow();
            t.setMatriculaSlug(Tenant.novoSlug());
            return of(t);
        });
    }

    private static LinkMatricula of(Tenant t) {
        return new LinkMatricula(t.getMatriculaSlug(), t.isMatriculaAtiva());
    }
}
