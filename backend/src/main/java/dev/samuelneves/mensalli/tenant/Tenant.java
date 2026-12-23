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

    /** Código do link público de matrícula (/matricula/{slug}). */
    @Column(name = "matricula_slug", nullable = false, unique = true)
    private String matriculaSlug;

    @Column(name = "matricula_ativa", nullable = false)
    private boolean matriculaAtiva;

    @PrePersist
    void prePersist() {
        if (criadoEm == null) criadoEm = OffsetDateTime.now();
        if (matriculaSlug == null) matriculaSlug = novoSlug();
    }

    /** 10 caracteres aleatórios, sem letras que se confundem (0/o, 1/l), fácil de ditar. */
    public static String novoSlug() {
        String alfabeto = "abcdefghjkmnpqrstuvwxyz23456789";
        var random = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) sb.append(alfabeto.charAt(random.nextInt(alfabeto.length())));
        return sb.toString();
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
    public String getMatriculaSlug() { return matriculaSlug; }
    public void setMatriculaSlug(String matriculaSlug) { this.matriculaSlug = matriculaSlug; }
    public boolean isMatriculaAtiva() { return matriculaAtiva; }
    public void setMatriculaAtiva(boolean matriculaAtiva) { this.matriculaAtiva = matriculaAtiva; }
}
