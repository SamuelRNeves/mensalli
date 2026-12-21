package dev.samuelneves.mensalli.lembrete;

import java.util.UUID;

/** Evento publicado quando uma cobrança passa a "paga" — dispara o recibo depois do commit. */
public record PagamentoConfirmado(UUID cobrancaId) {
}
