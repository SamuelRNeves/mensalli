package dev.samuelneves.mensalli.assinatura;

import dev.samuelneves.mensalli.aluno.Aluno;
import dev.samuelneves.mensalli.aluno.AlunoRepository;
import dev.samuelneves.mensalli.cobranca.GeradorCobrancas;
import dev.samuelneves.mensalli.cobranca.IntegracaoAsaasService;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.common.FormaPagamento;
import dev.samuelneves.mensalli.common.NotFoundException;
import dev.samuelneves.mensalli.config.MensalliProperties;
import dev.samuelneves.mensalli.plano.Plano;
import dev.samuelneves.mensalli.plano.PlanoRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/assinaturas")
public class AssinaturaController {

    private final AssinaturaRepository assinaturas;
    private final AlunoRepository alunos;
    private final PlanoRepository planos;
    private final GeradorCobrancas gerador;
    private final IntegracaoAsaasService integracao;
    private final TransactionTemplate tx;
    private final CurrentUser currentUser;
    private final ZoneId zona;

    public AssinaturaController(AssinaturaRepository assinaturas, AlunoRepository alunos, PlanoRepository planos,
                                GeradorCobrancas gerador, IntegracaoAsaasService integracao,
                                TransactionTemplate tx, CurrentUser currentUser, MensalliProperties props) {
        this.assinaturas = assinaturas;
        this.alunos = alunos;
        this.planos = planos;
        this.gerador = gerador;
        this.integracao = integracao;
        this.tx = tx;
        this.currentUser = currentUser;
        this.zona = ZoneId.of(props.billing().zone());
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
        UUID tenantId = currentUser.tenantId();
        UUID id = tx.execute(s -> {
            Aluno aluno = alunos.findByIdAndTenantId(req.alunoId(), tenantId)
                    .orElseThrow(() -> new NotFoundException("Aluno não encontrado"));
            Plano plano = planos.findByIdAndTenantId(req.planoId(), tenantId)
                    .orElseThrow(() -> new NotFoundException("Plano não encontrado"));
            if (!aluno.isAtivo()) throw new BusinessException("Aluno está desativado");
            if (!plano.isAtivo()) throw new BusinessException("Plano está desativado");
            if (assinaturas.existsByAlunoIdAndStatus(aluno.getId(), StatusAssinatura.ATIVA)) {
                throw new BusinessException("Este aluno já tem uma assinatura ativa");
            }
            Assinatura a = new Assinatura();
            a.setTenantId(tenantId);
            a.setAluno(aluno);
            a.setPlano(plano);
            a.setDiaVencimento(req.diaVencimento());
            a.setFormaPagamento(req.formaPagamento() == null ? FormaPagamento.INDEFINIDA : req.formaPagamento());
            a.setInicio(req.inicio() == null ? LocalDate.now(zona) : req.inicio());
            return assinaturas.save(a).getId();
        });

        Assinatura criada = carregar(id, tenantId);
        gerador.gerarPara(criada, LocalDate.now(zona)).forEach(integracao::enviar);
        return AssinaturaResponse.of(criada);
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
        return tx.execute(s -> assinaturas.buscarCompleta(id, tenantId)
                .orElseThrow(() -> new NotFoundException("Assinatura não encontrada")));
    }
}
