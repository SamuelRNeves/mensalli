package dev.samuelneves.mensalli.webhook;

import dev.samuelneves.mensalli.asaas.AsaasDtos.WebhookPayload;
import dev.samuelneves.mensalli.cobranca.Cobranca;
import dev.samuelneves.mensalli.cobranca.CobrancaRepository;
import dev.samuelneves.mensalli.cobranca.StatusCobranca;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.samuelneves.mensalli.lembrete.PagamentoConfirmado;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

@Service
public class AsaasWebhookService {

    static final String PROVEDOR = "ASAAS";
    private static final Logger log = LoggerFactory.getLogger(AsaasWebhookService.class);
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    private final WebhookEventoRepository eventos;
    private final CobrancaRepository cobrancas;
    private final ApplicationEventPublisher publisher;

    public AsaasWebhookService(WebhookEventoRepository eventos, CobrancaRepository cobrancas,
                               ApplicationEventPublisher publisher) {
        this.eventos = eventos;
        this.cobrancas = cobrancas;
        this.publisher = publisher;
    }

    /**
     * Processa um evento do Asaas de forma idempotente.
     * Se dois envios do mesmo evento chegarem ao mesmo tempo, a constraint única derruba
     * a segunda transação (HTTP 409) e o Asaas reenvia — e aí ele já consta como processado.
     */
    @Transactional
    public void processar(UUID tenantId, WebhookPayload payload) {
        if (payload.payment() == null || payload.event() == null) return;

        String eventoId = payload.id() != null ? payload.id()
                : payload.event() + ":" + payload.payment().id() + ":" + payload.payment().status();
        if (eventos.existsByProvedorAndEventoId(PROVEDOR, eventoId)) {
            log.debug("Evento {} já processado, ignorando", eventoId);
            return;
        }
        eventos.saveAndFlush(new WebhookEvento(tenantId, PROVEDOR, eventoId, payload.event(), payload.payment().id()));

        Optional<Cobranca> encontrada = localizar(tenantId, payload);
        if (encontrada.isEmpty()) {
            log.info("Evento {} para cobrança desconhecida {} — ignorado", payload.event(), payload.payment().id());
            return;
        }
        aplicar(encontrada.get(), payload);
    }

    private Optional<Cobranca> localizar(UUID tenantId, WebhookPayload payload) {
        Optional<Cobranca> porPaymentId = cobrancas.findByAsaasPaymentId(payload.payment().id());
        if (porPaymentId.isPresent()) {
            return porPaymentId.filter(c -> c.getTenantId().equals(tenantId));
        }
        // fallback: externalReference é o id da cobrança no Mensalli
        try {
            UUID id = UUID.fromString(payload.payment().externalReference());
            return cobrancas.findByIdAndTenantId(id, tenantId);
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }

    private void aplicar(Cobranca c, WebhookPayload payload) {
        switch (payload.event()) {
            case "PAYMENT_RECEIVED", "PAYMENT_CONFIRMED" -> {
                if (c.getStatus() != StatusCobranca.PAGA) {
                    c.marcarPaga(dataPagamento(payload), false);
                    publisher.publishEvent(new PagamentoConfirmado(c.getId())); // recibo sai depois do commit
                }
            }
            case "PAYMENT_OVERDUE" -> {
                if (c.getStatus() == StatusCobranca.PENDENTE) c.setStatus(StatusCobranca.VENCIDA);
            }
            // só cancela se ainda estiver em aberto: uma baixa manual remove a fatura no Asaas,
            // e o PAYMENT_DELETED resultante não pode desfazer o "PAGA"
            case "PAYMENT_DELETED" -> {
                if (c.isEmAberto()) c.setStatus(StatusCobranca.CANCELADA);
            }
            case "PAYMENT_REFUNDED" -> c.setStatus(StatusCobranca.ESTORNADA);
            case "PAYMENT_RESTORED" -> {
                if (c.getStatus() == StatusCobranca.CANCELADA) c.setStatus(StatusCobranca.PENDENTE);
            }
            default -> log.debug("Evento {} sem ação no Mensalli", payload.event());
        }
    }

    private OffsetDateTime dataPagamento(WebhookPayload payload) {
        String data = payload.payment().clientPaymentDate() != null
                ? payload.payment().clientPaymentDate()
                : payload.payment().paymentDate();
        if (data == null) return OffsetDateTime.now();
        try {
            // O Asaas envia só a data (AAAA-MM-DD); usamos o meio-dia de Brasília para não cair no dia errado
            return LocalDate.parse(data).atTime(12, 0).atZone(BRASILIA).toOffsetDateTime();
        } catch (RuntimeException e) {
            return OffsetDateTime.now();
        }
    }
}
