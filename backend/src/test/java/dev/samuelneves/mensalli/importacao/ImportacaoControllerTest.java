package dev.samuelneves.mensalli.importacao;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ImportacaoControllerTest {

    @Test
    void chaveDoPlanoIgnoraAcentoMaiusculaEEspacos() {
        assertThat(ImportacaoController.chave("  Musculação   3X ")).isEqualTo(ImportacaoController.chave("musculacao 3x"));
    }

    @Test
    void lerDiaAceitaFormatosComunsDePlanilha() {
        assertThat(ImportacaoController.lerDia("10")).isEqualTo(10);
        assertThat(ImportacaoController.lerDia("10.0")).isEqualTo(10);
        assertThat(ImportacaoController.lerDia("dia 5")).isEqualTo(5);
        assertThat(ImportacaoController.lerDia("15/01/2027")).isEqualTo(15);
        assertThat(ImportacaoController.lerDia("2027-01-20")).isEqualTo(20);
        assertThat(ImportacaoController.lerDia("")).isEqualTo(ImportacaoController.DIA_PADRAO);
    }

    @Test
    void lerDiaRecusaForaDoIntervalo() {
        assertThat(ImportacaoController.lerDia("31")).isEqualTo(-1);
        assertThat(ImportacaoController.lerDia("todo mês")).isEqualTo(-1);
    }
}
