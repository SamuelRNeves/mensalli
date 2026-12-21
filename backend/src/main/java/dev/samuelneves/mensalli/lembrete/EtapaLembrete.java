package dev.samuelneves.mensalli.lembrete;

/** Etapas da régua de cobrança, na ordem em que acontecem. */
public enum EtapaLembrete {
    ANTES,     // alguns dias antes do vencimento
    NO_DIA,    // no dia do vencimento
    ATRASO_1,  // primeiro aviso de atraso
    ATRASO_2,  // segundo aviso de atraso
    RECIBO     // confirmação de pagamento recebido
}
