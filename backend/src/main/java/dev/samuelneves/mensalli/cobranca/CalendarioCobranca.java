package dev.samuelneves.mensalli.cobranca;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Regras de calendário das cobranças, sem dependência de banco — fácil de testar.
 *
 * A primeira competência é o mês do início da assinatura, se o dia de vencimento
 * ainda não passou naquele mês; senão, o mês seguinte. A partir dela, gera-se uma
 * cobrança a cada {@code periodicidadeMeses} meses.
 */
public final class CalendarioCobranca {

    private CalendarioCobranca() {
    }

    public record Vencimento(YearMonth competencia, LocalDate data) {
        public String competenciaTexto() {
            return competencia.toString(); // AAAA-MM
        }
    }

    public static YearMonth primeiraCompetencia(LocalDate inicio, int diaVencimento) {
        YearMonth mesInicio = YearMonth.from(inicio);
        return mesInicio.atDay(diaVencimento).isBefore(inicio) ? mesInicio.plusMonths(1) : mesInicio;
    }

    /** Vencimento da assinatura numa competência, se houver cobrança naquele mês. */
    public static Optional<Vencimento> vencimentoEm(YearMonth competencia, LocalDate inicio,
                                                    int diaVencimento, int periodicidadeMeses) {
        YearMonth primeira = primeiraCompetencia(inicio, diaVencimento);
        if (competencia.isBefore(primeira)) return Optional.empty();
        long meses = ChronoUnit.MONTHS.between(primeira, competencia);
        if (meses % periodicidadeMeses != 0) return Optional.empty();
        return Optional.of(new Vencimento(competencia, competencia.atDay(diaVencimento)));
    }

    /**
     * Vencimentos que caem dentro da janela [hoje, hoje + diasAntecedencia].
     * São esses que o agendador precisa garantir que já tenham cobrança gerada.
     */
    public static List<Vencimento> vencimentosNaJanela(LocalDate hoje, int diasAntecedencia, LocalDate inicio,
                                                       int diaVencimento, int periodicidadeMeses) {
        LocalDate fim = hoje.plusDays(diasAntecedencia);
        List<Vencimento> resultado = new ArrayList<>();
        for (YearMonth mes = YearMonth.from(hoje); !mes.isAfter(YearMonth.from(fim)); mes = mes.plusMonths(1)) {
            vencimentoEm(mes, inicio, diaVencimento, periodicidadeMeses)
                    .filter(v -> !v.data().isBefore(hoje) && !v.data().isAfter(fim))
                    .ifPresent(resultado::add);
        }
        return resultado;
    }
}
