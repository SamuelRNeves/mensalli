package dev.samuelneves.mensalli.common;

/** Forma de pagamento oferecida ao aluno, com o código equivalente no Asaas. */
public enum FormaPagamento {
    INDEFINIDA("UNDEFINED"), // o aluno escolhe Pix ou boleto na fatura
    PIX("PIX"),
    BOLETO("BOLETO");

    private final String codigoAsaas;

    FormaPagamento(String codigoAsaas) {
        this.codigoAsaas = codigoAsaas;
    }

    public String codigoAsaas() {
        return codigoAsaas;
    }
}
