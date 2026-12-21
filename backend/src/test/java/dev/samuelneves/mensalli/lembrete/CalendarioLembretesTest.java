package dev.samuelneves.mensalli.lembrete;

import dev.samuelneves.mensalli.tenant.ReguaCobranca;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarioLembretesTest {

    private static final LocalDate VENC = LocalDate.of(2026, 12, 10);
    /** Padrão: 3 dias antes, no dia, 3 e 7 dias depois. */
    private static final ReguaCobranca PADRAO = new ReguaCobranca(true, 3, true, 3, 7, true);

    private static EtapaLembrete etapa(LocalDate hoje, ReguaCobranca r) {
        return CalendarioLembretes.etapaDeHoje(VENC, hoje, r).orElse(null);
    }

    @Test
    void cadaEtapaSaiNoSeuDia() {
        assertThat(etapa(LocalDate.of(2026, 12, 7), PADRAO)).isEqualTo(EtapaLembrete.ANTES);
        assertThat(etapa(LocalDate.of(2026, 12, 10), PADRAO)).isEqualTo(EtapaLembrete.NO_DIA);
        assertThat(etapa(LocalDate.of(2026, 12, 13), PADRAO)).isEqualTo(EtapaLembrete.ATRASO_1);
        assertThat(etapa(LocalDate.of(2026, 12, 17), PADRAO)).isEqualTo(EtapaLembrete.ATRASO_2);
    }

    @Test
    void nadaAntesDaPrimeiraEtapa() {
        assertThat(etapa(LocalDate.of(2026, 12, 1), PADRAO)).isNull();
    }

    @Test
    void recuperaEtapaPerdidaDentroDaTolerancia() {
        // servidor fora do ar no dia 07: o lembrete "antes" ainda sai no dia 08
        assertThat(etapa(LocalDate.of(2026, 12, 8), PADRAO)).isEqualTo(EtapaLembrete.ANTES);
    }

    @Test
    void naoEnviaLembreteVelhoDepoisDaTolerancia() {
        // 7 dias depois do último aviso: não manda mais nada
        assertThat(etapa(LocalDate.of(2026, 12, 20), PADRAO)).isNull();
    }

    @Test
    void etapasDesligadasSaoPuladas() {
        var semAntesNemNoDia = new ReguaCobranca(true, 0, false, 5, 0, true);
        assertThat(etapa(LocalDate.of(2026, 12, 7), semAntesNemNoDia)).isNull();
        assertThat(etapa(LocalDate.of(2026, 12, 10), semAntesNemNoDia)).isNull();
        assertThat(etapa(LocalDate.of(2026, 12, 15), semAntesNemNoDia)).isEqualTo(EtapaLembrete.ATRASO_1);
    }

    @Test
    void reguaDesligadaNaoEnviaNada() {
        var desligada = new ReguaCobranca(false, 3, true, 3, 7, true);
        assertThat(etapa(LocalDate.of(2026, 12, 10), desligada)).isNull();
    }
}
