package dev.samuelneves.mensalli.tenant;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

/** O negócio cliente do Mensalli (academia, personal, escolinha...). */
@Entity
@Table(name = "tenant")
public class Tenant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String nome;

    @Column(name = "asaas_api_key_enc")
    private String asaasApiKeyEnc;

    @Enumerated(EnumType.STRING)
    @Column(name = "asaas_ambiente", nullable = false)
    private AsaasAmbiente asaasAmbiente = AsaasAmbiente.SANDBOX;

    @Column(name = "webhook_token", nullable = false)
    private String webhookToken;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    @Embedded
    private ReguaCobranca regua = new ReguaCobranca();

    @PrePersist
    void prePersist() {
        if (criadoEm == null) criadoEm = OffsetDateTime.now();
    }

    public boolean isAsaasConfigurado() {
        return asaasApiKeyEnc != null;
    }

    public UUID getId() { return id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getAsaasApiKeyEnc() { return asaasApiKeyEnc; }
    public void setAsaasApiKeyEnc(String asaasApiKeyEnc) { this.asaasApiKeyEnc = asaasApiKeyEnc; }
    public AsaasAmbiente getAsaasAmbiente() { return asaasAmbiente; }
    public void setAsaasAmbiente(AsaasAmbiente asaasAmbiente) { this.asaasAmbiente = asaasAmbiente; }
    public String getWebhookToken() { return webhookToken; }
    public void setWebhookToken(String webhookToken) { this.webhookToken = webhookToken; }
    public OffsetDateTime getCriadoEm() { return criadoEm; }
    public ReguaCobranca getRegua() { return regua == null ? new ReguaCobranca() : regua; }
    public void setRegua(ReguaCobranca regua) { this.regua = regua; }
}
