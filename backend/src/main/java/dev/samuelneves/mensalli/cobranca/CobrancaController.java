package dev.samuelneves.mensalli.cobranca;

import dev.samuelneves.mensalli.asaas.AsaasException;
import dev.samuelneves.mensalli.common.BusinessException;
import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.common.FormaPagamento;
import dev.samuelneves.mensalli.common.NotFoundException;
import dev.samuelneves.mensalli.config.MensalliProperties;
import dev.samuelneves.mensalli.tenant.Tenant;
import dev.samuelneves.mensalli.tenant.TenantRepository;
import dev.samuelneves.mensalli.lembrete.PagamentoConfirmado;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/cobrancas")
public class CobrancaController {

    private final CobrancaRepository cobrancas;
    private final TenantRepository tenants;
    private final IntegracaoAsaasService integracao;
    private final GeradorCobrancas gerador;
    private final TransactionTemplate tx;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher publisher;
    private final ZoneId zona;

    public CobrancaController(CobrancaRepository cobrancas, TenantRepository tenants,
                              IntegracaoAsaasService integracao, GeradorCobrancas gerador,
                              TransactionTemplate tx, CurrentUser currentUser, ApplicationEventPublisher publisher,
                              MensalliProperties props) {
        this.publisher = publisher;
        this.cobrancas = cobrancas;
        this.tenants = tenants;
        this.integracao = integracao;
        this.gerador = gerador;
        this.tx = tx;
        this.currentUser = currentUser;
        this.zona = ZoneId.of(props.billing().zone());
    }

    public record CobrancaResponse(UUID id, UUID alunoId, String aluno, String telefone, BigDecimal valor,
                                   LocalDate vencimento, String competencia, StatusCobranca status,
                                   FormaPagamento formaPagamento, String linkPagamento, OffsetDateTime pagoEm,
                                   boolean pagamentoManual, String erroIntegracao) {
        static CobrancaResponse of(Cobranca c) {
            return new CobrancaResponse(c.getId(), c.getAluno().getId(), c.getAluno().getNome(),
                    c.getAluno().getTelefone(), c.getValor(), c.getVencimento(), c.getCompetencia(),
                    c.getStatus(), c.getFormaPagamento(), c.getLinkPagamento(), c.getPagoEm(),
                    c.isPagamentoManual(), c.getErroIntegracao());
        }
    }

    /**
     * Lista cobranças por período de vencimento. Sem filtros: do início do mês anterior ao fim do próximo.
     */
    @GetMapping
    public List<CobrancaResponse> listar(
            @RequestParam(required = false) Set<StatusCobranca> status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        YearMonth mes = YearMonth.now(zona);
        LocalDate inicio = de != null ? de : mes.minusMonths(1).atDay(1);
        LocalDate fim = ate != null ? ate : mes.plusMonths(1).atEndOfMonth();
        Set<StatusCobranca> filtro = status == null || status.isEmpty() ? EnumSet.allOf(StatusCobranca.class) : status;
        UUID tenantId = currentUser.tenantId();
        return tx.execute(s -> cobrancas.listar(tenantId, filtro, inicio, fim).stream()
                .map(CobrancaResponse::of).toList());
    }

    /** Baixa manual — aluno pagou em dinheiro, Pix direto etc. */
    @PostMapping("/{id}/pagar-manual")
    public CobrancaResponse pagarManual(@PathVariable UUID id) {
        UUID tenantId = currentUser.tenantId();
        Cobranca c = tx.execute(s -> {
            Cobranca cob = buscar(id, tenantId);
            if (!cob.isEmAberto()) throw new BusinessException("Só é possível dar baixa em cobrança em aberto");
            cob.marcarPaga(OffsetDateTime.now(), true);
            publisher.publishEvent(new PagamentoConfirmado(cob.getId())); // recibo sai depois do commit
            cob.getAluno().getNome(); // inicializa para a resposta
            return cob;
        });
        // Remove do Asaas para o aluno não pagar em duplicidade (melhor esforço)
        if (c.getAsaasPaymentId() != null) removerNoAsaasSilenciosamente(tenantId, c.getAsaasPaymentId());
        return CobrancaResponse.of(c);
    }

    @PostMapping("/{id}/cancelar")
    public CobrancaResponse cancelar(@PathVariable UUID id) {
        UUID tenantId = currentUser.tenantId();
        Cobranca atual = tx.execute(s -> {
            Cobranca cob = buscar(id, tenantId);
            if (!cob.isEmAberto()) throw new BusinessException("Só é possível cancelar cobrança em aberto");
            return cob;
        });
        // Cancelar no Asaas primeiro: se falhar, nada muda localmente e o usuário vê o erro
        if (atual.getAsaasPaymentId() != null) {
            Tenant tenant = tenants.findById(tenantId).orElseThrow();
            try {
                integracao.remover(tenant, atual.getAsaasPaymentId());
            } catch (AsaasException e) {
                throw new BusinessException("Não foi possível cancelar no Asaas: " + e.getMessage());
            }
        }
        return tx.execute(s -> {
            Cobranca cob = buscar(id, tenantId);
            cob.setStatus(StatusCobranca.CANCELADA);
            cob.getAluno().getNome();
            return CobrancaResponse.of(cob);
        });
    }

    /** Reenvia ao Asaas uma cobrança que ficou sem link. */
    @PostMapping("/{id}/sincronizar")
    public CobrancaResponse sincronizar(@PathVariable UUID id) {
        UUID tenantId = currentUser.tenantId();
        tx.executeWithoutResult(s -> buscar(id, tenantId));
        integracao.enviar(id);
        return tx.execute(s -> {
            Cobranca cob = buscar(id, tenantId);
            cob.getAluno().getNome();
            return CobrancaResponse.of(cob);
        });
    }

    /** Roda a rotina diária agora, só para este negócio. */
    @PostMapping("/gerar")
    public GeradorCobrancas.Resultado gerarAgora() {
        return gerador.executar(currentUser.tenantId());
    }

    private Cobranca buscar(UUID id, UUID tenantId) {
        return cobrancas.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new NotFoundException("Cobrança não encontrada"));
    }

    private void removerNoAsaasSilenciosamente(UUID tenantId, String paymentId) {
        try {
            integracao.remover(tenants.findById(tenantId).orElseThrow(), paymentId);
        } catch (AsaasException ignored) {
            // a baixa local já foi feita; o pior caso é a fatura continuar aberta no Asaas
        }
    }
}
