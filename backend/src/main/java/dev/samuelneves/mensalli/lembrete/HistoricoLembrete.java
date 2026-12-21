package dev.samuelneves.mensalli.lembrete;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Linha do histórico de lembretes mostrado na tela. */
public record HistoricoLembrete(UUID id, OffsetDateTime enviadoEm, EtapaLembrete etapa, Notificacao.Status status,
                                String destino, String erro, String aluno) {
}
