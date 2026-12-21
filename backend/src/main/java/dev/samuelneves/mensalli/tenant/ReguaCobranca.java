package dev.samuelneves.mensalli.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Configuração da régua de cobrança de um negócio: quando os lembretes saem.
 * Dias com valor 0 desligam a etapa.
 */
@Embeddable
public class ReguaCobranca {

    @Column(name = "regua_ativa", nullable = false)
    private boolean ativa = true;

    @Column(name = "lembrete_antes_dias", nullable = false)
    private int diasAntes = 3;

    @Column(name = "lembrete_no_dia", nullable = false)
    private boolean noDia = true;

    @Column(name = "atraso_dias_1", nullable = false)
    private int atrasoDias1 = 3;

    @Column(name = "atraso_dias_2", nullable = false)
    private int atrasoDias2 = 7;

    @Column(name = "recibo_pagamento", nullable = false)
    private boolean recibo = true;

    public ReguaCobranca() {
    }

    public ReguaCobranca(boolean ativa, int diasAntes, boolean noDia, int atrasoDias1, int atrasoDias2, boolean recibo) {
        this.ativa = ativa;
        this.diasAntes = diasAntes;
        this.noDia = noDia;
        this.atrasoDias1 = atrasoDias1;
        this.atrasoDias2 = atrasoDias2;
        this.recibo = recibo;
    }

    public boolean isAtiva() { return ativa; }
    public int getDiasAntes() { return diasAntes; }
    public boolean isNoDia() { return noDia; }
    public int getAtrasoDias1() { return atrasoDias1; }
    public int getAtrasoDias2() { return atrasoDias2; }
    public boolean isRecibo() { return recibo; }
}
