package dev.samuelneves.mensalli.dashboard;

import dev.samuelneves.mensalli.assinatura.Assinatura;
import dev.samuelneves.mensalli.cobranca.Cobranca;
import dev.samuelneves.mensalli.plano.Plano;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Cálculos do painel, sem acesso a banco — recebem os dados prontos e são fáceis de testar. */
public final class Indicadores {

    private Indicadores() {
    }

    /** Situação das cobranças que vencem em cada mês: quanto foi pago, quanto está a vencer e quanto atrasou. */
    public record MesHistorico(String competencia, BigDecimal pago, BigDecimal aVencer, BigDecimal emAtraso) {
    }

    /** Receita recorrente de um plano, convertida para valor mensal (um plano trimestral de R$ 450 vale R$ 150/mês). */
    public record ReceitaPlano(UUID planoId, String plano, long alunos, BigDecimal receitaMensal) {
    }

    public static List<MesHistorico> historico(List<Cobranca> cobrancas, YearMonth ultimoMes, int meses) {
        Map<YearMonth, BigDecimal[]> porMes = new LinkedHashMap<>();
        for (int i = meses - 1; i >= 0; i--) {
            porMes.put(ultimoMes.minusMonths(i), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (Cobranca c : cobrancas) {
            BigDecimal[] t = porMes.get(YearMonth.from(c.getVencimento()));
            if (t == null) continue;
            int i = switch (c.getStatus()) {
                case PAGA -> 0;
                case PENDENTE -> 1;
                case VENCIDA -> 2;
                default -> -1; // canceladas e estornadas não entram
            };
            if (i >= 0) t[i] = t[i].add(c.getValor());
        }
        List<MesHistorico> resultado = new ArrayList<>();
        porMes.forEach((mes, t) -> resultado.add(new MesHistorico(mes.toString(), t[0], t[1], t[2])));
        return resultado;
    }

    public static List<ReceitaPlano> receitaPorPlano(List<Assinatura> ativas) {
        Map<UUID, ReceitaPlano> porPlano = new LinkedHashMap<>();
        for (Assinatura a : ativas) {
            Plano p = a.getPlano();
            BigDecimal mensal = p.getValor().divide(BigDecimal.valueOf(p.getPeriodicidadeMeses()), 2, RoundingMode.HALF_UP);
            porPlano.merge(p.getId(), new ReceitaPlano(p.getId(), p.getNome(), 1, mensal),
                    (x, y) -> new ReceitaPlano(x.planoId(), x.plano(), x.alunos() + 1, x.receitaMensal().add(y.receitaMensal())));
        }
        return porPlano.values().stream()
                .sorted(Comparator.comparing(ReceitaPlano::receitaMensal).reversed())
                .toList();
    }
}
