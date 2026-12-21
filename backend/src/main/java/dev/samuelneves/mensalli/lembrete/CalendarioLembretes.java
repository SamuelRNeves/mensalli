package dev.samuelneves.mensalli.lembrete;

import dev.samuelneves.mensalli.tenant.ReguaCobranca;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Decide qual lembrete uma cobrança em aberto deve receber hoje. Sem banco nem Spring — fácil de testar.
 *
 * Regra: vale a etapa mais recente cuja data já chegou, desde que não tenha passado da tolerância.
 * A tolerância cobre um dia em que o servidor ficou fora do ar; lembrete muito antigo não é enviado
 * (um "vence em 3 dias" que chega depois do vencimento só confunde o aluno).
 */
public final class CalendarioLembretes {

    /** Quantos dias depois da data prevista uma etapa ainda pode ser enviada. */
    public static final int TOLERANCIA_DIAS = 2;

    private CalendarioLembretes() {
    }

    /** Data de cada etapa ligada, em ordem cronológica. */
    public static Map<EtapaLembrete, LocalDate> datas(LocalDate vencimento, ReguaCobranca regua) {
        Map<EtapaLembrete, LocalDate> datas = new LinkedHashMap<>();
        if (regua.getDiasAntes() > 0) datas.put(EtapaLembrete.ANTES, vencimento.minusDays(regua.getDiasAntes()));
        if (regua.isNoDia()) datas.put(EtapaLembrete.NO_DIA, vencimento);
        if (regua.getAtrasoDias1() > 0) datas.put(EtapaLembrete.ATRASO_1, vencimento.plusDays(regua.getAtrasoDias1()));
        if (regua.getAtrasoDias2() > 0 && regua.getAtrasoDias2() > regua.getAtrasoDias1()) {
            datas.put(EtapaLembrete.ATRASO_2, vencimento.plusDays(regua.getAtrasoDias2()));
        }
        return datas;
    }

    public static Optional<EtapaLembrete> etapaDeHoje(LocalDate vencimento, LocalDate hoje, ReguaCobranca regua) {
        if (!regua.isAtiva()) return Optional.empty();
        EtapaLembrete escolhida = null;
        LocalDate dataEscolhida = null;
        for (var e : datas(vencimento, regua).entrySet()) {
            if (!e.getValue().isAfter(hoje)) {
                escolhida = e.getKey();
                dataEscolhida = e.getValue();
            }
        }
        if (escolhida == null || dataEscolhida.plusDays(TOLERANCIA_DIAS).isBefore(hoje)) return Optional.empty();
        return Optional.of(escolhida);
    }

    /** Até quantos dias depois do vencimento ainda pode haver lembrete — define a janela da consulta. */
    public static int maiorAtraso(ReguaCobranca regua) {
        return Math.max(regua.getAtrasoDias1(), regua.getAtrasoDias2()) + TOLERANCIA_DIAS;
    }
}
