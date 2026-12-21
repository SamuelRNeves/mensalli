package dev.samuelneves.mensalli.lembrete;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envia o recibo só depois que a baixa foi gravada (AFTER_COMMIT) e fora da requisição (@Async),
 * para o webhook do Asaas responder rápido mesmo se o servidor de e-mail estiver lento.
 */
@Component
public class ReciboListener {

    private static final Logger log = LoggerFactory.getLogger(ReciboListener.class);

    private final ServicoLembretes lembretes;

    public ReciboListener(ServicoLembretes lembretes) {
        this.lembretes = lembretes;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void aoConfirmarPagamento(PagamentoConfirmado evento) {
        try {
            lembretes.enviarRecibo(evento.cobrancaId());
        } catch (RuntimeException e) {
            log.warn("Não foi possível enviar o recibo da cobrança {}: {}", evento.cobrancaId(), e.getMessage());
        }
    }
}
