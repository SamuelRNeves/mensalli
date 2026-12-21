package dev.samuelneves.mensalli.lembrete;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Registro de cada lembrete. É gravado ANTES do envio: a constraint única
 * (cobrança, etapa, canal) garante que o aluno nunca recebe o mesmo aviso duas vezes.
 */
@Entity
@Table(name = "notificacao")
public class Notificacao {

    public enum Status { PENDENTE, ENVIADO, SIMULADO, FALHOU }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "cobranca_id", nullable = false, updatable = false)
    private UUID cobrancaId;

    @Column(name = "aluno_id", nullable = false, updatable = false)
    private UUID alunoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private EtapaLembrete etapa;

    @Column(nullable = false, updatable = false)
    private String canal = "EMAIL";

    @Column(nullable = false)
    private String destino;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDENTE;

    private String erro;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm;

    protected Notificacao() {
    }

    public Notificacao(UUID tenantId, UUID cobrancaId, UUID alunoId, EtapaLembrete etapa, String destino) {
        this.tenantId = tenantId;
        this.cobrancaId = cobrancaId;
        this.alunoId = alunoId;
        this.etapa = etapa;
        this.destino = destino;
        this.criadoEm = OffsetDateTime.now();
    }

    public void concluir(Status status, String erro) {
        this.status = status;
        this.erro = erro;
    }

    public UUID getId() { return id; }
    public UUID getCobrancaId() { return cobrancaId; }
    public UUID getAlunoId() { return alunoId; }
    public EtapaLembrete getEtapa() { return etapa; }
    public String getDestino() { return destino; }
    public Status getStatus() { return status; }
    public String getErro() { return erro; }
    public OffsetDateTime getCriadoEm() { return criadoEm; }
}
