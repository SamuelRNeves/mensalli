package dev.samuelneves.mensalli.lembrete;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ModelosEmailTest {

    private static ModelosEmail.Dados dados(LocalDate venc, String link) {
        return new ModelosEmail.Dados("Studio <Movimento>", "Carla Mendes", new BigDecimal("150.00"), venc, link,
                LocalDate.of(2026, 12, 7));
    }

    @Test
    void lembreteAntesTemValorPrazoELink() {
        var m = ModelosEmail.montar(EtapaLembrete.ANTES, dados(LocalDate.of(2026, 12, 10), "https://pagar.exemplo/1"));
        assertThat(m.assunto()).startsWith("Sua mensalidade vence em 3 dias");
        assertThat(m.texto()).contains("Oi, Carla!").contains("R$ 150,00").contains("10/12/2026")
                .contains("https://pagar.exemplo/1");
        assertThat(m.html()).contains("Pagar com Pix ou boleto");
    }

    @Test
    void semLinkNaoMostraBotao() {
        var m = ModelosEmail.montar(EtapaLembrete.NO_DIA, dados(LocalDate.of(2026, 12, 7), null));
        assertThat(m.html()).doesNotContain("Pagar com Pix ou boleto");
        assertThat(m.texto()).doesNotContain("Pagar agora");
    }

    @Test
    void reciboNuncaTemBotaoDePagamento() {
        var m = ModelosEmail.montar(EtapaLembrete.RECIBO, dados(LocalDate.of(2026, 12, 7), "https://pagar.exemplo/1"));
        assertThat(m.assunto()).startsWith("Pagamento recebido");
        assertThat(m.html()).doesNotContain("Pagar com Pix ou boleto");
    }

    @Test
    void escapaHtmlDoNomeDoNegocio() {
        var m = ModelosEmail.montar(EtapaLembrete.NO_DIA, dados(LocalDate.of(2026, 12, 7), null));
        assertThat(m.html()).contains("Studio &lt;Movimento&gt;").doesNotContain("<Movimento>");
    }
}
