package dev.samuelneves.mensalli.cobranca;

import dev.samuelneves.mensalli.aluno.Aluno;
import dev.samuelneves.mensalli.assinatura.Assinatura;
import dev.samuelneves.mensalli.common.FormaPagamento;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "cobranca")
public class Cobranca {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assinatura_id", nullable = false, updatable = false)
    private Assinatura assinatura;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "aluno_id", nullable = false, updatable = false)
    private Aluno aluno;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate vencimento;

    /** Mês de referência, formato AAAA-MM. */
    @Column(nullable = false, updatable = false)
    private String competencia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusCobranca status = StatusCobranca.PENDENTE;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pagamento", nullable = false)
    private FormaPagamento formaPagamento = FormaPagamento.INDEFINIDA;

    @Column(name = "asaas_payment_id")
    private String asaasPaymentId;

    @Column(name = "link_pagamento")
    private String linkPagamento;

    @Column(name = "pago_em")
    private OffsetDateTime pagoEm;

    @Column(name = "pagamento_manual", nullable = false)
    private boolean pagamentoManual;

    @Column(name = "erro_integracao")
    private String erroIntegracao;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private OffsetDateTime atualizadoEm;

    @PrePersist
    void prePersist() {
        OffsetDateTime agora = OffsetDateTime.now();
        if (criadoEm == null) criadoEm = agora;
        atualizadoEm = agora;
    }

    @PreUpdate
    void preUpdate() {
        atualizadoEm = OffsetDateTime.now();
    }

    // ---- regras de transição de status ----

    public void marcarPaga(OffsetDateTime quando, boolean manual) {
        this.status = StatusCobranca.PAGA;
        this.pagoEm = quando;
        this.pagamentoManual = manual;
    }

    public boolean isEmAberto() {
        return status == StatusCobranca.PENDENTE || status == StatusCobranca.VENCIDA;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public void setTenantId(UUID tenantId) { this.tenantId = tenantId; }
    public Assinatura getAssinatura() { return assinatura; }
    public void setAssinatura(Assinatura assinatura) { this.assinatura = assinatura; }
    public Aluno getAluno() { return aluno; }
    public void setAluno(Aluno aluno) { this.aluno = aluno; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public LocalDate getVencimento() { return vencimento; }
    public void setVencimento(LocalDate vencimento) { this.vencimento = vencimento; }
    public String getCompetencia() { return competencia; }
    public void setCompetencia(String competencia) { this.competencia = competencia; }
    public StatusCobranca getStatus() { return status; }
    public void setStatus(StatusCobranca status) { this.status = status; }
    public FormaPagamento getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(FormaPagamento formaPagamento) { this.formaPagamento = formaPagamento; }
    public String getAsaasPaymentId() { return asaasPaymentId; }
    public void setAsaasPaymentId(String asaasPaymentId) { this.asaasPaymentId = asaasPaymentId; }
    public String getLinkPagamento() { return linkPagamento; }
    public void setLinkPagamento(String linkPagamento) { this.linkPagamento = linkPagamento; }
    public OffsetDateTime getPagoEm() { return pagoEm; }
    public boolean isPagamentoManual() { return pagamentoManual; }
    public String getErroIntegracao() { return erroIntegracao; }
    public void setErroIntegracao(String erroIntegracao) { this.erroIntegracao = erroIntegracao; }
}
