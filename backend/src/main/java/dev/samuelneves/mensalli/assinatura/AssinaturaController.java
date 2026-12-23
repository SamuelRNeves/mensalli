package dev.samuelneves.mensalli.assinatura;

import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.common.FormaPagamento;
import dev.samuelneves.mensalli.common.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/assinaturas")
public class AssinaturaController {

    private final AssinaturaRepository assinaturas;
    private final AssinaturaService assinaturaService;
    private final TransactionTemplate tx;
    private final CurrentUser currentUser;

    public AssinaturaController(AssinaturaRepository assinaturas, AssinaturaService assinaturaService,
                                TransactionTemplate tx, CurrentUser currentUser) {
        this.assinaturas = assinaturas;
        this.assinaturaService = assinaturaService;
        this.tx = tx;
        this.currentUser = currentUser;
    }

    public record AssinaturaRequest(
            @NotNull UUID alunoId,
            @NotNull UUID planoId,
            @NotNull @Min(value = 1, message = "Dia entre 1 e 28") @Max(value = 28, message = "Dia entre 1 e 28")
            Integer diaVencimento,
            FormaPagamento formaPagamento,
            LocalDate inicio
    ) {
    }

    public record AssinaturaResponse(UUID id, UUID alunoId, String aluno, UUID planoId, String plano,
                                     BigDecimal valor, int periodicidadeMeses, int diaVencimento,
                                     FormaPagamento formaPagamento, StatusAssinatura status, LocalDate inicio) {
        static AssinaturaResponse of(Assinatura a) {
            return new AssinaturaResponse(a.getId(), a.getAluno().getId(), a.getAluno().getNome(),
                    a.getPlano().getId(), a.getPlano().getNome(), a.getPlano().getValor(),
                    a.getPlano().getPeriodicidadeMeses(), a.getDiaVencimento(), a.getFormaPagamento(),
                    a.getStatus(), a.getInicio());
        }
    }

    @GetMapping
    public List<AssinaturaResponse> listar(@RequestParam(defaultValue = "ATIVA") StatusAssinatura status) {
        return tx.execute(s -> assinaturas.listarPorStatus(currentUser.tenantId(), status).stream()
                .map(AssinaturaResponse::of).toList());
    }

    /**
     * Cria a assinatura e já gera a cobrança se o primeiro vencimento cair na janela de antecedência.
     * Sem @Transactional aqui de propósito: a assinatura é gravada (commit) antes de gerar a cobrança,
     * e a cobrança é gravada antes de ir ao Asaas.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssinaturaResponse criar(@Valid @RequestBody AssinaturaRequest req) {
        var resultado = assinaturaService.criarEGerarCobranca(currentUser.tenantId(), new AssinaturaService.Pedido(
                req.alunoId(), req.planoId(), req.diaVencimento(), req.formaPagamento(), req.inicio()));
        return AssinaturaResponse.of(resultado.assinatura());
    }

    /** Cancela a assinatura. Cobranças já geradas continuam valendo (cancele-as individualmente se preciso). */
    @PostMapping("/{id}/cancelar")
    public AssinaturaResponse cancelar(@PathVariable UUID id) {
        UUID tenantId = currentUser.tenantId();
        tx.executeWithoutResult(s -> {
            Assinatura a = assinaturas.findByIdAndTenantId(id, tenantId)
                    .orElseThrow(() -> new NotFoundException("Assinatura não encontrada"));
            a.setStatus(StatusAssinatura.CANCELADA);
        });
        return AssinaturaResponse.of(carregar(id, tenantId));
    }

    private Assinatura carregar(UUID id, UUID tenantId) {
        return assinaturaService.carregar(id, tenantId);
    }
}
