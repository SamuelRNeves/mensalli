package dev.samuelneves.mensalli.dashboard;

import dev.samuelneves.mensalli.cobranca.Cobranca;
import dev.samuelneves.mensalli.cobranca.StatusCobranca;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IndicadoresTest {

    private static Cobranca cobranca(String vencimento, String valor, StatusCobranca status) {
        Cobranca c = new Cobranca();
        c.setVencimento(LocalDate.parse(vencimento));
        c.setValor(new BigDecimal(valor));
        c.setStatus(status);
        return c;
    }

    @Test
    void historicoTemUmItemPorMesMesmoSemCobrancas() {
        var historico = Indicadores.historico(List.of(), YearMonth.of(2026, 12), 6);
        assertThat(historico).extracting(Indicadores.MesHistorico::competencia)
                .containsExactly("2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12");
        assertThat(historico).allSatisfy(m -> assertThat(m.pago()).isZero());
    }

    @Test
    void historicoSomaPorSituacaoEIgnoraCanceladas() {
        var historico = Indicadores.historico(List.of(
                cobranca("2026-12-10", "150.00", StatusCobranca.PAGA),
                cobranca("2026-12-15", "100.00", StatusCobranca.PAGA),
                cobranca("2026-12-20", "200.00", StatusCobranca.PENDENTE),
                cobranca("2026-11-10", "150.00", StatusCobranca.VENCIDA),
                cobranca("2026-11-10", "999.00", StatusCobranca.CANCELADA),
                cobranca("2025-01-10", "999.00", StatusCobranca.PAGA) // fora da janela
        ), YearMonth.of(2026, 12), 2);

        assertThat(historico).hasSize(2);
        var nov = historico.get(0);
        var dez = historico.get(1);
        assertThat(nov.emAtraso()).isEqualByComparingTo("150.00");
        assertThat(nov.pago()).isZero();
        assertThat(dez.pago()).isEqualByComparingTo("250.00");
        assertThat(dez.aVencer()).isEqualByComparingTo("200.00");
    }
}
