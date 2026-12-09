package dev.samuelneves.mensalli.plano;

import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.common.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/planos")
public class PlanoController {

    private static final Set<Integer> PERIODICIDADES = Set.of(1, 3, 6, 12);

    private final PlanoRepository planos;
    private final CurrentUser currentUser;

    public PlanoController(PlanoRepository planos, CurrentUser currentUser) {
        this.planos = planos;
        this.currentUser = currentUser;
    }

    public record PlanoRequest(
            @NotBlank(message = "Informe o nome do plano") @Size(max = 80) String nome,
            @NotNull @DecimalMin(value = "5.00", message = "Valor mínimo de R$ 5,00") BigDecimal valor,
            @NotNull Integer periodicidadeMeses,
            Boolean ativo
    ) {
    }

    public record PlanoResponse(UUID id, String nome, BigDecimal valor, int periodicidadeMeses, boolean ativo) {
        static PlanoResponse of(Plano p) {
            return new PlanoResponse(p.getId(), p.getNome(), p.getValor(), p.getPeriodicidadeMeses(), p.isAtivo());
        }
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<PlanoResponse> listar() {
        return planos.findByTenantIdOrderByNomeAsc(currentUser.tenantId()).stream()
                .map(PlanoResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public PlanoResponse criar(@Valid @RequestBody PlanoRequest req) {
        Plano plano = new Plano();
        plano.setTenantId(currentUser.tenantId());
        aplicar(plano, req);
        return PlanoResponse.of(planos.save(plano));
    }

    @PutMapping("/{id}")
    @Transactional
    public PlanoResponse atualizar(@PathVariable UUID id, @Valid @RequestBody PlanoRequest req) {
        Plano plano = planos.findByIdAndTenantId(id, currentUser.tenantId())
                .orElseThrow(() -> new NotFoundException("Plano não encontrado"));
        aplicar(plano, req);
        return PlanoResponse.of(plano);
    }

    private void aplicar(Plano plano, PlanoRequest req) {
        if (!PERIODICIDADES.contains(req.periodicidadeMeses())) {
            throw new BusinessException("Periodicidade deve ser 1, 3, 6 ou 12 meses");
        }
        plano.setNome(req.nome().trim());
        plano.setValor(req.valor());
        plano.setPeriodicidadeMeses(req.periodicidadeMeses());
        if (req.ativo() != null) plano.setAtivo(req.ativo());
    }
}
