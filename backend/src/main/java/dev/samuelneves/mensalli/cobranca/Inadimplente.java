package dev.samuelneves.mensalli.cobranca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Projeção do dashboard: aluno com cobranças vencidas. */
public record Inadimplente(UUID alunoId, String nome, String telefone, Long cobrancas,
                           BigDecimal total, LocalDate vencimentoMaisAntigo) {
}
