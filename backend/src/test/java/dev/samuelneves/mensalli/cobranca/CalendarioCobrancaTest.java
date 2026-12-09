package dev.samuelneves.mensalli.cobranca;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarioCobrancaTest {

    @Test
    void primeiraCompetenciaEhOMesDoInicioQuandoODiaAindaNaoPassou() {
        assertThat(CalendarioCobranca.primeiraCompetencia(LocalDate.of(2026, 12, 5), 10))
                .isEqualTo(YearMonth.of(2026, 12));
    }

    @Test
    void primeiraCompetenciaPulaParaOMesSeguinteQuandoODiaJaPassou() {
        assertThat(CalendarioCobranca.primeiraCompetencia(LocalDate.of(2026, 12, 15), 10))
                .isEqualTo(YearMonth.of(2027, 1));
    }

    @Test
    void planoMensalTemVencimentoTodoMes() {
        LocalDate inicio = LocalDate.of(2026, 1, 1);
        for (int m = 1; m <= 12; m++) {
            assertThat(CalendarioCobranca.vencimentoEm(YearMonth.of(2026, m), inicio, 10, 1)).isPresent();
        }
    }

    @Test
    void planoTrimestralSoVenceACadaTresMeses() {
        LocalDate inicio = LocalDate.of(2026, 1, 1);
        assertThat(CalendarioCobranca.vencimentoEm(YearMonth.of(2026, 1), inicio, 10, 3)).isPresent();
        assertThat(CalendarioCobranca.vencimentoEm(YearMonth.of(2026, 2), inicio, 10, 3)).isEmpty();
        assertThat(CalendarioCobranca.vencimentoEm(YearMonth.of(2026, 3), inicio, 10, 3)).isEmpty();
        assertThat(CalendarioCobranca.vencimentoEm(YearMonth.of(2026, 4), inicio, 10, 3)).isPresent();
    }

    @Test
    void naoHaVencimentoAntesDoInicio() {
        assertThat(CalendarioCobranca.vencimentoEm(YearMonth.of(2026, 11), LocalDate.of(2026, 12, 1), 10, 1))
                .isEmpty();
    }

    @Test
    void janelaPegaVencimentoQueCaiNoMesSeguinte() {
        // hoje 28/12, antecedência de 7 dias, vencimento dia 3 → cobrança de janeiro já deve ser gerada
        var vencimentos = CalendarioCobranca.vencimentosNaJanela(
                LocalDate.of(2026, 12, 28), 7, LocalDate.of(2026, 1, 1), 3, 1);
        assertThat(vencimentos).hasSize(1);
        assertThat(vencimentos.getFirst().data()).isEqualTo(LocalDate.of(2027, 1, 3));
        assertThat(vencimentos.getFirst().competenciaTexto()).isEqualTo("2027-01");
    }

    @Test
    void janelaIgnoraVencimentoQueJaPassou() {
        var vencimentos = CalendarioCobranca.vencimentosNaJanela(
                LocalDate.of(2026, 12, 20), 7, LocalDate.of(2026, 1, 1), 10, 1);
        assertThat(vencimentos).isEmpty();
    }

    @Test
    void janelaIncluiVencimentoHoje() {
        var vencimentos = CalendarioCobranca.vencimentosNaJanela(
                LocalDate.of(2026, 12, 10), 7, LocalDate.of(2026, 12, 10), 10, 1);
        assertThat(vencimentos).extracting(CalendarioCobranca.Vencimento::data)
                .containsExactly(LocalDate.of(2026, 12, 10));
    }
}
