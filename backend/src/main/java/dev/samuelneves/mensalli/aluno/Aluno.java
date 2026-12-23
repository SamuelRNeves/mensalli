package dev.samuelneves.mensalli.aluno;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "aluno")
public class Aluno {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(nullable = false)
    private String nome;

    private String cpf;
    private String email;
    private String telefone;

    @Column(name = "asaas_customer_id")
    private String asaasCustomerId;

    @Column(nullable = false)
    private boolean ativo = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private OrigemAluno origem = OrigemAluno.MANUAL;

    @Column(name = "consentimento_em")
    private OffsetDateTime consentimentoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @PrePersist
    void prePersist() {
        if (criadoEm == null) criadoEm = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public void setTenantId(UUID tenantId) { this.tenantId = tenantId; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public String getAsaasCustomerId() { return asaasCustomerId; }
    public void setAsaasCustomerId(String asaasCustomerId) { this.asaasCustomerId = asaasCustomerId; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
    public OffsetDateTime getCriadoEm() { return criadoEm; }
    public OrigemAluno getOrigem() { return origem; }
    public void setOrigem(OrigemAluno origem) { this.origem = origem; }
    public OffsetDateTime getConsentimentoEm() { return consentimentoEm; }
    public void setConsentimentoEm(OffsetDateTime consentimentoEm) { this.consentimentoEm = consentimentoEm; }

    /** Copia dados já validados para a entidade. Se o CPF mudou, o cliente no Asaas é recriado. */
    public void aplicar(DadosAluno d) {
        if (cpf != null && !cpf.equals(d.cpf())) asaasCustomerId = null;
        nome = d.nome();
        cpf = d.cpf();
        email = d.email();
        telefone = d.telefone();
    }
}
